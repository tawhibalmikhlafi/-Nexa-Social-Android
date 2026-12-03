create or replace function public.nexa_inbox_rooms() returns jsonb
language sql stable security definer set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(r) order by r.last_at desc,r.id),'[]'::jsonb)
 from (
 select g.id,g.title,m.status,g.owner_id=auth.uid() as owner,
 coalesce(last_msg.body,'') as last_message,
 coalesce(last_msg.created_at,g.created_at) as last_at
 from nexa_chat_private.room_members m join nexa_chat_private.rooms g on g.id=m.room_id
 left join lateral (
 select rm.body,rm.created_at from nexa_chat_private.room_messages rm
 where rm.room_id=g.id and m.status='ACTIVE'
 and not exists(select 1 from public.blocks b where (b.blocker_id=auth.uid() and b.blocked_id=rm.sender_id) or (b.blocked_id=auth.uid() and b.blocker_id=rm.sender_id))
 order by rm.created_at desc,rm.id desc limit 1
 ) last_msg on true
 where m.user_id=auth.uid() and auth.uid() is not null
 ) r
$$;
revoke all on function public.nexa_inbox_rooms() from public,anon;
grant execute on function public.nexa_inbox_rooms() to authenticated;
