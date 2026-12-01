-- Avoid RLS self-reference when validating threaded comment parent IDs.
create or replace function nexa_internal.world_comment_parent_matches(
 p_post_id uuid,p_parent_id uuid
)
returns boolean language sql stable security definer set search_path=''
as $$
 select p_parent_id is null or exists (
  select 1 from public.nexa_world_post_comments parent
  where parent.id=p_parent_id and parent.post_id=p_post_id
 )
$$;
revoke all on function nexa_internal.world_comment_parent_matches(uuid,uuid) from public,anon;
grant execute on function nexa_internal.world_comment_parent_matches(uuid,uuid) to authenticated;
drop policy if exists world_comments_create on public.nexa_world_post_comments;
create policy world_comments_create on public.nexa_world_post_comments for insert to authenticated
 with check(
  author_id=(select auth.uid())
  and exists(
    select 1 from public.nexa_world_posts p
    where p.id=post_id and nexa_internal.world_can_post(p.world_id))
  and nexa_internal.world_comment_parent_matches(post_id,parent_id)
 );
notify pgrst,'reload schema';
