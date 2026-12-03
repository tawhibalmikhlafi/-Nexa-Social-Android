create or replace function public.nexa_profile_can_read_post(p_post uuid) returns boolean language sql stable security definer set search_path='' as $$
select exists(select 1 from public.posts where id=p_post and archived_at is null)
$$;
revoke all on function public.nexa_profile_can_read_post(uuid) from public,anon;
grant execute on function public.nexa_profile_can_read_post(uuid) to authenticated;
create or replace function public.nexa_can_view_post(target_post_id uuid) returns boolean language sql stable security definer set search_path='' as $$
 select exists(select 1 from public.posts p where p.id=target_post_id and p.archived_at is null and (
 p.author_id=auth.uid() or (public.nexa_can_view_profile(p.author_id) and p.audience in ('PUBLIC_LOCAL','FOLLOWERS') and (p.audience='PUBLIC_LOCAL' or exists(select 1 from public.follows f where f.follower_id=auth.uid() and f.following_id=p.author_id)))))
$$;
create or replace function public.nexa_guard_profile_post_fields() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if current_user in ('authenticated','anon') then
   if tg_op='INSERT' then
     if new.profile_pinned or new.archived_at is not null then raise exception 'PROFILE_ACTION_REQUIRED' using errcode='42501'; end if;
   elsif new.profile_pinned is distinct from old.profile_pinned or new.archived_at is distinct from old.archived_at then raise exception 'PROFILE_ACTION_REQUIRED' using errcode='42501';
   end if;
 end if;
 return new;
end $$;
drop trigger if exists nexa_guard_profile_post_fields on public.posts;
create trigger nexa_guard_profile_post_fields before insert or update on public.posts for each row execute function public.nexa_guard_profile_post_fields();
