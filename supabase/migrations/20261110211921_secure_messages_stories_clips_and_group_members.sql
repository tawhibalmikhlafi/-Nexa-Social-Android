
-- 1) Messages: keep conversation membership and immutable ownership/identity fields.
drop policy if exists nexa_messages_update on public.messages;
create policy nexa_messages_update
on public.messages
for update
to authenticated
using (
  exists (
    select 1 from public.conversations c
    where c.id = messages.conversation_id
      and (c.user_a = (select auth.uid()) or c.user_b = (select auth.uid()))
  )
)
with check (
  exists (
    select 1 from public.conversations c
    where c.id = messages.conversation_id
      and (c.user_a = (select auth.uid()) or c.user_b = (select auth.uid()))
  )
);

create or replace function public.nexa_guard_message_update()
returns trigger
language plpgsql
security definer
set search_path = 'public', 'pg_temp'
as $function$
begin
  if new.id is distinct from old.id
     or new.conversation_id is distinct from old.conversation_id
     or new.sender_id is distinct from old.sender_id
     or new.created_at is distinct from old.created_at
     or new.attachment_path is distinct from old.attachment_path
     or new.attachment_mime is distinct from old.attachment_mime
     or new.attachment_name is distinct from old.attachment_name
     or new.reply_to_story_id is distinct from old.reply_to_story_id then
    raise exception 'MESSAGE_IDENTITY_FIELDS_IMMUTABLE' using errcode = '42501';
  end if;

  if new.text is distinct from old.text or new.is_deleted is distinct from old.is_deleted then
    if old.sender_id <> (select auth.uid()) then
      raise exception 'NOT_MESSAGE_OWNER' using errcode = '42501';
    end if;
    if old.is_deleted then
      raise exception 'MESSAGE_ALREADY_DELETED' using errcode = '42501';
    end if;
  end if;

  if new.text is distinct from old.text then
    new.edited_at := now();
  else
    new.edited_at := old.edited_at;
  end if;

  return new;
end;
$function$;

-- 2) Stories: enforce active/private-profile and mutual-block visibility at row level.
drop policy if exists nexa_stories_select on public.stories;
create policy nexa_stories_select
on public.stories
for select
to authenticated
using (
  expires_at > now()
  and (
    author_id = (select auth.uid())
    or public.nexa_can_view_profile(author_id)
  )
);

-- 3) Clips: public reels remain discoverable, but respect profile privacy, account status and blocks.
drop policy if exists nexa_clips_read on public.clips;
create policy nexa_clips_read
on public.clips
for select
to authenticated
using (
  public.nexa_can_view_profile(author_id)
);

-- 4) Group member updates: the actor must still be an admin for the same group.
drop policy if exists members_update_admins on public.group_members;
create policy members_update_admins
on public.group_members
for update
to authenticated
using (
  role <> 'owner'
  and public.nexa_is_group_admin(group_id, (select auth.uid()))
)
with check (
  role in ('admin', 'member')
  and status in ('active', 'pending', 'banned')
  and public.nexa_is_group_admin(group_id, (select auth.uid()))
);

-- 5) Remove unnecessary direct access for unauthenticated clients.
revoke all privileges on table public.messages, public.stories, public.clips, public.group_members from anon;

-- 6) Remove dangerous table-level privileges from API roles.
revoke truncate, references, trigger, maintain
on table public.messages, public.stories, public.clips, public.group_members
from anon, authenticated;

