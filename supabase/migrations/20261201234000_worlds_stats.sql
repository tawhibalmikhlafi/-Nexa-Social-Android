create or replace function public.nexa_world_stats()
returns table(world_id uuid, member_count bigint, post_count bigint)
language sql stable security invoker set search_path=''
as $$
 select w.id,
  (1 + (select count(*) from public.nexa_world_members m where m.world_id=w.id and m.user_id<>w.owner_id))::bigint,
  (select count(*) from public.nexa_world_posts p where p.world_id=w.id)::bigint
 from public.nexa_worlds w
$$;
revoke all on function public.nexa_world_stats() from public,anon;
grant execute on function public.nexa_world_stats() to authenticated;
notify pgrst,'reload schema';
