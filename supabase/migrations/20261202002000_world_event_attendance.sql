create table if not exists public.nexa_world_event_rsvps (
 event_id uuid not null references public.nexa_world_events(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(event_id,user_id)
);
create index if not exists world_event_rsvps_user_idx on public.nexa_world_event_rsvps(user_id);
alter table public.nexa_world_event_rsvps enable row level security;
create policy world_rsvp_select on public.nexa_world_event_rsvps for select to authenticated
 using(exists(select 1 from public.nexa_world_events e where e.id=event_id));
create policy world_rsvp_insert on public.nexa_world_event_rsvps for insert to authenticated
 with check(user_id=(select auth.uid()) and exists(
  select 1 from public.nexa_world_events e where e.id=event_id
    and nexa_internal.world_can_post(e.world_id)));
create policy world_rsvp_delete on public.nexa_world_event_rsvps for delete to authenticated
 using(user_id=(select auth.uid()));
create or replace function public.nexa_world_event_rsvp_counts()
returns table(event_id uuid, attending_count bigint)
language sql stable security invoker set search_path=''
as $$ select r.event_id,count(*)::bigint from public.nexa_world_event_rsvps r group by r.event_id $$;
revoke all on function public.nexa_world_event_rsvp_counts() from public,anon;
grant execute on function public.nexa_world_event_rsvp_counts() to authenticated;
do $$ begin
 if not exists(select 1 from pg_publication_tables where pubname='supabase_realtime'
   and schemaname='public' and tablename='nexa_world_event_rsvps') then
   alter publication supabase_realtime add table public.nexa_world_event_rsvps;
 end if;
end $$;
notify pgrst,'reload schema';