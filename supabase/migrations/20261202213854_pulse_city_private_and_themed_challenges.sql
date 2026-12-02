
alter table public.pulse_league_events drop constraint pulse_league_events_kind_check;
alter table public.pulse_league_events add constraint pulse_league_events_kind_check check(kind in ('live','duel','team','world','weekly','monthly','custom','lightning','charity','talent','creative','collab','country','opinion','private'));
create table public.pulse_private_invites(event_id uuid references public.pulse_league_events on delete cascade,recipient_id uuid references auth.users on delete cascade,primary key(event_id,recipient_id));
alter table public.pulse_private_invites enable row level security;
revoke all on public.pulse_private_invites from public,anon,authenticated;
grant select,insert,delete on public.pulse_private_invites to authenticated;
create function pulse_internal.can_read_event(p_event uuid) returns boolean language sql stable security definer set search_path='' as $$
 select auth.uid() is not null and exists(select 1 from public.pulse_league_events e where e.id=p_event and (e.kind<>'private' or e.creator_id=auth.uid() or exists(select 1 from public.pulse_private_invites i where i.event_id=e.id and i.recipient_id=auth.uid())))
$$;
create function pulse_internal.owns_private_event(p_event uuid) returns boolean language sql stable security definer set search_path='' as $$
 select exists(select 1 from public.pulse_league_events where id=p_event and creator_id=auth.uid() and kind='private' and ends_at>now())
$$;
revoke all on function pulse_internal.can_read_event(uuid),pulse_internal.owns_private_event(uuid) from public,anon,authenticated;
grant execute on function pulse_internal.can_read_event(uuid),pulse_internal.owns_private_event(uuid) to authenticated;
create policy pulse_private_invites_read on public.pulse_private_invites for select to authenticated using(recipient_id=auth.uid() or pulse_internal.owns_private_event(event_id));
create policy pulse_private_invites_write on public.pulse_private_invites for insert to authenticated with check(pulse_internal.owns_private_event(event_id) and exists(select 1 from public.pulse_get_mutual_friends() f where f.id=recipient_id));
-- No revocation after someone joins, preserving their access and entries.
create policy pulse_private_invites_delete on public.pulse_private_invites for delete to authenticated using(pulse_internal.owns_private_event(event_id) and not exists(select 1 from public.pulse_league_members m where m.event_id=pulse_private_invites.event_id and m.user_id=recipient_id));
alter policy league_events_read on public.pulse_league_events using(pulse_internal.can_read_event(id));
alter policy league_events_create on public.pulse_league_events with check(creator_id=auth.uid() and system_key is null and kind in ('custom','duel','team','live','lightning','charity','talent','creative','collab','country','opinion','private') and ends_at>now()+interval '3 minutes' and ends_at<=now()+interval '7 days');
alter policy league_members_read on public.pulse_league_members using(pulse_internal.can_read_event(event_id));
alter policy league_entries_read on public.pulse_league_entries using(pulse_internal.can_read_event(event_id));
create or replace function pulse_internal.league_vote_totals() returns table(entry_id uuid,votes bigint) language sql stable security definer set search_path='' as $$
 select v.entry_id,count(*) from public.pulse_league_votes v where pulse_internal.can_read_event(v.event_id) group by v.entry_id
$$;
-- Public scoreboard excludes private challenges even for invited users.
create or replace view public.pulse_league_board with(security_invoker=true) as
select q.user_id,coalesce(p.display_name,p.username,'مشارك') display_name,sum(q.xp)::bigint xp,q.period
from (
 select e.user_id,10::bigint xp,period.name period from public.pulse_entries e cross join
 (values ('day',date_trunc('day',now())),('week',date_trunc('week',now())),('month',date_trunc('month',now())),('all','epoch'::timestamptz)) period(name,start_at)
 where e.created_at>=period.start_at
 union all
 select s.user_id,20+2*s.votes,period.name from public.pulse_league_scores s join public.pulse_league_events e on e.id=s.event_id cross join
 (values ('day',date_trunc('day',now())),('week',date_trunc('week',now())),('month',date_trunc('month',now())),('all','epoch'::timestamptz)) period(name,start_at)
 where s.created_at>=period.start_at and e.kind<>'private'
) q left join public.profiles p on p.id=q.user_id group by q.user_id,p.display_name,p.username,q.period;
-- Seed real open themed challenges, not fictional participants or results.
insert into public.pulse_league_events(creator_id,kind,title,description,starts_at,ends_at,system_key)
select null,k,t,d,now(),now()+interval '7 days','city_launch:'||k from (values
('charity','نبض الخير','شارك مبادرة تطوعية آمنة، بلا طلب أموال أو نشر بيانات الآخرين.'),
('talent','نبض المواهب','عرّفنا بموهبة لديك وشارك وصفًا لعملك.'),
('creative','تحدي الإبداع','قدّم فكرة إبداعية أصلية في الكتابة أو التصميم.'),
('collab','نبض التعاون','أضف فكرة تكمل أفكار المجتمع في مشروع مشترك.'),
('country','نبض الثقافات','شارك تقليدًا ثقافيًا تحبه دون تحديد موقعك الشخصي.'),
('opinion','نبض الرأي','ما الفكرة التي تجعل مجتمع نيكسا أفضل؟ شارك وصوّت.')) t(k,t,d)
on conflict(system_key) do nothing;
