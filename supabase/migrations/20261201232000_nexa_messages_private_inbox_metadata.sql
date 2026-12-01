-- A single RLS-scoped metadata request for inbox previews and unread counts.
-- The legacy conversations.last_message_preview may include a message deleted "for me";
-- never show it directly. Query the last *visible* message under message SELECT RLS.
create or replace function public.nexa_message_inbox_metadata()
returns table (
    conversation_id uuid,
    unread_count bigint,
    last_message_preview text,
    last_message_at timestamptz
)
language sql stable security invoker
set search_path = ''
as $$
    select
        c.id,
        (select count(*)::bigint
         from public.messages m
         where m.conversation_id = c.id
           and m.sender_id <> (select auth.uid())
           and m.read_at is null),
        coalesce(nullif(last_visible.text, ''), last_visible.attachment_name, ''),
        last_visible.created_at
    from public.conversations c
    left join lateral (
        select m.text, m.attachment_name, m.created_at
        from public.messages m
        where m.conversation_id = c.id
        order by m.created_at desc, m.id desc
        limit 1
    ) last_visible on true
    where (select auth.uid()) in (c.user_a, c.user_b)
$$;
revoke all on function public.nexa_message_inbox_metadata() from public, anon;
grant execute on function public.nexa_message_inbox_metadata() to authenticated;
notify pgrst, 'reload schema';
