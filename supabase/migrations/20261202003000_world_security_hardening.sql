-- Ownership and parent relationships are immutable even through direct PostgREST PATCH.
create or replace function nexa_internal.world_post_immutable_keys()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.author_id is distinct from old.author_id then
  raise exception 'World post ownership cannot be changed' using errcode='42501';
 end if;
 return new;
end $$;
create or replace function nexa_internal.world_comment_immutable_keys()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.post_id is distinct from old.post_id or new.author_id is distinct from old.author_id
    or new.parent_id is distinct from old.parent_id then
  raise exception 'Comment author and parent cannot change' using errcode='42501';
 end if;
 return new;
end $$;
create or replace function nexa_internal.world_space_immutable_keys()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.creator_id is distinct from old.creator_id then
  raise exception 'Space ownership cannot change' using errcode='42501';
 end if;
 return new;
end $$;
create or replace function nexa_internal.world_event_immutable_keys()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.creator_id is distinct from old.creator_id then
  raise exception 'Event ownership cannot change' using errcode='42501';
 end if;
 return new;
end $$;
drop trigger if exists world_post_immutable_keys on public.nexa_world_posts;
create trigger world_post_immutable_keys before update on public.nexa_world_posts
for each row execute function nexa_internal.world_post_immutable_keys();
drop trigger if exists world_comment_immutable_keys on public.nexa_world_post_comments;
create trigger world_comment_immutable_keys before update on public.nexa_world_post_comments
for each row execute function nexa_internal.world_comment_immutable_keys();
drop trigger if exists world_space_immutable_keys on public.nexa_world_spaces;
create trigger world_space_immutable_keys before update on public.nexa_world_spaces
for each row execute function nexa_internal.world_space_immutable_keys();
drop trigger if exists world_event_immutable_keys on public.nexa_world_events;
create trigger world_event_immutable_keys before update on public.nexa_world_events
for each row execute function nexa_internal.world_event_immutable_keys();

drop policy if exists world_reaction_insert on public.nexa_world_post_reactions;
create policy world_reaction_insert on public.nexa_world_post_reactions for insert to authenticated
 with check(user_id=(select auth.uid()) and exists(
  select 1 from public.nexa_world_posts p where p.id=post_id
  and nexa_internal.world_can_post(p.world_id)));
drop policy if exists world_reaction_update on public.nexa_world_post_reactions;
create policy world_reaction_update on public.nexa_world_post_reactions for update to authenticated
 using(user_id=(select auth.uid()))
 with check(user_id=(select auth.uid()) and exists(
  select 1 from public.nexa_world_posts p where p.id=post_id
  and nexa_internal.world_can_post(p.world_id)));

-- Moderators may kick regular members, but only the owner can remove moderators.
drop policy if exists nexa_world_members_remove_moderator on public.nexa_world_members;
create policy nexa_world_members_remove_moderator on public.nexa_world_members for delete to authenticated
 using (
   exists(select 1 from public.nexa_worlds w
      where w.id=world_id and w.owner_id=(select auth.uid()))
   or (role='MEMBER' and nexa_internal.world_moderator(world_id))
 );
drop policy if exists world_bans_moderate on public.nexa_world_bans;
create policy world_bans_moderate on public.nexa_world_bans for insert to authenticated
 with check (
  banned_by=(select auth.uid()) and nexa_internal.world_moderator(world_id)
  and not exists(select 1 from public.nexa_worlds w
     where w.id=world_id and w.owner_id=user_id)
  and (
    exists(select 1 from public.nexa_worlds w where w.id=world_id and w.owner_id=(select auth.uid()))
    or not exists(select 1 from public.nexa_world_members m
       where m.world_id=world_id and m.user_id=user_id and m.role='MODERATOR')
  )
 );

-- Remove obsolete attendance records when a user leaves or is removed.
create or replace function nexa_internal.clear_world_attendance_on_leave()
returns trigger language plpgsql security definer set search_path=''
as $$
begin
 delete from public.nexa_world_event_rsvps r
 using public.nexa_world_events e
 where r.event_id=e.id and e.world_id=old.world_id and r.user_id=old.user_id;
 return old;
end $$;
drop trigger if exists clear_world_attendance_on_leave on public.nexa_world_members;
create trigger clear_world_attendance_on_leave after delete on public.nexa_world_members
for each row execute function nexa_internal.clear_world_attendance_on_leave();
