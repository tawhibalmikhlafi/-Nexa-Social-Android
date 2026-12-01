-- Ensure deleting a message for everyone cannot leave its text in the inbox preview.
-- A statement-level trigger avoids recalculating previews once for every row in a bulk deletion.
create or replace function public.nexa_refresh_conversation_preview_after_delete()
returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
    with affected as (
        select distinct n.conversation_id
        from new_rows n join old_rows o on o.id = n.id
        where n.is_deleted and not o.is_deleted
    )
    update public.conversations c
       set last_message_preview = coalesce((
               select m.text from public.messages m
               where m.conversation_id = c.id and not m.is_deleted
               order by m.created_at desc, m.id desc limit 1
           ), ''),
           last_message_at = coalesce((
               select m.created_at from public.messages m
               where m.conversation_id = c.id and not m.is_deleted
               order by m.created_at desc, m.id desc limit 1
           ), c.created_at)
     where c.id in (select conversation_id from affected);
    return null;
end
$$;
revoke all on function public.nexa_refresh_conversation_preview_after_delete() from public, anon, authenticated;
drop trigger if exists nexa_refresh_conversation_preview_after_delete on public.messages;
create trigger nexa_refresh_conversation_preview_after_delete
after update on public.messages
referencing old table as old_rows new table as new_rows
for each statement execute function public.nexa_refresh_conversation_preview_after_delete();
