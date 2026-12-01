create or replace function public.nexa_world_post_comment_counts()
returns table(post_id uuid, comment_count bigint)
language sql stable security invoker set search_path=''
as $$
 select c.post_id,count(*)::bigint from public.nexa_world_post_comments c group by c.post_id
$$;
revoke all on function public.nexa_world_post_comment_counts() from public,anon;
grant execute on function public.nexa_world_post_comment_counts() to authenticated;
notify pgrst,'reload schema';