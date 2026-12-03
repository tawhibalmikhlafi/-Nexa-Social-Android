-- Owner operations v2. Private state is only accessed through checked RPCs.
create table if not exists nexa_owner_internal.community_holds(
 kind text not null check(kind in ('groups','worlds')), entity_id uuid not null,
 reason text not null, actor_id uuid not null, created_at timestamptz not null default now(), primary key(kind,entity_id));
create table if not exists nexa_owner_internal.user_limits(
 user_id uuid not null references auth.users(id) on delete cascade, feature text not null check(feature in ('POST','COMMENT','MESSAGE','MEDIA')),
 reason text not null, expires_at timestamptz, actor_id uuid not null, created_at timestamptz not null default now(), primary key(user_id,feature));
create table if not exists nexa_owner_internal.appeals(
 id uuid primary key default gen_random_uuid(), user_id uuid not null references auth.users(id) on delete cascade,
 reason text not null check(length(reason) between 10 and 2000), status text not null default 'PENDING' check(status in ('PENDING','ACCEPTED','REJECTED')),
 decision text, created_at timestamptz not null default now(), resolved_at timestamptz);
create unique index if not exists owner_appeals_one_pending on nexa_owner_internal.appeals(user_id) where status='PENDING';
create table if not exists nexa_owner_internal.support_messages(
 id uuid primary key default gen_random_uuid(), ticket_id uuid not null references public.nexa_support_tickets(id) on delete cascade,
 sender_id uuid not null, sender_kind text not null check(sender_kind in ('USER','STAFF')),
 body text not null check(length(body) between 1 and 5000), created_at timestamptz not null default now());
create index if not exists owner_support_thread_idx on nexa_owner_internal.support_messages(ticket_id,created_at,id);
create table if not exists nexa_owner_internal.delegates(
 user_id uuid primary key references auth.users(id) on delete cascade, role text not null check(role in ('SUPPORT','REVIEWER')), created_at timestamptz not null default now());
create table if not exists nexa_owner_internal.publish_queue(
 id uuid primary key default gen_random_uuid(), actor_id uuid not null references auth.users(id) on delete cascade,
 kind text not null check(kind in ('ANNOUNCEMENT','POST')), title text not null default '', body text not null check(length(body) between 1 and 5000),
 publish_at timestamptz not null, status text not null default 'PENDING' check(status in ('PENDING','PUBLISHED','FAILED','CANCELLED')),
 result_id uuid, error_code text, created_at timestamptz not null default now(), finished_at timestamptz);
create index if not exists owner_publish_due_idx on nexa_owner_internal.publish_queue(publish_at) where status='PENDING';
create table if not exists nexa_owner_internal.daily_metrics(
 day date primary key, metrics jsonb not null, captured_at timestamptz not null default now());
alter table nexa_owner_internal.community_holds enable row level security;
alter table nexa_owner_internal.user_limits enable row level security;
alter table nexa_owner_internal.appeals enable row level security;
alter table nexa_owner_internal.support_messages enable row level security;
alter table nexa_owner_internal.delegates enable row level security;
alter table nexa_owner_internal.publish_queue enable row level security;
alter table nexa_owner_internal.daily_metrics enable row level security;
revoke all on all tables in schema nexa_owner_internal from public,anon,authenticated;

-- Blocks new writes while retaining the ability to delete one's own data or report abuse.
create or replace function nexa_owner_internal.guard_community_write() returns trigger
language plpgsql security definer set search_path='' as $$
declare k text:=TG_ARGV[0]; entity uuid; old_entity uuid; rec jsonb:=to_jsonb(new);
begin
 if k='groups' and TG_TABLE_NAME='groups' then
   if exists(select 1 from nexa_owner_internal.community_holds h where h.kind=k and h.entity_id=old.id) and not public.nexa_is_owner() then
      raise exception 'COMMUNITY_FROZEN' using errcode='42501';
   end if; return new;
 end if;
 if k='worlds' and TG_TABLE_NAME='nexa_worlds' then
   if exists(select 1 from nexa_owner_internal.community_holds h where h.kind=k and h.entity_id=old.id) and not public.nexa_is_owner() then
      raise exception 'COMMUNITY_FROZEN' using errcode='42501';
   end if; return new;
 end if;
 if rec ? 'group_id' then entity:=(rec->>'group_id')::uuid;
 elsif rec ? 'world_id' then entity:=(rec->>'world_id')::uuid;
 elsif rec ? 'post_id' then
  if k='groups' then select group_id into entity from public.group_posts where id=(rec->>'post_id')::uuid;
  else select world_id into entity from public.nexa_world_posts where id=(rec->>'post_id')::uuid; end if;
 elsif rec ? 'event_id' then select world_id into entity from public.nexa_world_events where id=(rec->>'event_id')::uuid;
 end if;
 if exists(select 1 from nexa_owner_internal.community_holds h where h.kind=k and h.entity_id=entity) and not public.nexa_is_owner() then
   raise exception 'COMMUNITY_FROZEN' using errcode='42501';
 end if;
 return new;
end $$;
revoke all on function nexa_owner_internal.guard_community_write() from public,anon,authenticated;
do $$ declare t text; begin
 foreach t in array array['group_posts','group_post_comments','group_members','group_invites','group_join_requests','group_post_reactions'] loop
  execute format('drop trigger if exists owner_community_hold on public.%I',t);
  execute format('create trigger owner_community_hold before insert on public.%I for each row execute function nexa_owner_internal.guard_community_write(''groups'')',t);
 end loop;
 foreach t in array array['nexa_world_posts','nexa_world_post_comments','nexa_world_members','nexa_world_invitations','nexa_world_requests','nexa_world_events','nexa_world_spaces','nexa_world_post_reactions','nexa_world_event_rsvps'] loop
  execute format('drop trigger if exists owner_community_hold on public.%I',t);
  execute format('create trigger owner_community_hold before insert on public.%I for each row execute function nexa_owner_internal.guard_community_write(''worlds'')',t);
 end loop;
end $$;
-- User-specific limits apply to inserts and are enforced independently of Android.
create or replace function nexa_owner_internal.guard_user_limit() returns trigger
language plpgsql security definer set search_path='' as $$
declare rec jsonb:=to_jsonb(new); uid uuid; feature text:=TG_ARGV[0]; has_media boolean;
begin
 uid:=coalesce(nullif(rec->>'author_id',''),nullif(rec->>'user_id',''),nullif(rec->>'sender_id',''))::uuid;
 if uid is null then return new; end if;
 if exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=uid and l.feature=TG_ARGV[0] and (l.expires_at is null or l.expires_at>now())) then
   raise exception 'FEATURE_RESTRICTED' using errcode='42501';
 end if;
 has_media:=exists(select 1 from jsonb_each(rec) e where e.key in ('image_uri','image_uris','image_url','image_path','media_url','media_urls','video_url','video_path','attachment_path','cover_url') and e.value not in ('null'::jsonb,'""'::jsonb,'[]'::jsonb));
 if has_media and exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=uid and l.feature='MEDIA' and (l.expires_at is null or l.expires_at>now())) then
   raise exception 'MEDIA_RESTRICTED' using errcode='42501';
 end if; return new;
end $$;
revoke all on function nexa_owner_internal.guard_user_limit() from public,anon,authenticated;
do $$ declare t text; begin
 foreach t in array array['posts','group_posts','nexa_world_posts','clips','stories','pulse_entries'] loop
  execute format('drop trigger if exists owner_user_limit on public.%I',t);
  execute format('create trigger owner_user_limit before insert on public.%I for each row execute function nexa_owner_internal.guard_user_limit(''POST'')',t);
 end loop;
 foreach t in array array['comments','group_post_comments','clip_comments','nexa_world_post_comments','pulse_comments'] loop
  execute format('drop trigger if exists owner_user_limit on public.%I',t);
  execute format('create trigger owner_user_limit before insert on public.%I for each row execute function nexa_owner_internal.guard_user_limit(''COMMENT'')',t);
 end loop;
 drop trigger if exists owner_user_limit on public.messages;
 create trigger owner_user_limit before insert on public.messages for each row execute function nexa_owner_internal.guard_user_limit('MESSAGE');
end $$;
-- Owner/staff entry. Delegates only get their explicit task and an AAL2 token.
create or replace function nexa_owner_internal.ops(op text, args jsonb default '{}'::jsonb) returns jsonb
language plpgsql security definer set search_path='' as $$
<<opsvars>>
declare me uuid:=auth.uid(); own boolean:=public.nexa_is_owner(); staff text; entity uuid; kind text; reason text; feature text; val text; result jsonb; new_id uuid; at_time timestamptz; target uuid;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 if not own then
  select role into staff from nexa_owner_internal.delegates where user_id=me;
  if coalesce(auth.jwt()->>'aal','')<>'aal2' or not coalesce(((staff='SUPPORT' and op in ('tickets','thread','reply')) or (staff='REVIEWER' and op in ('appeals','decide'))),false) then
    raise exception 'OWNER_REQUIRED' using errcode='42501';
  end if;
 end if;
 reason:=trim(coalesce(args->>'reason','')); kind:=args->>'kind'; val:=args->>'value';
 if args ? 'id' then entity:=(args->>'id')::uuid; end if;
 case op
 when 'holds' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select * from nexa_owner_internal.community_holds order by created_at desc limit 500)x;
 when 'hold' then
  if kind is null or kind not in ('groups','worlds') or entity is null or length(reason) not between 3 and 1000 then raise exception 'INVALID_HOLD'; end if;
  if not ((kind='groups' and exists(select 1 from public.groups where id=entity)) or (kind='worlds' and exists(select 1 from public.nexa_worlds where id=entity))) then raise exception 'NOT_FOUND'; end if;
  insert into nexa_owner_internal.community_holds(kind,entity_id,reason,actor_id) values(opsvars.kind,entity,reason,me) on conflict on constraint community_holds_pkey do update set reason=excluded.reason,actor_id=excluded.actor_id,created_at=now();
  result:='true';
 when 'release' then
  if kind is null or kind not in ('groups','worlds') or length(reason) not between 3 and 1000 then raise exception 'INVALID_RELEASE'; end if;
  delete from nexa_owner_internal.community_holds where community_holds.kind=opsvars.kind and entity_id=entity;
  result:=to_jsonb(found);
 when 'limits' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select * from nexa_owner_internal.user_limits order by created_at desc limit 200)x;
 when 'limit','unlimit','warn' then
  if entity is null or length(reason) not between 3 and 1000 or not exists(select 1 from public.profiles where id=entity) or exists(select 1 from public.nexa_admin_roles where user_id=entity and role='OWNER') then raise exception 'INVALID_TARGET'; end if;
  feature:=upper(coalesce(args->>'feature',''));
  if op='limit' then
    if feature not in ('POST','COMMENT','MESSAGE','MEDIA') then raise exception 'INVALID_FEATURE'; end if;
    if args ? 'hours' then
      if (args->>'hours')::int not between 1 and 8760 then raise exception 'INVALID_DURATION'; end if;
      at_time:=now()+make_interval(hours=>(args->>'hours')::int);
    end if;
    insert into nexa_owner_internal.user_limits(user_id,feature,reason,expires_at,actor_id) values(entity,opsvars.feature,reason,at_time,me) on conflict on constraint user_limits_pkey do update set reason=excluded.reason,expires_at=excluded.expires_at,actor_id=excluded.actor_id,created_at=now();
  elsif op='unlimit' then
    delete from nexa_owner_internal.user_limits l where l.user_id=entity and l.feature=opsvars.feature;
    if not found then return 'false'; end if;
  end if;
  insert into public.notifications(user_id,actor_id,type,preview) values(entity,me,'system',left(case op when 'warn' then 'تحذير إداري: ' when 'limit' then 'تم تقييد ميزة: ' else 'تم رفع تقييد ميزة: ' end||reason,500));
  result:='true';
 when 'appeals' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select * from nexa_owner_internal.appeals order by created_at desc limit 200)x;
 when 'decide' then
  if val is null or val not in ('ACCEPTED','REJECTED') or length(reason) not between 3 and 1000 then raise exception 'INVALID_DECISION'; end if;
  update nexa_owner_internal.appeals set status=val,decision=reason,resolved_at=now() where id=entity and status='PENDING' returning user_id into target;
  if not found then return 'false'; end if;
  insert into public.notifications(user_id,actor_id,type,preview) values(target,me,'system',left('قرار الاعتراض: '||reason,500));
  result:='true';
 when 'tickets' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select id,user_id,subject,message,status,admin_reply,created_at from public.nexa_support_tickets order by created_at desc limit 200)x;
 when 'thread' then
  select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at,x.id),'[]') into result from (select id,sender_kind,body,created_at from nexa_owner_internal.support_messages where ticket_id=entity order by created_at desc,id desc limit 200)x;
 when 'reply' then
  if length(reason) not between 1 and 5000 or val is null or val not in ('IN_PROGRESS','RESOLVED','CLOSED') then raise exception 'INVALID_REPLY'; end if;
  update public.nexa_support_tickets set status=val,admin_reply=reason,replied_by=me,updated_at=now() where id=entity returning user_id into target;
  if not found then return 'false'; end if;
  insert into nexa_owner_internal.support_messages(ticket_id,sender_id,sender_kind,body) values(entity,me,'STAFF',reason);
  insert into public.notifications(user_id,actor_id,type,preview) values(target,me,'system','وصل رد جديد من دعم Nexa');
  result:='true';
 when 'delegates' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select d.user_id,d.role,p.display_name,p.username,d.created_at from nexa_owner_internal.delegates d left join public.profiles p on p.id=d.user_id order by d.created_at desc limit 200)x;
 when 'delegate','undelegate' then
  if coalesce(auth.jwt()->>'aal','')<>'aal2' then raise exception 'MFA_REQUIRED' using errcode='42501'; end if;
  if entity is null or exists(select 1 from public.nexa_admin_roles where user_id=entity and role='OWNER') then raise exception 'INVALID_TARGET'; end if;
  if op='delegate' then
   if val is null or val not in ('SUPPORT','REVIEWER') then raise exception 'INVALID_ROLE'; end if;
   insert into nexa_owner_internal.delegates(user_id,role) values(entity,val) on conflict(user_id) do update set role=excluded.role;
  else delete from nexa_owner_internal.delegates where user_id=entity; end if;
  result:='true';
 when 'queue' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select id,kind,title,body,publish_at,status,result_id,error_code from nexa_owner_internal.publish_queue order by created_at desc limit 200)x;
 when 'schedule' then
  at_time:=(args->>'at')::timestamptz;
  if kind is null or kind not in ('ANNOUNCEMENT','POST') or at_time is null or at_time<=now() or at_time>now()+interval '1 year' or length(reason) not between 1 and 5000 or (kind='ANNOUNCEMENT' and length(trim(coalesce(args->>'title',''))) not between 1 and 140) then raise exception 'INVALID_SCHEDULE'; end if;
  insert into nexa_owner_internal.publish_queue(actor_id,kind,title,body,publish_at) values(me,opsvars.kind,trim(coalesce(args->>'title','')),reason,at_time) returning id into new_id;
  entity:=new_id; result:=to_jsonb(new_id);
 when 'cancel' then
  update nexa_owner_internal.publish_queue set status='CANCELLED',finished_at=now() where id=entity and status='PENDING'; result:=to_jsonb(found);
 when 'history' then
  select coalesce(jsonb_agg(to_jsonb(x) order by x.day),'[]') into result from (select * from nexa_owner_internal.daily_metrics order by day desc limit 90)x;
 when 'health' then
  result:=jsonb_build_object('database','reachable','server_time',now(),'pending_publications',(select count(*) from nexa_owner_internal.publish_queue where status='PENDING'),'failed_publications',(select count(*) from nexa_owner_internal.publish_queue where status='FAILED'),'pending_appeals',(select count(*) from nexa_owner_internal.appeals where status='PENDING'),'storage_bytes',(select coalesce(sum(case when metadata->>'size' ~ '^[0-9]+$' then (metadata->>'size')::bigint else 0 end),0) from storage.objects),'last_metrics',(select max(captured_at) from nexa_owner_internal.daily_metrics));
 else raise exception 'INVALID_OPERATION';
 end case;
 if op in ('hold','release','limit','unlimit','warn','decide','reply','delegate','undelegate','schedule','cancel') and result is distinct from 'false'::jsonb then
  insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(me,upper(op),'OWNER_V2',entity,jsonb_build_object('kind',kind,'feature',feature,'value',val,'reason',case when op='reply' then null else left(reason,1000) end));
 end if;
 return result;
end $$;
revoke all on function nexa_owner_internal.ops(text,jsonb) from public,anon;
grant execute on function nexa_owner_internal.ops(text,jsonb) to authenticated;
create or replace function public.nexa_owner_ops(op text,args jsonb default '{}'::jsonb) returns jsonb language sql security invoker set search_path='' as $$select nexa_owner_internal.ops(op,args)$$;
revoke all on function public.nexa_owner_ops(text,jsonb) from public,anon;
grant execute on function public.nexa_owner_ops(text,jsonb) to authenticated;

-- Ordinary users can access only their own tickets and appeals, not the owner RPC.
create or replace function nexa_owner_internal.helpdesk(op text,args jsonb default '{}'::jsonb) returns jsonb
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); target uuid; content text:=trim(coalesce(args->>'body','')); heading text:=trim(coalesce(args->>'title','')); result jsonb; ticket_status text;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 if args ? 'id' then target:=(args->>'id')::uuid; end if;
 case op
 when 'tickets' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select id,subject,message,status,admin_reply,created_at from public.nexa_support_tickets where user_id=me order by created_at desc limit 100)x;
 when 'create' then
  if length(heading) not between 1 and 160 or length(content) not between 1 and 5000 then raise exception 'INVALID_TICKET'; end if;
  if (select count(*) from public.nexa_support_tickets where user_id=me and created_at>now()-interval '1 hour')>=5 then raise exception 'RATE_LIMIT'; end if;
  insert into public.nexa_support_tickets(user_id,subject,message) values(me,heading,content) returning id into target; result:=to_jsonb(target);
 when 'thread','reply' then
  select status into ticket_status from public.nexa_support_tickets where id=target and user_id=me for update;
  if not found then raise exception 'TICKET_NOT_FOUND' using errcode='42501'; end if;
  if op='thread' then
   select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at,x.id),'[]') into result from (select id,sender_kind,body,created_at from nexa_owner_internal.support_messages where ticket_id=target order by created_at desc,id desc limit 200)x;
  else
   if length(content) not between 1 and 5000 then raise exception 'INVALID_REPLY'; end if;
   if (select count(*) from nexa_owner_internal.support_messages where sender_id=me and created_at>now()-interval '1 minute')>=5 then raise exception 'RATE_LIMIT'; end if;
   insert into nexa_owner_internal.support_messages(ticket_id,sender_id,sender_kind,body) values(target,me,'USER',content);
   update public.nexa_support_tickets set status='OPEN',updated_at=now() where id=target;
   result:='true';
  end if;
 when 'appeals' then
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select id,reason,status,decision,created_at from nexa_owner_internal.appeals where user_id=me order by created_at desc limit 100)x;
 when 'appeal' then
  if length(content) not between 10 and 2000 then raise exception 'INVALID_APPEAL'; end if;
  if (select count(*) from nexa_owner_internal.appeals where user_id=me and created_at>now()-interval '1 day')>=3 then raise exception 'RATE_LIMIT'; end if;
  insert into nexa_owner_internal.appeals(user_id,reason) values(me,content) returning id into target; result:=to_jsonb(target);
 when 'staff_role' then
  select to_jsonb(role) into result from nexa_owner_internal.delegates where user_id=me;
  if coalesce(auth.jwt()->>'aal','')<>'aal2' then result:=null; end if;
 else raise exception 'INVALID_OPERATION';
 end case;
 return result;
end $$;
revoke all on function nexa_owner_internal.helpdesk(text,jsonb) from public,anon;
grant execute on function nexa_owner_internal.helpdesk(text,jsonb) to authenticated;
create or replace function public.nexa_helpdesk(op text,args jsonb default '{}'::jsonb) returns jsonb language sql security invoker set search_path='' as $$select nexa_owner_internal.helpdesk(op,args)$$;
revoke all on function public.nexa_helpdesk(text,jsonb) from public,anon;
grant execute on function public.nexa_helpdesk(text,jsonb) to authenticated;

-- Scheduler is callable only by the database job, not app roles. Publication and queue update are atomic.
create or replace function nexa_owner_internal.run_publish_queue() returns void language plpgsql security definer set search_path='' as $$
declare job record; published uuid; previous_sub text:=current_setting('request.jwt.claim.sub',true); previous_claims text:=current_setting('request.jwt.claims',true);
begin
 for job in select * from nexa_owner_internal.publish_queue where status='PENDING' and publish_at<=now() order by publish_at limit 20 for update skip locked loop
  begin
   if not exists(select 1 from public.nexa_admin_roles where user_id=job.actor_id and role='OWNER') then raise exception 'OWNER_REQUIRED'; end if;
   perform set_config('request.jwt.claim.sub',job.actor_id::text,true);
   perform set_config('request.jwt.claims',jsonb_build_object('sub',job.actor_id,'role','authenticated')::text,true);
   if job.kind='POST' then published:=public.nexa_owner_create_official_post(job.body); else published:=public.nexa_owner_create_announcement(job.title,job.body); end if;
   update nexa_owner_internal.publish_queue set status='PUBLISHED',result_id=published,finished_at=now() where id=job.id;
  exception when others then
   update nexa_owner_internal.publish_queue set status='FAILED',error_code=sqlstate,finished_at=now() where id=job.id;
  end;
  perform set_config('request.jwt.claim.sub',coalesce(previous_sub,''),true);
  perform set_config('request.jwt.claims',coalesce(previous_claims,''),true);
 end loop;
end $$;
revoke all on function nexa_owner_internal.run_publish_queue() from public,anon,authenticated;
create or replace function nexa_owner_internal.capture_metrics() returns void language sql security definer set search_path='' as $$
 insert into nexa_owner_internal.daily_metrics(day,metrics) values((now() at time zone 'UTC')::date,jsonb_build_object('users',(select count(*) from auth.users),'posts',(select count(*) from public.posts),'clips',(select count(*) from public.clips),'stories',(select count(*) from public.stories),'worlds',(select count(*) from public.nexa_worlds),'groups',(select count(*) from public.groups))) on conflict(day) do update set metrics=excluded.metrics,captured_at=now()
$$;
revoke all on function nexa_owner_internal.capture_metrics() from public,anon,authenticated;
select nexa_owner_internal.capture_metrics();
select cron.schedule('nexa-owner-publish-v2','* * * * *','select nexa_owner_internal.run_publish_queue()');
select cron.schedule('nexa-owner-metrics-v2','5 0 * * *','select nexa_owner_internal.capture_metrics()');
