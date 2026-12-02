-- Nexa 2050 reactions to active stories: respects author visibility and existing stories RLS.
create table if not exists public.story_reactions (
    story_id uuid not null references public.stories(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    emoji text not null default '💜' check (char_length(emoji) between 1 and 12),
    created_at timestamptz not null default now(),
    primary key (story_id, user_id)
);
create index if not exists idx_story_reactions_user on public.story_reactions(user_id);
alter table public.story_reactions enable row level security;
create policy "story_reactions_read_visible" on public.story_reactions
for select to authenticated
using (exists (select 1 from public.stories s where s.id = story_id and s.expires_at > now()));
create policy "story_reactions_insert_own_visible" on public.story_reactions
for insert to authenticated
with check (user_id = (select auth.uid())
    and exists (select 1 from public.stories s
                where s.id = story_id and s.expires_at > now() and s.author_id <> (select auth.uid())));
create policy "story_reactions_update_own_visible" on public.story_reactions
for update to authenticated
using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid())
    and exists (select 1 from public.stories s
                where s.id = story_id and s.expires_at > now() and s.author_id <> (select auth.uid())));
create policy "story_reactions_delete_own" on public.story_reactions
for delete to authenticated using (user_id = (select auth.uid()));
revoke all on public.story_reactions from public, anon;
grant select, insert, update, delete on public.story_reactions to authenticated;
