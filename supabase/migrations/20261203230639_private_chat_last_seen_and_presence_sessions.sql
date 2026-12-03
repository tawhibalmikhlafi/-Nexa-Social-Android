create table if not exists private.nexa_presence_sessions(
 user_id uuid not null references public.profiles(id) on delete cascade,
 session_key text not null, last_seen_at timestamptz not null, active_until timestamptz not null,
 primary key(user_id,session_key)
);
alter table private.nexa_presence_sessions enable row level security;
revoke all on private.nexa_presence_sessions from public,anon,authenticated;
insert into private.nexa_presence_sessions(user_id,session_key,last_seen_at,active_until)
select id,'legacy',last_seen_at,last_seen_at+interval '90 seconds' from public.profiles where last_seen_at is not null on conflict do nothing;
update public.profiles set last_seen_at=null where last_seen_at is not null;
create or replace function private.nexa_mask_legacy_presence() returns trigger language plpgsql set search_path='' as $$
begin new.last_seen_at:=null;return new;end $$;
revoke all on function private.nexa_mask_legacy_presence() from public,anon,authenticated;
create trigger nexa_mask_legacy_presence before insert or update of last_seen_at on public.profiles for each row execute function private.nexa_mask_legacy_presence();
create or replace function public.ping_presence() returns void language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();k text:=coalesce(auth.jwt()->>'session_id','legacy');
begin
 if me is null or not exists(select 1 from public.profiles where id=me and account_status='ACTIVE') or not coalesce((select show_activity_status from public.user_privacy_settings where user_id=me),true) then return;end if;
 delete from private.nexa_presence_sessions where user_id=me and session_key<>k and (session_key='legacy' or last_seen_at<now()-interval '90 days');
 insert into private.nexa_presence_sessions values(me,k,now(),now()+interval '75 seconds') on conflict(user_id,session_key) do update set last_seen_at=excluded.last_seen_at,active_until=excluded.active_until;
end $$;
create or replace function public.nexa_presence_leave() returns void language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();k text:=coalesce(auth.jwt()->>'session_id','legacy');
begin
 if me is null then return;end if;
 update private.nexa_presence_sessions set last_seen_at=case when coalesce((select show_activity_status from public.user_privacy_settings where user_id=me),true) then now() else last_seen_at end,active_until=now() where user_id=me and session_key=k and active_until>now();
end $$;
create or replace function private.nexa_presence_allowed(p_peer uuid) returns boolean language sql stable security definer set search_path='' as $$
 select auth.uid() is not null and exists(select 1 from public.profiles where id=p_peer and account_status='ACTIVE') and coalesce((select show_activity_status from public.user_privacy_settings where user_id=p_peer),true) and coalesce((select show_activity_status from public.user_privacy_settings where user_id=auth.uid()),true) and not exists(select 1 from public.blocks b where (b.blocker_id=auth.uid() and b.blocked_id=p_peer) or (b.blocker_id=p_peer and b.blocked_id=auth.uid())) and not exists(select 1 from nexa_chat_private.restrictions r where (r.user_id=auth.uid() and r.peer_id=p_peer) or (r.user_id=p_peer and r.peer_id=auth.uid()))
$$;
revoke all on function private.nexa_presence_allowed(uuid) from public,anon,authenticated;
create or replace function public.users_online(target_uids uuid[]) returns table(user_id uuid,is_online boolean) language sql stable security definer set search_path='' as $$
 select p.id,private.nexa_presence_allowed(p.id) and exists(select 1 from private.nexa_presence_sessions s where s.user_id=p.id and s.active_until>now()) from public.profiles p where auth.uid() is not null and cardinality(target_uids) between 1 and 100 and p.id=any(target_uids)
$$;
create or replace function public.nexa_chat_last_seen(p_peer uuid) returns jsonb language sql stable security definer set search_path='' as $$
 select case when private.nexa_presence_allowed(p_peer) and exists(select 1 from public.conversations c where (c.user_a=auth.uid() and c.user_b=p_peer) or (c.user_b=auth.uid() and c.user_a=p_peer)) then jsonb_build_object('online',coalesce(bool_or(s.active_until>now()),false),'last_seen',max(s.last_seen_at)) else jsonb_build_object('online',false,'last_seen',null) end from private.nexa_presence_sessions s where s.user_id=p_peer
$$;
revoke all on function public.nexa_chat_last_seen(uuid),public.nexa_presence_leave(),public.ping_presence(),public.users_online(uuid[]) from public,anon;
grant execute on function public.nexa_chat_last_seen(uuid),public.nexa_presence_leave(),public.ping_presence(),public.users_online(uuid[]) to authenticated;
CREATE OR REPLACE FUNCTION public.nexa_owner_dashboard_stats()
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
 if auth.uid() is null or not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 return jsonb_build_object(
 'users_total',(select count(*) from auth.users),
 'users_today',(select count(*) from auth.users where created_at >= date_trunc('day',now())),
 'posts_total',(select count(*) from public.posts),
 'reports_open',(select count(*) from public.content_reports where status is null or lower(status) in ('open','pending')),
 'suspended_users',(select count(*) from public.profiles where account_status='SUSPENDED'),
 'banned_users',(select count(*) from public.profiles where account_status='BANNED'),
 'clips_total',(select count(*) from public.clips),
 'stories_total',(select count(*) from public.stories),
 'groups_total',(select count(*) from public.groups),
 'worlds_total',(select count(*) from public.nexa_worlds),
 'pulse_total',(select count(*) from public.pulse_entries),
 'support_total',(select count(*) from public.nexa_support_tickets),
 'world_reports_total',(select count(*) from public.nexa_world_reports),
 'active_7d',(select count(distinct user_id) from private.nexa_presence_sessions where last_seen_at >= now()-interval '7 days'));
end $function$
;

