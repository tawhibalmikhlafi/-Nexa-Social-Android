create or replace function public.nexa_profile_cosmetics(p_user uuid) returns jsonb language sql stable security definer set search_path='' as $$
select case when auth.uid() is not null and public.nexa_can_view_profile(p_user) then
 (select jsonb_build_object('frame',e.frame_id,'theme',e.theme_id,'badge',e.badge_id)
 from public.pulse_shop_equipped e where e.user_id=p_user)
 else null end
$$;
revoke all on function public.nexa_profile_cosmetics(uuid) from public,anon;
grant execute on function public.nexa_profile_cosmetics(uuid) to authenticated;