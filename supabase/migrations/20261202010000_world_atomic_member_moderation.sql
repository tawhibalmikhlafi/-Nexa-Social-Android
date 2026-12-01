-- Atomic moderation prevents a partial ban where the banned user remains a member.
create or replace function public.nexa_world_remove_member(
 p_world_id uuid,p_user_id uuid,p_ban boolean
)
returns boolean language plpgsql security definer set search_path=''
as $$
declare
 caller uuid := (select auth.uid());
 target_role text;
 caller_is_owner boolean;
 affected bigint;
begin
 if caller is null or not nexa_internal.world_moderator(p_world_id) then
  raise exception 'Not authorized to moderate this world' using errcode='42501';
 end if;
 select exists(select 1 from public.nexa_worlds w
  where w.id=p_world_id and w.owner_id=caller) into caller_is_owner;
 if exists(select 1 from public.nexa_worlds w
     where w.id=p_world_id and w.owner_id=p_user_id) or p_user_id=caller then
    raise exception 'Cannot remove owner or self' using errcode='42501';
 end if;
 select m.role into target_role from public.nexa_world_members m
 where m.world_id=p_world_id and m.user_id=p_user_id for update;
 if target_role='MODERATOR' and not caller_is_owner then
  raise exception 'Only world owner may remove a moderator' using errcode='42501';
 end if;
 if p_ban then
  insert into public.nexa_world_bans(world_id,user_id,banned_by)
  values(p_world_id,p_user_id,caller) on conflict (world_id,user_id) do nothing;
 end if;
 delete from public.nexa_world_members m
 where m.world_id=p_world_id and m.user_id=p_user_id;
 get diagnostics affected = row_count;
 return p_ban or affected>0;
end $$;
revoke all on function public.nexa_world_remove_member(uuid,uuid,boolean) from public,anon;
grant execute on function public.nexa_world_remove_member(uuid,uuid,boolean) to authenticated;

create or replace function nexa_internal.world_member_key_guard()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.user_id is distinct from old.user_id then
  raise exception 'Membership identity is immutable' using errcode='42501';
 end if;
 return new;
end $$;
drop trigger if exists world_member_key_guard on public.nexa_world_members;
create trigger world_member_key_guard before update on public.nexa_world_members
 for each row execute function nexa_internal.world_member_key_guard();

create or replace function nexa_internal.world_request_key_guard()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.user_id is distinct from old.user_id then
  raise exception 'Request identity is immutable' using errcode='42501';
 end if;
 return new;
end $$;
drop trigger if exists world_request_key_guard on public.nexa_world_requests;
create trigger world_request_key_guard before update on public.nexa_world_requests
 for each row execute function nexa_internal.world_request_key_guard();

create or replace function nexa_internal.world_invitation_key_guard()
returns trigger language plpgsql security invoker set search_path=''
as $$
begin
 if new.world_id is distinct from old.world_id or new.recipient_id is distinct from old.recipient_id then
  raise exception 'Invitation recipient and world are immutable' using errcode='42501';
 end if;
 return new;
end $$;
drop trigger if exists world_invitation_key_guard on public.nexa_world_invitations;
create trigger world_invitation_key_guard before update on public.nexa_world_invitations
 for each row execute function nexa_internal.world_invitation_key_guard();
notify pgrst,'reload schema';
