-- Separate group chats and online-only ephemeral text/polls, without changing the two-party inbox schema.
create table if not exists nexa_chat_private.rooms(id uuid primary key default gen_random_uuid(), title text not null check(length(title) between 1 and 80), owner_id uuid references auth.users(id) on delete set null, created_at timestamptz not null default now());
create table if not exists nexa_chat_private.room_members(room_id uuid references nexa_chat_private.rooms(id) on delete cascade,user_id uuid references auth.users(id) on delete cascade,status text not null check(status in ('INVITED','ACTIVE')),primary key(room_id,user_id));
create table if not exists nexa_chat_private.room_messages(id uuid primary key default gen_random_uuid(),room_id uuid not null references nexa_chat_private.rooms(id) on delete cascade,sender_id uuid references auth.users(id) on delete set null,body text not null check(length(body) between 1 and 8000),created_at timestamptz not null default now());
create index if not exists chat_room_message_recent on nexa_chat_private.room_messages(room_id,created_at desc,id);
create table if not exists nexa_chat_private.extras(id uuid primary key default gen_random_uuid(),conversation_id uuid not null references public.conversations(id) on delete cascade,sender_id uuid not null references auth.users(id) on delete cascade,kind text not null check(kind in ('POLL','TEMP')),body text not null check(length(body) between 1 and 8000),options jsonb,expires_at timestamptz,created_at timestamptz not null default now());
create table if not exists nexa_chat_private.votes(extra_id uuid references nexa_chat_private.extras(id) on delete cascade,user_id uuid references auth.users(id) on delete cascade,choice integer not null check(choice between 0 and 5),primary key(extra_id,user_id));
alter table nexa_chat_private.rooms enable row level security;
alter table nexa_chat_private.room_members enable row level security;
alter table nexa_chat_private.room_messages enable row level security;
alter table nexa_chat_private.extras enable row level security;
alter table nexa_chat_private.votes enable row level security;
revoke all on nexa_chat_private.rooms,nexa_chat_private.room_members,nexa_chat_private.room_messages,nexa_chat_private.extras,nexa_chat_private.votes from public,anon,authenticated;
create or replace function nexa_chat_private.extended(p_op text,p_args jsonb default '{}'::jsonb) returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); rid uuid; cid uuid; eid uuid; peer uuid; target uuid; r jsonb; txt text:=trim(coalesce(p_args->>'body','')); opts jsonb; ix int; ttl int; writable boolean;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501';end if;
 writable:=public.nexa_can_write() and not exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=me and l.feature='MESSAGE' and (l.expires_at is null or l.expires_at>now()));
 if p_op='rooms' then
  return (select coalesce(jsonb_agg(jsonb_build_object('id',g.id,'title',g.title,'status',m.status,'owner',g.owner_id=me) order by g.created_at desc),'[]'::jsonb) from nexa_chat_private.room_members m join nexa_chat_private.rooms g on g.id=m.room_id where m.user_id=me);
 elsif p_op='room_create' then
  if not writable or length(txt) not between 1 and 80 then raise exception 'INVALID_ROOM';end if;
  perform pg_advisory_xact_lock(hashtextextended(me::text,8103));
  if (select count(*) from nexa_chat_private.rooms where owner_id=me)>=30 then raise exception 'ROOM_LIMIT';end if;
  insert into nexa_chat_private.rooms(title,owner_id) values(txt,me) returning id into rid;
  insert into nexa_chat_private.room_members values(rid,me,'ACTIVE');return to_jsonb(rid);
 elsif p_op like 'room_%' then
  rid:=(p_args->>'room')::uuid;
  if p_op='room_accept' then update nexa_chat_private.room_members set status='ACTIVE' where room_id=rid and user_id=me and status='INVITED';return to_jsonb(found);
  elsif p_op='room_leave' then delete from nexa_chat_private.room_members where room_id=rid and user_id=me and not exists(select 1 from nexa_chat_private.rooms where id=rid and owner_id=me);return to_jsonb(found);
  end if;
  if not exists(select 1 from nexa_chat_private.room_members where room_id=rid and user_id=me and status='ACTIVE') then raise exception 'ROOM_UNAVAILABLE' using errcode='42501';end if;
  if p_op='room_invite' then
   target:=(p_args->>'user')::uuid;
   if not writable or not exists(select 1 from nexa_chat_private.rooms where id=rid and owner_id=me) or target=me or not public.nexa_can_message(target) then raise exception 'INVITE_DENIED' using errcode='42501';end if;
   perform 1 from nexa_chat_private.rooms where id=rid for update;
   if (select count(*) from nexa_chat_private.room_members where room_id=rid)>=50 then raise exception 'MEMBER_LIMIT';end if;
   insert into nexa_chat_private.room_members values(rid,target,'INVITED') on conflict do nothing;return 'true'::jsonb;
  elsif p_op='room_members' then
   return (select coalesce(jsonb_agg(jsonb_build_object('id',m.user_id,'name',p.display_name,'status',m.status)),'[]'::jsonb) from nexa_chat_private.room_members m join public.profiles p on p.id=m.user_id where m.room_id=rid);
  elsif p_op='room_send' then
   if not writable or length(txt) not between 1 and 8000 then raise exception 'MESSAGE_DENIED';end if;
   insert into nexa_chat_private.room_messages(room_id,sender_id,body) values(rid,me,txt) returning id into eid;return to_jsonb(eid);
  elsif p_op='room_read' then
   return (select coalesce(jsonb_agg(to_jsonb(q) order by created_at,id),'[]'::jsonb) from (select m.id,m.body,m.created_at,coalesce(p.display_name,'عضو') as name,m.sender_id=me as mine from nexa_chat_private.room_messages m left join public.profiles p on p.id=m.sender_id where m.room_id=rid and not exists(select 1 from public.blocks b where (b.blocker_id=me and b.blocked_id=m.sender_id) or (b.blocked_id=me and b.blocker_id=m.sender_id)) order by m.created_at desc,m.id desc limit 100)q);
  end if;
 else
  cid:=(p_args->>'conversation')::uuid;
  select case when user_a=me then user_b else user_a end into peer from public.conversations where id=cid and me in(user_a,user_b);
  if peer is null or not public.nexa_can_message(peer) then raise exception 'CONVERSATION_UNAVAILABLE' using errcode='42501';end if;
  if p_op='extras' then
   return (select coalesce(jsonb_agg(to_jsonb(q) order by created_at desc),'[]'::jsonb) from (select e.id,e.kind,e.body,e.options,e.expires_at,e.created_at,e.sender_id=me as mine,(select choice from nexa_chat_private.votes where extra_id=e.id and user_id=me) as my_vote,(select coalesce(jsonb_object_agg(v.choice,v.n),'{}'::jsonb) from (select choice,count(*) n from nexa_chat_private.votes where extra_id=e.id group by choice)v) as counts from nexa_chat_private.extras e where e.conversation_id=cid and (e.expires_at is null or e.expires_at>now()) order by e.created_at desc limit 100)q);
  elsif p_op='temp' or p_op='poll' then
   if not writable or length(txt) not between 1 and 8000 then raise exception 'MESSAGE_DENIED';end if;
   if p_op='temp' then
    ttl:=(p_args->>'ttl')::int;if ttl not in (60,3600,86400,604800) or ttl is null then raise exception 'INVALID_TTL';end if;
    insert into nexa_chat_private.extras(conversation_id,sender_id,kind,body,expires_at) values(cid,me,'TEMP',txt,now()+make_interval(secs=>ttl)) returning id into eid;
   else
    opts:=p_args->'options';
    if jsonb_typeof(opts) is distinct from 'array' or jsonb_array_length(opts) not between 2 and 6 or length(txt)>240 or exists(select 1 from jsonb_array_elements(opts) x where jsonb_typeof(x)<>'string' or length(trim(x#>>'{}')) not between 1 and 100) then raise exception 'INVALID_POLL';end if;
    insert into nexa_chat_private.extras(conversation_id,sender_id,kind,body,options) values(cid,me,'POLL',txt,opts) returning id into eid;
   end if;return to_jsonb(eid);
  elsif p_op='vote' then
   eid:=(p_args->>'id')::uuid;ix:=(p_args->>'choice')::int;
   if not writable or not exists(select 1 from nexa_chat_private.extras where id=eid and conversation_id=cid and kind='POLL' and ix>=0 and ix<jsonb_array_length(options)) then raise exception 'INVALID_VOTE';end if;
   insert into nexa_chat_private.votes values(eid,me,ix) on conflict(extra_id,user_id) do update set choice=excluded.choice;return 'true'::jsonb;
  elsif p_op='extra_delete' then delete from nexa_chat_private.extras where id=(p_args->>'id')::uuid and conversation_id=cid and sender_id=me;return to_jsonb(found);
  end if;
 end if;
 raise exception 'INVALID_OPERATION';
end $$;
revoke all on function nexa_chat_private.extended(text,jsonb) from public,anon;
grant execute on function nexa_chat_private.extended(text,jsonb) to authenticated;
create or replace function public.nexa_chat_extended(p_op text,p_args jsonb default '{}'::jsonb) returns jsonb language sql security invoker set search_path='' as $$select nexa_chat_private.extended(p_op,p_args)$$;
revoke all on function public.nexa_chat_extended(text,jsonb) from public,anon;
grant execute on function public.nexa_chat_extended(text,jsonb) to authenticated;
select cron.schedule('nexa-chat-expire-temporary','* * * * *','delete from nexa_chat_private.extras where expires_at<=now()');
