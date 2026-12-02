
alter table public.pulse_league_events drop constraint pulse_league_events_kind_check;
alter table public.pulse_league_events add constraint pulse_league_events_kind_check check(kind in ('live','duel','team','world','weekly','monthly','custom','lightning','charity','talent','creative','collab','country','opinion','private','cup','cup_qualifier'));
create table public.pulse_cup_seasons(
 id uuid primary key default gen_random_uuid(), season date not null unique, qualifier_id uuid not null references public.pulse_league_events on delete restrict,
 stage integer not null default 0, champion uuid references auth.users on delete set null, finished boolean not null default false
);
create table public.pulse_cup_matches(
 season_id uuid references public.pulse_cup_seasons on delete cascade, round integer not null, slot integer not null,
 event_id uuid not null unique references public.pulse_league_events on delete restrict,
 player_a uuid not null references auth.users on delete cascade, player_b uuid not null references auth.users on delete cascade,
 winner uuid references auth.users on delete set null, finalized boolean not null default false,
 primary key(season_id,round,slot),check(player_a<>player_b),check(winner is null or winner in (player_a,player_b))
);
alter table public.pulse_cup_seasons enable row level security;
alter table public.pulse_cup_matches enable row level security;
revoke all on public.pulse_cup_seasons,public.pulse_cup_matches from public,anon,authenticated;
grant select on public.pulse_cup_seasons,public.pulse_cup_matches to authenticated;
create policy cup_seasons_read on public.pulse_cup_seasons for select to authenticated using(true);
create policy cup_matches_read on public.pulse_cup_matches for select to authenticated using(true);
-- Cup participants are preselected by the qualifying round; the public may vote.
alter policy league_members_join on public.pulse_league_members with check(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at
 and ((e.kind='team' and team is not null and world_id is null) or
 (e.kind='world' and team is null and world_id is not null and exists(select 1 from public.nexa_world_members m join public.nexa_worlds w on w.id=m.world_id where m.world_id=pulse_league_members.world_id and m.user_id=auth.uid() and w.privacy='PUBLIC_LISTED')) or
 (e.kind='cup' and team is null and world_id is null and exists(select 1 from public.pulse_cup_matches c where c.event_id=e.id and auth.uid() in(c.player_a,c.player_b))) or
 (e.kind not in ('team','world','cup') and team is null and world_id is null)))
);
create function pulse_internal.advance_cup() returns void language plpgsql security invoker set search_path='' as $$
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
       where e.event_id=s.qualifier_id group by e.id,e.user_id,e.created_at order by votes desc,e.created_at,e.id limit 8) t;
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
end $$;
create table public.pulse_cup_byes(season_id uuid references public.pulse_cup_seasons on delete cascade,round integer,user_id uuid references auth.users on delete cascade,primary key(season_id,round,user_id));
alter table public.pulse_cup_byes enable row level security;
revoke all on public.pulse_cup_byes from public,anon,authenticated;
grant select on public.pulse_cup_byes to authenticated;
create policy cup_byes_read on public.pulse_cup_byes for select to authenticated using(true);
-- Include previously recorded byes in the next round, using deterministic seed order.

revoke all on function pulse_internal.advance_cup() from public,anon,authenticated;
select pulse_internal.advance_cup();
select cron.schedule('nexa-pulse-cup-advance','10 * * * *','select pulse_internal.advance_cup()');
create view public.pulse_cup_bracket with(security_invoker=true) as
select m.season_id,m.round,m.slot,m.event_id,m.player_a,m.player_b,m.winner,m.finalized,e.ends_at,
 coalesce(a.display_name,a.username,'مشارك') player_a_name,coalesce(b.display_name,b.username,'مشارك') player_b_name,
 coalesce(w.display_name,w.username,'') winner_name
from public.pulse_cup_matches m join public.pulse_league_events e on e.id=m.event_id
left join public.profiles a on a.id=m.player_a left join public.profiles b on b.id=m.player_b left join public.profiles w on w.id=m.winner;
revoke all on public.pulse_cup_bracket from public,anon,authenticated;
grant select on public.pulse_cup_bracket to authenticated;
create view public.pulse_world_league_table with(security_invoker=true) as
with rankings as (
 select g.*,e.ends_at,dense_rank() over(partition by g.event_id order by g.votes desc) position,
 count(*) over(partition by g.event_id,g.votes) tied
 from public.pulse_league_group_scores g join public.pulse_league_events e on e.id=g.event_id
 where e.kind='world' and e.ends_at<=now() and e.ends_at>=date_trunc('month',now())
)
select group_id,group_name,count(*) played,sum(case when position=1 and votes>0 and tied=1 then 3 when position=1 and votes>0 then 1 else 0 end)::bigint points,sum(votes)::bigint votes
from rankings group by group_id,group_name;
revoke all on public.pulse_world_league_table from public,anon,authenticated;
grant select on public.pulse_world_league_table to authenticated;
