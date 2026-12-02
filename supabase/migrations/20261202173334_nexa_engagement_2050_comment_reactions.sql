-- Nexa 2050: comment-level reactions inherit the original comment's RLS visibility.
-- Applied to production Supabase with migration version 20261202173334.
create table if not exists public.clip_comment_reactions (
    comment_id uuid not null references public.clip_comments(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    emoji text not null default '💜' check (char_length(emoji) between 1 and 12),
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);
create table if not exists public.group_comment_reactions (
    comment_id uuid not null references public.group_post_comments(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    emoji text not null default '💜' check (char_length(emoji) between 1 and 12),
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);
create index if not exists idx_clip_comment_reactions_user on public.clip_comment_reactions(user_id);
create index if not exists idx_group_comment_reactions_user on public.group_comment_reactions(user_id);

alter table public.clip_comment_reactions enable row level security;
alter table public.group_comment_reactions enable row level security;

create policy "clip_comment_reactions_read_visible" on public.clip_comment_reactions
for select to authenticated
using (exists (select 1 from public.clip_comments c
              where c.id = comment_id and c.is_deleted = false));
create policy "clip_comment_reactions_insert_own_visible" on public.clip_comment_reactions
for insert to authenticated
with check (user_id = (select auth.uid())
    and exists (select 1 from public.clip_comments c
                where c.id = comment_id and c.is_deleted = false));
create policy "clip_comment_reactions_update_own_visible" on public.clip_comment_reactions
for update to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid())
    and exists (select 1 from public.clip_comments c
                where c.id = comment_id and c.is_deleted = false));
create policy "clip_comment_reactions_delete_own" on public.clip_comment_reactions
for delete to authenticated using (user_id = (select auth.uid()));

create policy "group_comment_reactions_read_visible" on public.group_comment_reactions
for select to authenticated
using (exists (select 1 from public.group_post_comments c
              where c.id = comment_id and c.is_deleted = false));
create policy "group_comment_reactions_insert_own_visible" on public.group_comment_reactions
for insert to authenticated
with check (user_id = (select auth.uid())
    and exists (select 1 from public.group_post_comments c
                where c.id = comment_id and c.is_deleted = false));
create policy "group_comment_reactions_update_own_visible" on public.group_comment_reactions
for update to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid())
    and exists (select 1 from public.group_post_comments c
                where c.id = comment_id and c.is_deleted = false));
create policy "group_comment_reactions_delete_own" on public.group_comment_reactions
for delete to authenticated using (user_id = (select auth.uid()));

revoke all on public.clip_comment_reactions from public, anon;
revoke all on public.group_comment_reactions from public, anon;
grant select, insert, update, delete on public.clip_comment_reactions to authenticated;
grant select, insert, update, delete on public.group_comment_reactions to authenticated;
