create schema if not exists nexa_chat_private;
revoke all on schema nexa_chat_private from public,anon;
grant usage on schema nexa_chat_private to authenticated;
create table if not exists nexa_chat_private.activity(
 conversation_id uuid not null references public.conversations(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 state text not null check(state in ('typing','recording')),
 expires_at timestamptz not null,
 primary key(conversation_id,user_id)
);
alter table nexa_chat_private.activity enable row level security;
revoke all on nexa_chat_private.activity from public,anon,authenticated;
create or replace function nexa_chat_private.activity_exchange(p_conversation uuid,p_state text default null)
returns text language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();peer uuid; answer text;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 select case when user_a=me then user_b else user_a end into peer from public.conversations where id=p_conversation and me in(user_a,user_b);
 if peer is null or not public.nexa_can_message(peer) then raise exception 'CONVERSATION_UNAVAILABLE' using errcode='42501'; end if;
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
revoke all on function nexa_chat_private.activity_exchange(uuid,text) from public,anon;
grant execute on function nexa_chat_private.activity_exchange(uuid,text) to authenticated;
create or replace function public.nexa_chat_activity(p_conversation uuid,p_state text default null)
returns text language sql security invoker set search_path='' as $$select nexa_chat_private.activity_exchange(p_conversation,p_state)$$;
revoke all on function public.nexa_chat_activity(uuid,text) from public,anon;
grant execute on function public.nexa_chat_activity(uuid,text) to authenticated;
select cron.schedule('nexa-chat-expire-activity','*/5 * * * *','delete from nexa_chat_private.activity where expires_at < now()');
