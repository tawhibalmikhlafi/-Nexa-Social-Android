-- Require stronger authentication for sensitive owner operations once a factor is enrolled.
create or replace function nexa_owner_internal.sensitive_access() returns boolean
language sql stable security definer set search_path='' as $$
 select auth.uid() is not null and public.nexa_is_owner() and
 (not exists(select 1 from auth.mfa_factors f where f.user_id=auth.uid() and f.status='verified') or coalesce(auth.jwt()->>'aal','')='aal2')
$$;
revoke all on function nexa_owner_internal.sensitive_access() from public,anon;
grant execute on function nexa_owner_internal.sensitive_access() to authenticated;
create or replace function public.nexa_owner_sensitive_access() returns boolean language sql stable security invoker set search_path='' as $$select nexa_owner_internal.sensitive_access()$$;
revoke all on function public.nexa_owner_sensitive_access() from public,anon;
grant execute on function public.nexa_owner_sensitive_access() to authenticated;
do $$ declare f record; definition text; updated text;
begin
 for f in select p.oid from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('nexa_owner_delete_content','nexa_owner_delete_content_batch','nexa_owner_moderate_user','nexa_owner_moderate_user_timed','nexa_owner_set_user_verified','nexa_owner_set_setting','nexa_owner_set_ads_settings','nexa_owner_save_ad')
 loop
  definition:=pg_get_functiondef(f.oid);
  updated:=regexp_replace(definition,'not[[:space:]]+public\.nexa_is_owner\(\)','not nexa_owner_internal.sensitive_access()','i');
  if definition=updated then
    -- All targeted current functions must either contain the known guard or delegate to the guarded timed function.
    if definition not ilike '%nexa_owner_moderate_user_timed%' then raise exception 'OWNER_GUARD_NOT_FOUND'; end if;
  else execute updated; end if;
 end loop;
end $$;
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
 if own and op in ('hold','release','limit','unlimit','warn','decide','reply','schedule','cancel','delegate','undelegate') and not nexa_owner_internal.sensitive_access() then raise exception 'MFA_REQUIRED' using errcode='42501'; end if;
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
  update nexa_owner_internal.appeals set status=val,decision=opsvars.reason,resolved_at=now() where id=entity and status='PENDING' returning user_id into target;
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
  select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (select q.id,q.kind,q.title,q.body,q.publish_at,q.status,q.result_id,q.error_code from nexa_owner_internal.publish_queue q order by q.created_at desc limit 200)x;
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

