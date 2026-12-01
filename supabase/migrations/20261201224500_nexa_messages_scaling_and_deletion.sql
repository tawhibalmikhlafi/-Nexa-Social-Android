-- One database query for accurate unread counts, respecting messages RLS.
create index if not exists messages_unread_lookup_idx
    on public.messages (conversation_id, sender_id) where read_at is null and is_deleted = false;

create or replace function public.nexa_message_unread_counts()
returns table(conversation_id uuid, unread_count bigint)
language sql stable security invoker
set search_path = ''
as $$
    select m.conversation_id, count(*)::bigint
    from public.messages as m
    where m.read_at is null
      and m.sender_id <> (select auth.uid())
    group by m.conversation_id
$$;
revoke all on function public.nexa_message_unread_counts() from public, anon;
grant execute on function public.nexa_message_unread_counts() to authenticated;

-- Delete the entire conversation for the calling member, not just the first 1000 messages.
create or replace function public.nexa_delete_conversation_for_me(p_conversation_id uuid)
returns bigint
language plpgsql volatile security invoker
set search_path = ''
as $$
declare
    caller uuid := (select auth.uid());
    affected bigint;
begin
    if caller is null or not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id and caller in (c.user_a, c.user_b)
    ) then
        raise exception 'Not a conversation member' using errcode = '42501';
    end if;
    insert into public.message_deletions (message_id, user_id)
    select m.id, caller
    from public.messages m where m.conversation_id = p_conversation_id
    on conflict do nothing;
    get diagnostics affected = row_count;
    return affected;
end
$$;
revoke all on function public.nexa_delete_conversation_for_me(uuid) from public, anon;
grant execute on function public.nexa_delete_conversation_for_me(uuid) to authenticated;

-- Only remove the caller's own messages from the other participant's view.
create or replace function public.nexa_delete_own_conversation_messages(p_conversation_id uuid)
returns bigint
language plpgsql volatile security invoker
set search_path = ''
as $$
declare
    caller uuid := (select auth.uid());
    affected bigint;
begin
    if caller is null or not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id and caller in (c.user_a, c.user_b)
    ) then
        raise exception 'Not a conversation member' using errcode = '42501';
    end if;
    update public.messages m
       set is_deleted = true
     where m.conversation_id = p_conversation_id and m.sender_id = caller and not m.is_deleted;
    get diagnostics affected = row_count;
    return affected;
end
$$;
revoke all on function public.nexa_delete_own_conversation_messages(uuid) from public, anon;
grant execute on function public.nexa_delete_own_conversation_messages(uuid) to authenticated;

notify pgrst, 'reload schema';
