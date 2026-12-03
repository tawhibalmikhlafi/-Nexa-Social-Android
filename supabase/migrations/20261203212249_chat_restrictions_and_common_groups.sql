create table if not exists nexa_chat_private.restrictions (
 user_id uuid not null references auth.users(id) on delete cascade,
 peer_id uuid not null references auth.users(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(user_id,peer_id),check(user_id<>peer_id)
);
alter table nexa_chat_private.restrictions enable row level security;
revoke all on nexa_chat_private.restrictions from public,anon,authenticated;
create or replace function public.nexa_chat_restricted_ids() returns jsonb
language sql stable security definer set search_path='' as $$
 select coalesce(jsonb_agg(peer_id),'[]'::jsonb) from nexa_chat_private.restrictions where user_id=auth.uid()
$$;
revoke all on function public.nexa_chat_restricted_ids() from public,anon;
grant execute on function public.nexa_chat_restricted_ids() to authenticated;
create or replace function public.nexa_chat_set_restricted(p_peer uuid,p_enabled boolean) returns boolean
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();
begin
 if me is null or p_peer is null or p_peer=me or p_enabled is null then return false; end if;
 if p_enabled then
  if not exists(select 1 from public.conversations where me in(user_a,user_b) and p_peer in(user_a,user_b)) then return false; end if;
  insert into nexa_chat_private.restrictions(user_id,peer_id) values(me,p_peer) on conflict do nothing;
  delete from nexa_chat_private.activity a using public.conversations c where a.conversation_id=c.id and a.user_id=me and me in(c.user_a,c.user_b) and p_peer in(c.user_a,c.user_b);
 else delete from nexa_chat_private.restrictions where user_id=me and peer_id=p_peer;
 end if;
 return true;
end $$;
revoke all on function public.nexa_chat_set_restricted(uuid,boolean) from public,anon;
grant execute on function public.nexa_chat_set_restricted(uuid,boolean) to authenticated;
create or replace function public.nexa_chat_common_groups(p_peer uuid) returns jsonb
language sql stable security definer set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(x) order by x.title),'[]'::jsonb) from (
 select g.id,g.name as title,'GROUP'::text as kind from public.groups g
 join public.group_members a on a.group_id=g.id and a.user_id=auth.uid() and a.status='active'
 join public.group_members b on b.group_id=g.id and b.user_id=p_peer and b.status='active'
 where not coalesce(g.is_archived,false)
 union all
 select g.id,g.title,'ROOM'::text from nexa_chat_private.rooms g
 join nexa_chat_private.room_members a on a.room_id=g.id and a.user_id=auth.uid() and a.status='ACTIVE'
 join nexa_chat_private.room_members b on b.room_id=g.id and b.user_id=p_peer and b.status='ACTIVE'
 ) x where auth.uid() is not null and p_peer<>auth.uid()
 and not exists(select 1 from public.blocks b where (b.blocker_id=auth.uid() and b.blocked_id=p_peer) or (b.blocker_id=p_peer and b.blocked_id=auth.uid()))
$$;
revoke all on function public.nexa_chat_common_groups(uuid) from public,anon;
grant execute on function public.nexa_chat_common_groups(uuid) to authenticated;
create or replace function nexa_chat_private.suppress_restricted_notification() returns trigger
language plpgsql security definer set search_path='' as $$
begin
 if new.type in ('message','story_reply') and exists(select 1 from nexa_chat_private.restrictions where user_id=new.user_id and peer_id=new.actor_id) then return null; end if;
 return new;
end $$;
revoke all on function nexa_chat_private.suppress_restricted_notification() from public,anon,authenticated;
drop trigger if exists nexa_restricted_notification on public.notifications;
create trigger nexa_restricted_notification before insert on public.notifications for each row execute function nexa_chat_private.suppress_restricted_notification();
create or replace function nexa_chat_private.suppress_restricted_receipt() returns trigger
language plpgsql security definer set search_path='' as $$
begin
 if new.read_at is distinct from old.read_at and exists(select 1 from nexa_chat_private.restrictions where user_id=auth.uid() and peer_id=old.sender_id) then new.read_at:=old.read_at; end if;
 return new;
end $$;
revoke all on function nexa_chat_private.suppress_restricted_receipt() from public,anon,authenticated;
drop trigger if exists nexa_restricted_receipt on public.messages;
create trigger nexa_restricted_receipt before update of read_at on public.messages for each row execute function nexa_chat_private.suppress_restricted_receipt();
create or replace function nexa_chat_private.activity_exchange(p_conversation uuid,p_state text default null) returns text
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();peer uuid;answer text;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 select case when user_a=me then user_b else user_a end into peer from public.conversations where id=p_conversation and me in(user_a,user_b);
 if peer is null or not public.nexa_can_message(peer) then raise exception 'CONVERSATION_UNAVAILABLE' using errcode='42501'; end if;
 if exists(select 1 from nexa_chat_private.restrictions where (user_id=me and peer_id=peer) or (user_id=peer and peer_id=me)) then
  delete from nexa_chat_private.activity where conversation_id=p_conversation and user_id=me; return 'idle';
 end if;
 if p_state is not null then
  if p_state='idle' then delete from nexa_chat_private.activity where conversation_id=p_conversation and user_id=me;
  elsif p_state in ('typing','recording') then
   insert into nexa_chat_private.activity(conversation_id,user_id,state,expires_at) values(p_conversation,me,p_state,now()+interval '10 seconds')
   on conflict(conversation_id,user_id) do update set state=excluded.state,expires_at=excluded.expires_at;
  else raise exception 'INVALID_ACTIVITY';end if;
 end if;
 select state into answer from nexa_chat_private.activity where conversation_id=p_conversation and user_id=peer and expires_at>now();
 return coalesce(answer,'idle');
end $$;
