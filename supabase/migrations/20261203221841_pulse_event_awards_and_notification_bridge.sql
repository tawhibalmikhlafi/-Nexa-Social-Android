alter function public.guard_pulse_friend_challenge_response() security definer;
revoke all on function public.guard_pulse_friend_challenge_response() from public,anon,authenticated;
create or replace function pulse_internal.bridge_notice() returns trigger language plpgsql security definer set search_path='' as $$
begin
 insert into public.notifications(user_id,type,preview) values(new.user_id,'system','نبض نيكسا • '||new.title||' — '||left(new.body,180));
 return new;
end $$;
revoke all on function pulse_internal.bridge_notice() from public,anon,authenticated;
create trigger pulse_notice_to_system after insert on public.pulse_notices for each row execute function pulse_internal.bridge_notice();
create or replace function private.pulse_notify_friend_challenge() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if tg_op='INSERT' then
 perform pulse_internal.send_notice(new.challenged_user_id,'invites','تحداك صديق',coalesce((select display_name from public.profiles where id=new.challenger_id),'صديق')||case when new.message<>'' then ': '||left(new.message,100) else ' يدعوك إلى تحدي اليوم' end,'daily','friend-invite:'||new.id);
 elsif old.status='pending' and new.status in ('accepted','declined') then
 perform pulse_internal.send_notice(new.challenger_id,'invites','رد على تحدي الأصدقاء',case when new.status='accepted' then 'قبل صديقك التحدي' else 'رفض صديقك التحدي' end,'daily','friend-response:'||new.id);
 end if;
 return new;
end $$;
create table if not exists public.pulse_event_final_results(
 event_id uuid primary key references public.pulse_league_events(id) on delete cascade,
 outcome text not null check(outcome in ('WIN','DRAW','NO_CONTEST','CUP')),
 winner_id uuid references public.profiles(id) on delete set null,
 winning_group text,score bigint not null default 0,finalized_at timestamptz not null default now()
);
alter table public.pulse_event_final_results enable row level security;
revoke all on public.pulse_event_final_results from public,anon,authenticated;
grant select on public.pulse_event_final_results to authenticated;
create policy pulse_event_result_read on public.pulse_event_final_results for select to authenticated using(pulse_internal.can_read_event(event_id));
create or replace function pulse_internal.settle_events() returns void language plpgsql security definer set search_path='' as $$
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
  if winner is not null then insert into pulse_internal.competition_coin_awards values(winner,'EVENT',e.id,50,now()) on conflict do nothing;end if;
  if winning_group is not null then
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
end $$;
revoke all on function pulse_internal.settle_events() from public,anon,authenticated;
select cron.schedule('nexa-pulse-settle-events','*/5 * * * *','select pulse_internal.settle_events()');
create or replace function public.pulse_my_competition_awards() returns jsonb language sql stable security definer set search_path='' as $$
select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc),'[]'::jsonb) from (select source_kind,source_id,coins,created_at from pulse_internal.competition_coin_awards where user_id=auth.uid() order by created_at desc limit 100) x
$$;
revoke all on function public.pulse_my_competition_awards() from public,anon;
grant execute on function public.pulse_my_competition_awards() to authenticated;

