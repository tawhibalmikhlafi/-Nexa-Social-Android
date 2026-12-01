-- Security: reel interactions and views must not disclose or modify content
-- that the current authenticated user cannot see under clips RLS.
alter policy nexa_clip_comments_read on public.clip_comments
 using (not is_deleted and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_comments_insert on public.clip_comments
 with check (author_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_likes_read on public.clip_likes
 using (exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_likes_insert on public.clip_likes
 with check (user_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_saves_read on public.clip_saves
 using (user_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_saves_insert on public.clip_saves
 with check (user_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_views_select on public.clip_views
 using (user_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
alter policy nexa_clip_views_insert on public.clip_views
 with check (user_id = (select auth.uid()) and exists (select 1 from public.clips c where c.id = clip_id));
