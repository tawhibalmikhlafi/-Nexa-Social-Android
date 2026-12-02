
create table public.pulse_league_events(
 id uuid primary key default gen_random_uuid(), creator_id uuid references auth.users(id) on delete cascade default auth.uid(),
 kind text not null check(kind in ('live','duel','team','world','weekly','monthly','custom')),
 title text not null check(char_length(trim(title)) between 3 and 100),
 description text not null check(char_length(trim(description)) between 3 and 500),
 starts_at timestamptz not null default now(), ends_at timestamptz not null,
 system_key text unique, check(ends_at>starts_at)
);
create table public.pulse_league_members(
 event_id uuid references public.pulse_league_events on delete cascade,
 user_id uuid references auth.users on delete cascade default auth.uid(),
 team text check(team in ('aurora','nova')), world_id uuid references public.nexa_worlds(id) on delete restrict,
 joined_at timestamptz not null default now(), primary key(event_id,user_id)
);
create table public.pulse_league_entries(
 id uuid primary key default gen_random_uuid(), event_id uuid not null, user_id uuid not null default auth.uid(),
 body text not null check(char_length(trim(body)) between 1 and 1000), created_at timestamptz not null default now(),
 unique(event_id,user_id), unique(event_id,id),
 foreign key(event_id,user_id) references public.pulse_league_members(event_id,user_id) on delete cascade
);
create table public.pulse_league_votes(
 event_id uuid not null, entry_id uuid not null, user_id uuid references auth.users on delete cascade default auth.uid(),
 created_at timestamptz not null default now(), primary key(event_id,user_id),
 foreign key(event_id,entry_id) references public.pulse_league_entries(event_id,id) on delete cascade
);
alter table public.pulse_league_events enable row level security;
alter table public.pulse_league_members enable row level security;
alter table public.pulse_league_entries enable row level security;
alter table public.pulse_league_votes enable row level security;
revoke all on public.pulse_league_events, public.pulse_league_members, public.pulse_league_entries, public.pulse_league_votes from public, anon, authenticated;
grant select on public.pulse_league_events, public.pulse_league_members, public.pulse_league_entries, public.pulse_league_votes to authenticated;
grant insert(kind,title,description,ends_at) on public.pulse_league_events to authenticated;
grant insert(event_id,team,world_id) on public.pulse_league_members to authenticated;
grant insert(event_id,body) on public.pulse_league_entries to authenticated;
grant insert(event_id,entry_id) on public.pulse_league_votes to authenticated;
grant delete on public.pulse_league_votes to authenticated;
create policy league_events_read on public.pulse_league_events for select to authenticated using(true);
create policy league_events_create on public.pulse_league_events for insert to authenticated with check(
 creator_id=auth.uid() and system_key is null and kind in ('custom','duel','team','live') and ends_at>now()+interval '5 minutes' and ends_at<=now()+interval '7 days'
);
create policy league_members_read on public.pulse_league_members for select to authenticated using(true);
create policy league_members_join on public.pulse_league_members for insert to authenticated with check(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at
 and ((e.kind='team' and team is not null and world_id is null) or
 (e.kind='world' and team is null and world_id is not null and exists(select 1 from public.nexa_world_members m where m.world_id=pulse_league_members.world_id and m.user_id=auth.uid())) or
 (e.kind not in ('team','world') and team is null and world_id is null)))
);
create policy league_entries_read on public.pulse_league_entries for select to authenticated using(true);
create policy league_entries_write on public.pulse_league_entries for insert to authenticated with check(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at)
);
create policy league_votes_read on public.pulse_league_votes for select to authenticated using(user_id=auth.uid());
-- Vote totals are public to signed-in users, individual voting choices stay private.
create policy league_votes_write on public.pulse_league_votes for insert to authenticated with check(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_entries s join public.pulse_league_events e on e.id=s.event_id
 where s.id=entry_id and s.event_id=pulse_league_votes.event_id and s.user_id<>auth.uid() and now()>=e.starts_at and now()<e.ends_at)
);
create policy league_votes_remove on public.pulse_league_votes for delete to authenticated using(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and now()<e.ends_at)
);
create index league_entries_event on public.pulse_league_entries(event_id,created_at desc);
create index league_votes_entry on public.pulse_league_votes(entry_id);
create index league_members_user on public.pulse_league_members(user_id,event_id);
-- Public aggregate only, no individual voter ids exposed. Non-exposed schema for privileged aggregation.
create schema if not exists pulse_internal;
revoke all on schema pulse_internal from public,anon,authenticated;
grant usage on schema pulse_internal to authenticated;
create function pulse_internal.league_vote_totals() returns table(entry_id uuid,votes bigint)
language sql stable security definer set search_path='' as $$
 select v.entry_id,count(*) from public.pulse_league_votes v where auth.uid() is not null group by v.entry_id
$$;
revoke all on function pulse_internal.league_vote_totals() from public,anon,authenticated;
grant execute on function pulse_internal.league_vote_totals() to authenticated;
create view public.pulse_league_scores with(security_invoker=true) as
select s.id,s.event_id,s.user_id,s.body,s.created_at,m.team,m.world_id,coalesce(t.votes,0) votes,
 coalesce(p.display_name,p.username,'مشارك') display_name
from public.pulse_league_entries s join public.pulse_league_members m using(event_id,user_id)
left join pulse_internal.league_vote_totals() t on t.entry_id=s.id left join public.profiles p on p.id=s.user_id;
create view public.pulse_league_board with(security_invoker=true) as
select q.user_id,coalesce(p.display_name,p.username,'مشارك') display_name,
 sum(q.xp)::bigint xp, q.period
from (
 select e.user_id,10::bigint xp, period.name period from public.pulse_entries e cross join
 (values ('day',date_trunc('day',now())),('week',date_trunc('week',now())),('month',date_trunc('month',now())),('all','epoch'::timestamptz)) period(name,start_at)
 where e.created_at>=period.start_at
 union all
 select s.user_id,20+2*s.votes,period.name from public.pulse_league_scores s cross join
 (values ('day',date_trunc('day',now())),('week',date_trunc('week',now())),('month',date_trunc('month',now())),('all','epoch'::timestamptz)) period(name,start_at)
 where s.created_at>=period.start_at
) q left join public.profiles p on p.id=q.user_id group by q.user_id,p.display_name,p.username,q.period;
create function public.pulse_league_progress() returns jsonb language sql stable security invoker set search_path='' as $$
 with days as (select distinct (created_at at time zone 'UTC')::date d from public.pulse_entries where user_id=auth.uid()),
 islands as (select d,d-(row_number() over(order by d))::int grp from days),
 runs as (select max(d) last_day,count(*) n from islands group by grp)
 select jsonb_build_object('xp',coalesce((select xp from public.pulse_league_board where user_id=auth.uid() and period='all'),0),
 'streak',coalesce((select n from runs where last_day >= (now() at time zone 'UTC')::date-1 order by last_day desc limit 1),0),
 'best_streak',coalesce((select max(n) from runs),0),
 'wins',(select count(*) from public.pulse_league_scores s join public.pulse_league_events e on e.id=s.event_id where s.user_id=auth.uid() and e.ends_at<=now() and s.votes>0 and not exists(select 1 from public.pulse_league_scores o where o.event_id=s.event_id and o.id<>s.id and o.votes>=s.votes)))
$$;
revoke all on function public.pulse_league_progress() from public,anon,authenticated;
grant execute on function public.pulse_league_progress() to authenticated;
revoke all on public.pulse_league_scores,public.pulse_league_board from public,anon,authenticated;
grant select on public.pulse_league_scores,public.pulse_league_board to authenticated;
create table public.pulse_league_rewards(
 user_id uuid references auth.users on delete cascade default auth.uid(), reward text check(reward in ('xp100','streak3','firstwin')), claimed_at timestamptz default now(),primary key(user_id,reward)
);
alter table public.pulse_league_rewards enable row level security;
revoke all on public.pulse_league_rewards from public,anon,authenticated;
grant select on public.pulse_league_rewards to authenticated;
grant insert(reward) on public.pulse_league_rewards to authenticated;
create policy league_rewards_read on public.pulse_league_rewards for select to authenticated using(user_id=auth.uid());
create policy league_rewards_claim on public.pulse_league_rewards for insert to authenticated with check(user_id=auth.uid() and (
 (reward='xp100' and (public.pulse_league_progress()->>'xp')::bigint>=100) or
 (reward='streak3' and (public.pulse_league_progress()->>'best_streak')::bigint>=3) or
 (reward='firstwin' and (public.pulse_league_progress()->>'wins')::bigint>=1)
));
create function pulse_internal.publish_leagues() returns void language sql security invoker set search_path='' as $$
 insert into public.pulse_league_events(creator_id,kind,title,description,starts_at,ends_at,system_key)
 select null,kind,title,description,start_at,end_at,kind||':'||start_at::text from (
 values
 ('live','النبض المباشر','شارك بفكرة اليوم وصوّت لمشاركة مميزة.',date_trunc('day',now()),date_trunc('day',now())+interval '1 day'),
 ('weekly','بطولة الأسبوع','شارك بإبداعك؛ الفائز هو صاحب أعلى تصويت.',date_trunc('week',now()),date_trunc('week',now())+interval '1 week'),
 ('monthly','بطولة الشهر','قدم أفضل إنجاز لك هذا الشهر.',date_trunc('month',now()),date_trunc('month',now())+interval '1 month'),
 ('world','بطولة العوالم','انضم باسم عالم أنت عضو فيه؛ مجموع الأصوات يحدد العالم الفائز.',date_trunc('week',now()),date_trunc('week',now())+interval '1 week'),
 ('team','تحدي الفرق','اختر فريق أورورا أو نوفا وشارك في المنافسة.',date_trunc('week',now()),date_trunc('week',now())+interval '1 week')
 ) t(kind,title,description,start_at,end_at) on conflict(system_key) do nothing
$$;
revoke all on function pulse_internal.publish_leagues() from public,anon,authenticated;
select pulse_internal.publish_leagues();
select cron.schedule('nexa-pulse-league-publish','5 * * * *','select pulse_internal.publish_leagues()');
