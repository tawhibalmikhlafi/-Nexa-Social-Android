-- Match the keyset ordering used by GroupRepositoryImpl for threaded comments.
create index if not exists idx_gpc_post_cursor
on public.group_post_comments (post_id, created_at asc, id asc)
where is_deleted = false;
