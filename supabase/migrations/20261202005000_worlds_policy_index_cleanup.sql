-- Replace overlapping delete policies with one explicit authorization predicate.
drop policy if exists nexa_world_members_leave on public.nexa_world_members;
drop policy if exists nexa_world_members_remove_moderator on public.nexa_world_members;
create policy nexa_world_members_delete on public.nexa_world_members for delete to authenticated
 using (
   user_id=(select auth.uid())
   or exists(select 1 from public.nexa_worlds w
      where w.id=world_id and w.owner_id=(select auth.uid()))
   or (role='MEMBER' and nexa_internal.world_moderator(world_id))
 );
-- Cover foreign keys used for moderation, account deletion and pagination.
create index if not exists world_bans_user_idx on public.nexa_world_bans(user_id);
create index if not exists world_bans_moderator_idx on public.nexa_world_bans(banned_by);
create index if not exists world_events_creator_idx on public.nexa_world_events(creator_id);
create index if not exists world_invites_inviter_idx on public.nexa_world_invitations(invited_by);
create index if not exists world_comments_author_idx on public.nexa_world_post_comments(author_id);
create index if not exists world_comments_parent_idx on public.nexa_world_post_comments(parent_id);
create index if not exists world_reports_post_idx on public.nexa_world_reports(post_id);
create index if not exists world_reports_reporter_idx on public.nexa_world_reports(reporter_id);
create index if not exists world_requests_user_idx on public.nexa_world_requests(user_id);
create index if not exists world_spaces_creator_idx on public.nexa_world_spaces(creator_id);
