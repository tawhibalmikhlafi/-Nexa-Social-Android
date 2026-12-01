-- Reject reply links to a different post, self-parenting, and mutation of
-- immutable comment relationship columns. Invoker privileges preserve RLS.
create or replace function public.nexa_guard_group_comment_parent()
returns trigger
language plpgsql
security invoker
set search_path = pg_catalog, public
as $$
begin
  if tg_op = 'UPDATE' then
    if new.id is distinct from old.id
       or new.post_id is distinct from old.post_id
       or new.author_id is distinct from old.author_id
       or new.parent_id is distinct from old.parent_id then
      raise exception 'COMMENT_RELATION_IMMUTABLE';
    end if;
  end if;
  if new.parent_id is not null then
    if new.parent_id = new.id or not exists (
      select 1 from public.group_post_comments p
      where p.id = new.parent_id
        and p.post_id = new.post_id
        and p.is_deleted = false
    ) then
      raise exception 'COMMENT_PARENT_INVALID';
    end if;
  end if;
  return new;
end;
$$;
drop trigger if exists trg_group_comment_parent_guard on public.group_post_comments;
create trigger trg_group_comment_parent_guard
before insert or update of post_id, parent_id, author_id
on public.group_post_comments
for each row execute function public.nexa_guard_group_comment_parent();
revoke all on function public.nexa_guard_group_comment_parent() from public, anon, authenticated;
