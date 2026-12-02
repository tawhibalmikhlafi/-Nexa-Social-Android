-- Supabase migration 20261202173704: real threaded replies for reels.
alter table public.clip_comments add column if not exists parent_id uuid
    references public.clip_comments(id) on delete set null;
create index if not exists idx_clip_comments_parent
    on public.clip_comments(clip_id, parent_id, created_at, id)
    where is_deleted = false;

create or replace function public.nexa_guard_clip_comment_parent()
returns trigger language plpgsql
set search_path = pg_catalog, public
as $function$
begin
    if tg_op = 'UPDATE' and (
        new.id is distinct from old.id
        or new.clip_id is distinct from old.clip_id
        or new.author_id is distinct from old.author_id
        or new.parent_id is distinct from old.parent_id
    ) then raise exception 'CLIP_COMMENT_RELATION_IMMUTABLE';
    end if;
    if new.parent_id is not null and (
        new.parent_id = new.id
        or not exists (
            select 1 from public.clip_comments parent
            where parent.id = new.parent_id
              and parent.clip_id = new.clip_id
              and parent.is_deleted = false
        )
    ) then raise exception 'CLIP_COMMENT_PARENT_INVALID';
    end if;
    return new;
end;
$function$;
revoke all on function public.nexa_guard_clip_comment_parent()
    from public, anon, authenticated;
drop trigger if exists trg_clip_comment_parent_guard on public.clip_comments;
create trigger trg_clip_comment_parent_guard
before insert or update of id, clip_id, author_id, parent_id
on public.clip_comments for each row
execute function public.nexa_guard_clip_comment_parent();
