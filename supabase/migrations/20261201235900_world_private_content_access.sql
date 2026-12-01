create or replace function nexa_internal.world_content_access(p_world_id uuid)
returns boolean language sql stable security definer set search_path=''
as $$
  select exists (
    select 1 from public.nexa_worlds w
    where w.id=p_world_id and (
      w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED')
      or w.owner_id=(select auth.uid())
      or exists(select 1 from public.nexa_world_members m
        where m.world_id=w.id and m.user_id=(select auth.uid()))
    )
  );
$$;
create or replace function nexa_internal.world_is_private(p_world_id uuid)
returns boolean language sql stable security definer set search_path=''
as $$
  select exists(select 1 from public.nexa_worlds where id=p_world_id and privacy='PRIVATE');
$$;
revoke all on function nexa_internal.world_content_access(uuid),nexa_internal.world_is_private(uuid) from public,anon;
grant execute on function nexa_internal.world_content_access(uuid),nexa_internal.world_is_private(uuid) to authenticated;

drop policy if exists nexa_world_posts_read on public.nexa_world_posts;
create policy nexa_world_posts_read on public.nexa_world_posts for select to authenticated
 using(nexa_internal.world_content_access(world_id));
drop policy if exists world_events_read on public.nexa_world_events;
create policy world_events_read on public.nexa_world_events for select to authenticated
 using(nexa_internal.world_content_access(world_id));
drop policy if exists world_spaces_read on public.nexa_world_spaces;
create policy world_spaces_read on public.nexa_world_spaces for select to authenticated
 using(nexa_internal.world_content_access(world_id));
drop policy if exists nexa_world_members_read on public.nexa_world_members;
create policy nexa_world_members_read on public.nexa_world_members for select to authenticated
 using (user_id=(select auth.uid()) or nexa_internal.world_content_access(world_id));
drop policy if exists world_requests_submit on public.nexa_world_requests;
create policy world_requests_submit on public.nexa_world_requests for insert to authenticated
 with check(
  user_id=(select auth.uid()) and status='PENDING' and
  nexa_internal.world_is_private(world_id) and
  not exists(select 1 from public.nexa_world_bans b where b.world_id=world_id and b.user_id=(select auth.uid()))
 );

-- Returns just the public metadata of a single known world identifier.
-- Users cannot enumerate private worlds through this function.
create or replace function public.nexa_world_preview(p_world_id uuid)
returns table(id uuid,name text,description text,category text,privacy text,created_at timestamptz)
language sql stable security definer set search_path=''
as $$
 select w.id,w.name,w.description,w.category,w.privacy,w.created_at
 from public.nexa_worlds w
 where w.id=p_world_id
$$;
revoke all on function public.nexa_world_preview(uuid) from public,anon;
grant execute on function public.nexa_world_preview(uuid) to authenticated;
notify pgrst,'reload schema';
