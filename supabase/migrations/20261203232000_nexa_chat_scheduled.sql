-- Scheduled text only. The worker rechecks the sending account and recipient rules at delivery.
create table if not exists nexa_chat_private.scheduled_messages(
 id uuid primary key default gen_random_uuid(),
 conversation_id uuid not null references public.conversations(id) on delete cascade,
 sender_id uuid not null references auth.users(id) on delete cascade,
 body text not null check(length(body) between 1 and 8000),
 send_at timestamptz not null,
 created_at timestamptz not null default now(),
 status text not null default 'PENDING' check(status in ('PENDING','SENT','CANCELLED','FAILED')),
 attempts integer not null default 0,
 finished_at timestamptz
);
create index if not exists nexa_chat_scheduled_due on nexa_chat_private.scheduled_messages(send_at) where status='PENDING';
alter table nexa_chat_private.scheduled_messages enable row level security;
revoke all on nexa_chat_private.scheduled_messages from public,anon,authenticated;
create or replace function nexa_chat_private.scheduled_op(p_conversation uuid,p_op text,p_text text default null,p_at timestamptz default null,p_id uuid default null) returns jsonb
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();peer uuid;new_id uuid;r jsonb;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501';end if;
 select case when user_a=me then user_b else user_a end into peer from public.conversations where id=p_conversation and me in(user_a,user_b);
 if peer is null then raise exception 'CONVERSATION_UNAVAILABLE' using errcode='42501';end if;
 if p_op='list' then
  select coalesce(jsonb_agg(to_jsonb(q) order by send_at),'[]'::jsonb) into r from
   (select id,body,send_at,status from nexa_chat_private.scheduled_messages where conversation_id=p_conversation and sender_id=me order by send_at desc limit 50)q;
  return r;
 elsif p_op='cancel' then
  update nexa_chat_private.scheduled_messages set status='CANCELLED',finished_at=now(),body='—' where id=p_id and conversation_id=p_conversation and sender_id=me and status='PENDING';
  return to_jsonb(found);
 elsif p_op='create' then
  if not public.nexa_can_message(peer) or not public.nexa_can_write() or exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=me and l.feature='MESSAGE' and (l.expires_at is null or l.expires_at>now())) then raise exception 'MESSAGE_NOT_ALLOWED' using errcode='42501';end if;
  if p_at is null or p_at<now()+interval '1 minute' or p_at>now()+interval '30 days' or coalesce(length(trim(p_text)),0) not between 1 and 8000 then raise exception 'INVALID_SCHEDULE';end if;
  perform pg_advisory_xact_lock(hashtextextended(me::text,8102));
  if (select count(*) from nexa_chat_private.scheduled_messages where sender_id=me and status='PENDING')>=30 then raise exception 'SCHEDULE_LIMIT';end if;
  insert into nexa_chat_private.scheduled_messages(conversation_id,sender_id,body,send_at) values(p_conversation,me,trim(p_text),p_at) returning id into new_id;
  return to_jsonb(new_id);
 else raise exception 'INVALID_OPERATION';end if;
end $$;
revoke all on function nexa_chat_private.scheduled_op(uuid,text,text,timestamptz,uuid) from public,anon;
grant execute on function nexa_chat_private.scheduled_op(uuid,text,text,timestamptz,uuid) to authenticated;
create or replace function public.nexa_chat_schedule(p_conversation uuid,p_op text,p_text text default null,p_at timestamptz default null,p_id uuid default null) returns jsonb language sql security invoker set search_path='' as $$
 select nexa_chat_private.scheduled_op(p_conversation,p_op,p_text,p_at,p_id)
$$;
revoke all on function public.nexa_chat_schedule(uuid,text,text,timestamptz,uuid) from public,anon;
grant execute on function public.nexa_chat_schedule(uuid,text,text,timestamptz,uuid) to authenticated;
create or replace function nexa_chat_private.deliver_scheduled() returns int language plpgsql security invoker set search_path='' as $$
declare q nexa_chat_private.scheduled_messages%rowtype;peer uuid;n int:=0;prev_sub text:=current_setting('request.jwt.claim.sub',true);prev_claims text:=current_setting('request.jwt.claims',true);
begin
 for q in select * from nexa_chat_private.scheduled_messages where status='PENDING' and send_at<=now() order by send_at limit 50 for update skip locked loop
  begin
   perform set_config('request.jwt.claim.sub',q.sender_id::text,true);
   perform set_config('request.jwt.claims',jsonb_build_object('sub',q.sender_id,'role','authenticated','aal','aal1')::text,true);
   select case when user_a=q.sender_id then user_b else user_a end into peer from public.conversations where id=q.conversation_id and q.sender_id in(user_a,user_b);
   if peer is null or not public.nexa_can_message(peer) or not public.nexa_can_write() or exists(select 1 from auth.users u where u.id=q.sender_id and u.banned_until>now()) or exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=q.sender_id and l.feature='MESSAGE' and (l.expires_at is null or l.expires_at>now())) then
     update nexa_chat_private.scheduled_messages set status='FAILED',finished_at=now(),body='—' where id=q.id;
   else
     insert into public.messages(id,conversation_id,sender_id,text) values(q.id,q.conversation_id,q.sender_id,q.body) on conflict(id) do nothing;
     update nexa_chat_private.scheduled_messages set status='SENT',finished_at=now(),body='—' where id=q.id;
     n:=n+1;
   end if;
  exception when others then
   update nexa_chat_private.scheduled_messages set attempts=attempts+1,status=case when attempts>=2 then 'FAILED' else 'PENDING' end,finished_at=case when attempts>=2 then now() else null end,body=case when attempts>=2 then '—' else body end where id=q.id;
  end;
 end loop;
 perform set_config('request.jwt.claim.sub',coalesce(prev_sub,''),true);perform set_config('request.jwt.claims',coalesce(prev_claims,''),true);
 return n;
end $$;
revoke all on function nexa_chat_private.deliver_scheduled() from public,anon,authenticated;
select cron.schedule('nexa-chat-scheduled-delivery','* * * * *','select nexa_chat_private.deliver_scheduled()');
select cron.schedule('nexa-chat-scheduled-retention','12 3 * * *','delete from nexa_chat_private.scheduled_messages where finished_at < now()-interval ''30 days''');
