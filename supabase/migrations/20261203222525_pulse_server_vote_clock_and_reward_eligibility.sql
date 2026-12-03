CREATE OR REPLACE FUNCTION pulse_internal.settle_events()
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare e record;w record;g record;top_score bigint;ties int;winner uuid;winning_group text;outcome text;inserted uuid;
begin
 perform pg_advisory_xact_lock(944503);
 for e in select * from public.pulse_league_events where ends_at<=now() and kind not in ('cup','cup_qualifier','private') and not exists(select 1 from public.pulse_event_final_results f where f.event_id=pulse_league_events.id) order by ends_at,id loop
  winner:=null;winning_group:=null;top_score:=0;ties:=0;
  if e.kind in ('team','world') then
   with scores as (select coalesce(m.team,m.world_id::text) grp,count(v.user_id) points from public.pulse_league_entries x join public.pulse_league_members m using(event_id,user_id) left join public.pulse_league_votes v on v.event_id=x.event_id and v.entry_id=x.id where x.event_id=e.id group by 1)
   select coalesce(max(points),0) into top_score from scores;
   select count(*),min(grp) into ties,winning_group from (select coalesce(m.team,m.world_id::text) grp,count(v.user_id) points from public.pulse_league_entries x join public.pulse_league_members m using(event_id,user_id) left join public.pulse_league_votes v on v.event_id=x.event_id and v.entry_id=x.id where x.event_id=e.id group by 1) s where points=top_score;
  else
   select coalesce(max(points),0) into top_score from (select count(v.user_id) points from public.pulse_league_entries x left join public.pulse_league_votes v on v.event_id=x.event_id and v.entry_id=x.id where x.event_id=e.id group by x.id) s;
   select count(*) into ties from (select x.user_id,count(v.user_id) points from public.pulse_league_entries x left join public.pulse_league_votes v on v.event_id=x.event_id and v.entry_id=x.id where x.event_id=e.id group by x.user_id) s where points=top_score;
   if ties=1 then select x.user_id into winner from public.pulse_league_entries x left join public.pulse_league_votes v on v.event_id=x.event_id and v.entry_id=x.id where x.event_id=e.id group by x.user_id having count(v.user_id)=top_score;end if;
  end if;
  outcome:=case when top_score=0 then 'NO_CONTEST' when ties<>1 then 'DRAW' else 'WIN' end;
  if outcome<>'WIN' then winner:=null;winning_group:=null;end if;
  inserted:=null;
  insert into public.pulse_event_final_results(event_id,outcome,winner_id,winning_group,score) values(e.id,outcome,winner,winning_group,top_score) on conflict do nothing returning event_id into inserted;
  if inserted is null then continue;end if;
  if winner is not null and (e.creator_id is null or exists(select 1 from public.nexa_admin_roles r where r.user_id=e.creator_id and r.role='OWNER')) then insert into pulse_internal.competition_coin_awards values(winner,'EVENT',e.id,50,now()) on conflict do nothing;end if;
  if winning_group is not null and (e.creator_id is null or exists(select 1 from public.nexa_admin_roles r where r.user_id=e.creator_id and r.role='OWNER')) then
   insert into pulse_internal.competition_coin_awards(user_id,source_kind,source_id,coins)
   select x.user_id,'EVENT',e.id,25 from public.pulse_league_entries x join public.pulse_league_members m using(event_id,user_id) where x.event_id=e.id and coalesce(m.team,m.world_id::text)=winning_group on conflict do nothing;
  end if;
  for w in select user_id from public.pulse_league_members where event_id=e.id loop
   perform pulse_internal.send_notice(w.user_id,'results','نتيجة المنافسة',e.title||case when outcome='NO_CONTEST' then ' — لا أصوات مؤهلة' when outcome='DRAW' then ' — تعادل' when exists(select 1 from pulse_internal.competition_coin_awards a where a.user_id=w.user_id and a.source_kind='EVENT' and a.source_id=e.id) then ' — فوز ومكافأة' else ' — انتهت المنافسة' end,'passport','final-event:'||e.id);
  end loop;
 end loop;
 for e in select * from public.pulse_cup_seasons s where finished and champion is not null and not exists(select 1 from pulse_internal.competition_coin_awards a where a.source_kind='CUP' and a.source_id=s.id) loop
  if exists(select 1 from public.pulse_cup_matches m join public.pulse_league_entries x on x.event_id=m.event_id and x.user_id=e.champion join public.pulse_league_votes v on v.entry_id=x.id where m.season_id=e.id and m.winner=e.champion) then
   insert into pulse_internal.competition_coin_awards(user_id,source_kind,source_id,coins) values(e.champion,'CUP',e.id,150) on conflict do nothing;
   perform pulse_internal.send_notice(e.champion,'results','بطل كأس نيكسا','تم تتويجك واستلام 150 عملة','cup_bracket','cup-champion:'||e.id);
  end if;
 end loop;
end $function$
;
CREATE OR REPLACE FUNCTION pulse_internal.guard_daily_vote()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare eid uuid;author uuid;deadline timestamptz;
begin
 perform pg_advisory_xact_lock(944502);
 eid:=case when tg_op='DELETE' then old.entry_id else new.entry_id end;
 select e.user_id,p.ends_at into author,deadline from public.pulse_entries e join public.pulse_prompts p on p.id=e.prompt_id where e.id=eid;
 if tg_op='INSERT' and (new.user_id=author or deadline<=now()) then raise exception 'PULSE_VOTE_CLOSED_OR_SELF' using errcode='42501';end if;
 if tg_op='DELETE' and deadline<=now() then perform pulse_internal.settle_duels();end if;
 if tg_op='DELETE' then return old;else if auth.uid()=new.user_id then new.created_at:=now();end if;return new;end if;
end $function$
;
CREATE OR REPLACE FUNCTION pulse_internal.advance_cup()
 RETURNS void
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
declare s public.pulse_cup_seasons%rowtype; m public.pulse_cup_matches%rowtype; qid uuid; eid uuid; players uuid[]; n integer; i integer; round_no integer; winner_id uuid; a_votes bigint; b_votes bigint; a_exists boolean; b_exists boolean;
begin
 perform pg_advisory_xact_lock(944501);
 if not exists(select 1 from public.pulse_cup_seasons where season=date_trunc('month',now())::date) then
   insert into public.pulse_league_events(kind,title,description,starts_at,ends_at,creator_id,system_key)
   values('cup_qualifier','تصفيات كأس نيكسا','يتأهل أفضل 8 مشاركين حسب الأصوات؛ التعادل في التأهل يرجح الأسبق نشرًا.',now(),now()+interval '7 days',null,'cup:'||date_trunc('month',now())::date) returning id into qid;
   insert into public.pulse_cup_seasons(season,qualifier_id) values(date_trunc('month',now())::date,qid);
 end if;
 for s in select * from public.pulse_cup_seasons where not finished order by season loop
   if s.stage=0 then
     if exists(select 1 from public.pulse_league_events where id=s.qualifier_id and ends_at>now()) then continue;end if;
     select array_agg(t.user_id order by t.votes desc,t.created_at,t.id) into players from (
       select e.user_id,e.created_at,e.id,count(v.entry_id) votes from public.pulse_league_entries e left join public.pulse_league_votes v on v.entry_id=e.id
       where e.event_id=s.qualifier_id group by e.id,e.user_id,e.created_at having count(v.entry_id)>0 order by votes desc,e.created_at,e.id limit 8) t;
     n:=coalesce(cardinality(players),0);
     n:=case when n>=8 then 8 when n>=4 then 4 when n>=2 then 2 else 0 end;
     if n=0 then update public.pulse_cup_seasons set finished=true where id=s.id;continue;end if;
     players:=players[1:n];round_no:=1;
   else
     if exists(select 1 from public.pulse_cup_matches c join public.pulse_league_events e on e.id=c.event_id where c.season_id=s.id and c.round=s.stage and e.ends_at>now()) then continue;end if;
     for m in select * from public.pulse_cup_matches where season_id=s.id and round=s.stage and not finalized loop
       select exists(select 1 from public.pulse_league_entries where event_id=m.event_id and user_id=m.player_a),
         exists(select 1 from public.pulse_league_entries where event_id=m.event_id and user_id=m.player_b) into a_exists,b_exists;
       select count(v.entry_id) into a_votes from public.pulse_league_entries e left join public.pulse_league_votes v on v.entry_id=e.id where e.event_id=m.event_id and e.user_id=m.player_a;
       select count(v.entry_id) into b_votes from public.pulse_league_entries e left join public.pulse_league_votes v on v.entry_id=e.id where e.event_id=m.event_id and e.user_id=m.player_b;
       winner_id:=case when a_exists and not b_exists then m.player_a when b_exists and not a_exists then m.player_b when not a_exists and not b_exists then null when a_votes>=b_votes then m.player_a else m.player_b end;
       update public.pulse_cup_matches set winner=winner_id,finalized=true where season_id=m.season_id and round=m.round and slot=m.slot;
     end loop;
     select array_agg(t.winner order by t.slot) into players from (select winner,slot from public.pulse_cup_matches where season_id=s.id and round=s.stage and winner is not null union all select user_id,0 from public.pulse_cup_byes where season_id=s.id and round=s.stage) t;
     n:=coalesce(cardinality(players),0);
     if n<=1 then update public.pulse_cup_seasons set champion=players[1],finished=true where id=s.id;continue;end if;
     -- If a match had two no-shows, give the highest remaining seed a bye rather than invent an opponent.
     round_no:=s.stage+1;
     if n%2=1 then
       insert into public.pulse_cup_byes(season_id,round,user_id) values(s.id,round_no,players[1]) on conflict do nothing;
       players:=players[2:n];n:=n-1;
     end if;
   end if;
   for i in 1..(n/2) loop
      insert into public.pulse_league_events(kind,title,description,starts_at,ends_at,creator_id,system_key)
      values('cup','كأس نيكسا • الجولة '||round_no||' • مباراة '||i,'يتنافس المتأهلان بالنشر والتصويت؛ في تعادل الأصوات يتأهل المصنف الأعلى.',now(),now()+interval '2 days',null,'cup-match:'||s.id||':'||round_no||':'||i) returning id into eid;
      insert into public.pulse_cup_matches(season_id,round,slot,event_id,player_a,player_b) values(s.id,round_no,i,eid,players[i],players[n-i+1]);
   end loop;
   update public.pulse_cup_seasons set stage=round_no where id=s.id;
 end loop;
end $function$
;

create or replace function pulse_internal.guard_league_vote_clock() returns trigger language plpgsql security definer set search_path='' as $$
declare eventid uuid;ends timestamptz;starts timestamptz;
begin
 perform pg_advisory_xact_lock(944503);
 if tg_op='DELETE' then eventid:=old.event_id;else eventid:=new.event_id;end if;
 select starts_at,ends_at into starts,ends from public.pulse_league_events where id=eventid;
 if tg_op='INSERT' then
  if now()<starts or now()>=ends or exists(select 1 from public.pulse_league_entries e where e.id=new.entry_id and e.user_id=new.user_id) then raise exception 'PULSE_VOTE_CLOSED_OR_SELF' using errcode='42501';end if;
  if auth.uid()=new.user_id then new.created_at:=now();end if;
  return new;
 end if;
 if ends<=now() then perform pulse_internal.settle_events();end if;
 return old;
end $$;
revoke all on function pulse_internal.guard_league_vote_clock() from public,anon,authenticated;
create trigger pulse_guard_league_vote_clock before insert or delete on public.pulse_league_votes for each row execute function pulse_internal.guard_league_vote_clock();
create or replace function public.pulse_my_competition_awards() returns jsonb language sql stable security definer set search_path='' as $$
select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc),'[]'::jsonb) from (select source_kind,source_id,coins,created_at from pulse_internal.competition_coin_awards where user_id=auth.uid() order by created_at desc limit 100) x
$$;
create or replace function public.pulse_my_event_award(p_event uuid) returns bigint language sql stable security definer set search_path='' as $$
 select coalesce(sum(coins)::bigint,0) from pulse_internal.competition_coin_awards where user_id=auth.uid() and source_kind='EVENT' and source_id=p_event
$$;
revoke all on function public.pulse_my_event_award(uuid) from public,anon;
grant execute on function public.pulse_my_event_award(uuid) to authenticated;

