alter table public.posts add column if not exists profile_pinned boolean not null default false, add column if not exists archived_at timestamptz;
create index if not exists nexa_profile_post_order on public.posts(author_id,profile_pinned desc,created_at desc);
drop policy if exists nexa_hide_archived_posts on public.posts;
create policy nexa_hide_archived_posts on public.posts as restrictive for select to authenticated using(archived_at is null);
create or replace function public.nexa_profile_set_post(p_post uuid,p_action text) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();
begin
 if me is null or p_action not in ('PIN','UNPIN','ARCHIVE','RESTORE') then return false; end if;
 perform pg_advisory_xact_lock(hashtextextended(me::text,731));
 if not exists(select 1 from public.posts where id=p_post and author_id=me and community_id is null) then return false; end if;
 if p_action='PIN' then
  if (select count(*) from public.posts where author_id=me and profile_pinned and archived_at is null and id<>p_post)>=3 then return false; end if;
  update public.posts set profile_pinned=true where id=p_post and archived_at is null;
 elsif p_action='UNPIN' then update public.posts set profile_pinned=false where id=p_post;
 elsif p_action='ARCHIVE' then update public.posts set archived_at=now(),profile_pinned=false where id=p_post;
 else update public.posts set archived_at=null where id=p_post;
 end if;
 return found;
end $$;
revoke all on function public.nexa_profile_set_post(uuid,text) from public,anon;
grant execute on function public.nexa_profile_set_post(uuid,text) to authenticated;
create or replace function public.nexa_profile_archive() returns jsonb language sql stable security definer set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(x) order by x.archived_at desc),'[]'::jsonb) from (select id,text,archived_at from public.posts where author_id=auth.uid() and archived_at is not null and community_id is null order by archived_at desc limit 100) x
$$;
revoke all on function public.nexa_profile_archive() from public,anon;
grant execute on function public.nexa_profile_archive() to authenticated;
create or replace function public.nexa_profile_overview(p_user uuid) returns jsonb language sql stable security definer set search_path='' as $$
 select jsonb_build_object(
 'can_view',public.nexa_can_view_profile(p_user),
 'can_message',public.nexa_can_message(p_user),
 'is_owner',exists(select 1 from public.nexa_admin_roles r where r.user_id=p_user and r.role='OWNER'),
 'pinned',case when public.nexa_can_view_profile(p_user) then coalesce((select jsonb_agg(p.id) from public.posts p where p.author_id=p_user and p.profile_pinned and p.archived_at is null and public.nexa_can_view_post(p.id) and nexa_content_guard.visible('POST',p.id)),'[]'::jsonb) else '[]'::jsonb end,
 'mutual_count',case when public.nexa_can_view_profile(p_user) and coalesce((select s.show_followers_list from public.user_privacy_settings s where s.user_id=p_user),true) then (select count(*) from public.follows a join public.follows b on a.following_id=b.following_id where a.follower_id=auth.uid() and b.follower_id=p_user and a.following_id not in(auth.uid(),p_user) and public.nexa_can_view_profile(a.following_id)) else null end,
 'balance',case when p_user=auth.uid() then pulse_internal.coin_balance(p_user) else null end,
 'badges',case when public.nexa_can_view_profile(p_user) then coalesce((select jsonb_agg(jsonb_build_object('code',a.achievement_code,'featured',a.is_featured) order by a.is_featured desc,a.unlocked_at desc) from public.nexa_profile_achievements a where a.user_id=p_user and a.unlocked_at is not null and (a.is_visible or p_user=auth.uid())),'[]'::jsonb) else '[]'::jsonb end
 ) where auth.uid() is not null
$$;
revoke all on function public.nexa_profile_overview(uuid) from public,anon;
grant execute on function public.nexa_profile_overview(uuid) to authenticated;
