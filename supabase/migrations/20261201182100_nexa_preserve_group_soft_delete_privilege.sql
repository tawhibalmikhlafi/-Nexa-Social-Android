-- Existing group moderation uses soft deletion via is_deleted updates.
grant update(is_deleted) on public.group_posts to authenticated;
