-- Already applied in Nexa Supabase (20261202180756).
-- Adds verified same-entry reply threading and comment emoji reactions.
alter table public.pulse_comments add column if not exists parent_id uuid
  references public.pulse_comments(id) on delete set null;
create index if not exists pulse_comments_thread_idx
  on public.pulse_comments(entry_id, parent_id, created_at desc, id);

create or replace function public.nexa_guard_pulse_comment_parent()
returns trigger language plpgsql
set search_path = pg_catalog, public
as $function$
begin
  if tg_op = 'UPDATE' and (
    new.id is distinct from old.id
    or new.entry_id is distinct from old.entry_id
    or new.user_id is distinct from old.user_id
    or (new.parent_id is not null and new.parent_id is distinct from old.parent_id)
  ) then raise exception 'PULSE_COMMENT_RELATION_IMMUTABLE';
  end if;
  if new.parent_id is not null and (
    new.parent_id = new.id
    or not exists (
      select 1 from public.pulse_comments p
      where p.id = new.parent_id and p.entry_id = new.entry_id
    )
  ) then raise exception 'PULSE_COMMENT_PARENT_INVALID';
  end if;
  return new;
end;
$function$;
revoke all on function public.nexa_guard_pulse_comment_parent()
  from public, anon, authenticated;
drop trigger if exists trg_nexa_pulse_parent_guard on public.pulse_comments;
create trigger trg_nexa_pulse_parent_guard
before insert or update of id, entry_id, user_id, parent_id
on public.pulse_comments for each row
execute function public.nexa_guard_pulse_comment_parent();

create table if not exists public.pulse_comment_reactions (
  comment_id uuid not null references public.pulse_comments(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  emoji text not null default '💜' check (char_length(emoji) between 1 and 12),
  created_at timestamptz not null default now(),
  primary key (comment_id, user_id)
);
create index if not exists pulse_comment_reactions_user_idx
  on public.pulse_comment_reactions(user_id);
alter table public.pulse_comment_reactions enable row level security;
create policy "pulse_comment_reactions_read"
on public.pulse_comment_reactions for select to authenticated
using (exists (select 1 from public.pulse_comments c where c.id = comment_id));
create policy "pulse_comment_reactions_insert"
on public.pulse_comment_reactions for insert to authenticated
with check (
  user_id = (select auth.uid())
  and exists (
    select 1 from public.pulse_comments c
    join public.pulse_entries e on e.id = c.entry_id
    join public.pulse_prompts p on p.id = e.prompt_id
    where c.id = comment_id and p.is_published
      and now() >= p.starts_at and now() < p.ends_at
  )
);
create policy "pulse_comment_reactions_update"
on public.pulse_comment_reactions for update to authenticated
using (user_id = (select auth.uid()))
with check (
  user_id = (select auth.uid())
  and exists (
    select 1 from public.pulse_comments c
    join public.pulse_entries e on e.id = c.entry_id
    join public.pulse_prompts p on p.id = e.prompt_id
    where c.id = comment_id and p.is_published
      and now() >= p.starts_at and now() < p.ends_at
  )
);
create policy "pulse_comment_reactions_delete"
on public.pulse_comment_reactions for delete to authenticated
using (user_id = (select auth.uid()));
revoke all on public.pulse_comment_reactions from public, anon;
grant select, insert, update, delete on public.pulse_comment_reactions to authenticated;

create or replace function public.pulse_comment_reaction_summaries(p_comment_ids uuid[])
returns table(comment_id uuid, reaction_count bigint, my_reaction text)
language sql stable security invoker
set search_path = pg_catalog, public
as $function$
  select r.comment_id, count(*)::bigint,
         max(r.emoji) filter (where r.user_id = (select auth.uid())) as my_reaction
  from public.pulse_comment_reactions r
  where r.comment_id = any(p_comment_ids)
  group by r.comment_id
$function$;
revoke all on function public.pulse_comment_reaction_summaries(uuid[]) from public, anon;
grant execute on function public.pulse_comment_reaction_summaries(uuid[]) to authenticated;
