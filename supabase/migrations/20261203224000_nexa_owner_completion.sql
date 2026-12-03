-- Private, size-limited ticket attachments and consent-based diagnostic summaries.
create table if not exists nexa_owner_internal.support_attachments(
 id uuid primary key default gen_random_uuid(), ticket_id uuid not null references public.nexa_support_tickets(id) on delete cascade,
 sender_id uuid not null references auth.users(id) on delete cascade, filename text not null,
 mime text not null check(mime in ('image/jpeg','image/png','application/pdf')),
 content bytea not null check(octet_length(content) between 1 and 1048576),
 created_at timestamptz not null default now());
create index if not exists owner_support_attachment_ticket on nexa_owner_internal.support_attachments(ticket_id,created_at);
alter table nexa_owner_internal.support_attachments enable row level security;
revoke all on nexa_owner_internal.support_attachments from public,anon,authenticated;
create or replace function nexa_owner_internal.ticket_files(p_op text,p_ticket uuid,p_file uuid default null,p_name text default null,p_mime text default null,p_data text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); ticket_owner uuid; staff boolean; bytes bytea; result jsonb; new_id uuid;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 select user_id into ticket_owner from public.nexa_support_tickets where id=p_ticket for update;
 if not found then raise exception 'TICKET_UNAVAILABLE' using errcode='42501'; end if;
 staff:=coalesce(public.nexa_is_owner(),false) or (coalesce(auth.jwt()->>'aal','')='aal2' and exists(select 1 from nexa_owner_internal.delegates where user_id=me and role='SUPPORT'));
 if me<>ticket_owner and not staff then raise exception 'TICKET_UNAVAILABLE' using errcode='42501'; end if;
 case p_op
 when 'list' then
  select coalesce(jsonb_agg(jsonb_build_object('id',id,'filename',filename,'mime',mime,'size',octet_length(content),'created_at',created_at) order by created_at),'[]'::jsonb) into result from nexa_owner_internal.support_attachments where ticket_id=p_ticket;
 when 'add' then
  if p_mime not in ('image/jpeg','image/png','application/pdf') or p_mime is null or coalesce(length(p_data),0) not between 4 and 1398104 then raise exception 'INVALID_ATTACHMENT'; end if;
  if (select count(*) from nexa_owner_internal.support_attachments where ticket_id=p_ticket)>=10 or (select count(*) from nexa_owner_internal.support_attachments where sender_id=me and created_at>now()-interval '1 day')>=20 then raise exception 'ATTACHMENT_LIMIT'; end if;
  bytes:=decode(p_data,'base64');
  if octet_length(bytes) not between 1 and 1048576 or
   not (case p_mime when 'image/jpeg' then substring(bytes from 1 for 3)=decode('ffd8ff','hex') when 'image/png' then substring(bytes from 1 for 8)=decode('89504e470d0a1a0a','hex') when 'application/pdf' then substring(bytes from 1 for 5)=convert_to('%PDF-','UTF8') else false end)
   then raise exception 'INVALID_ATTACHMENT'; end if;
  insert into nexa_owner_internal.support_attachments(ticket_id,sender_id,filename,mime,content) values(p_ticket,me,left(regexp_replace(coalesce(nullif(trim(p_name),''),'attachment'),'[[:cntrl:]/\\]','_','g'),100),p_mime,bytes) returning id into new_id;
  if me=ticket_owner then update public.nexa_support_tickets set status='OPEN',updated_at=now() where id=p_ticket; end if;
  result:=to_jsonb(new_id);
 when 'get' then
  select jsonb_build_object('filename',filename,'mime',mime,'data',encode(content,'base64')) into result from nexa_owner_internal.support_attachments where id=p_file and ticket_id=p_ticket;
  if not found then raise exception 'FILE_UNAVAILABLE' using errcode='42501'; end if;
 when 'remove' then
  delete from nexa_owner_internal.support_attachments where id=p_file and ticket_id=p_ticket and sender_id=me; result:=to_jsonb(found);
 else raise exception 'INVALID_OPERATION';
 end case;
 return result;
end $$;
revoke all on function nexa_owner_internal.ticket_files(text,uuid,uuid,text,text,text) from public,anon;
grant execute on function nexa_owner_internal.ticket_files(text,uuid,uuid,text,text,text) to authenticated;
create or replace function public.nexa_ticket_files(p_op text,p_ticket uuid,p_file uuid default null,p_name text default null,p_mime text default null,p_data text default null)
returns jsonb language sql security invoker set search_path='' as $$select nexa_owner_internal.ticket_files(p_op,p_ticket,p_file,p_name,p_mime,p_data)$$;
revoke all on function public.nexa_ticket_files(text,uuid,uuid,text,text,text) from public,anon;
grant execute on function public.nexa_ticket_files(text,uuid,uuid,text,text,text) to authenticated;

create table if not exists nexa_owner_internal.device_diagnostics(
 id uuid primary key default gen_random_uuid(), user_id uuid not null references auth.users(id) on delete cascade,
 event_id uuid not null, app_version text not null, sdk integer not null check(sdk between 21 and 100),
 category text not null check(category in ('UNCAUGHT_EXCEPTION','OUT_OF_MEMORY','SECURITY_EXCEPTION','NETWORK_EXCEPTION','OTHER')),
 created_at timestamptz not null default now(), unique(user_id,event_id));
alter table nexa_owner_internal.device_diagnostics enable row level security;
revoke all on nexa_owner_internal.device_diagnostics from public,anon,authenticated;
create or replace function nexa_owner_internal.diagnostics(p_op text,p_event uuid default null,p_version text default null,p_sdk int default null,p_category text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); result jsonb;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 if p_op='submit' then
  if p_event is null or p_version is null or length(p_version) not between 1 and 32 or p_version !~ '^[0-9A-Za-z._-]+$' or p_sdk not between 21 and 100 or p_category not in ('UNCAUGHT_EXCEPTION','OUT_OF_MEMORY','SECURITY_EXCEPTION','NETWORK_EXCEPTION','OTHER') then raise exception 'INVALID_DIAGNOSTIC'; end if;
  if exists(select 1 from nexa_owner_internal.device_diagnostics where user_id=me and event_id=p_event) then return 'true'; end if;
  if (select count(*) from nexa_owner_internal.device_diagnostics where user_id=me and created_at>now()-interval '1 day')>=5 then raise exception 'RATE_LIMIT'; end if;
  insert into nexa_owner_internal.device_diagnostics(user_id,event_id,app_version,sdk,category) values(me,p_event,p_version,p_sdk,p_category) on conflict(user_id,event_id) do nothing;
  return 'true';
 elsif p_op='summary' then
  if not coalesce(public.nexa_is_owner(),false) then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
  select coalesce(jsonb_agg(to_jsonb(x) order by x.events desc),'[]'::jsonb) into result from (select app_version,sdk,category,count(*) as events from nexa_owner_internal.device_diagnostics where created_at>now()-interval '30 days' group by app_version,sdk,category order by count(*) desc limit 50)x;
  return result;
 else raise exception 'INVALID_OPERATION'; end if;
end $$;
revoke all on function nexa_owner_internal.diagnostics(text,uuid,text,int,text) from public,anon;
grant execute on function nexa_owner_internal.diagnostics(text,uuid,text,int,text) to authenticated;
create or replace function public.nexa_device_diagnostics(p_op text,p_event uuid default null,p_version text default null,p_sdk int default null,p_category text default null)
returns jsonb language sql security invoker set search_path='' as $$select nexa_owner_internal.diagnostics(p_op,p_event,p_version,p_sdk,p_category)$$;
revoke all on function public.nexa_device_diagnostics(text,uuid,text,int,text) from public,anon;
grant execute on function public.nexa_device_diagnostics(text,uuid,text,int,text) to authenticated;
select cron.schedule('nexa-owner-diagnostics-retention','15 2 * * *','delete from nexa_owner_internal.device_diagnostics where created_at < now()-interval ''30 days''');

-- Guard edits of actual user content, not internal reaction counters, read receipts, or deletion.
create or replace function nexa_owner_internal.guard_user_edit() returns trigger language plpgsql security definer set search_path='' as $$
declare before_row jsonb:=to_jsonb(old); after_row jsonb:=to_jsonb(new); uid uuid; field text; changed boolean:=false; media_changed boolean:=false; feature text:=TG_ARGV[0];
begin
 uid:=coalesce(after_row->>'author_id',after_row->>'user_id',after_row->>'sender_id')::uuid;
 if uid is null or auth.uid() is null or coalesce(public.nexa_is_owner(),false) then return new; end if;
 -- Permit removing one's own material, not replacing it with new material.
 foreach field in array array['text','body','content','caption','title','tags','audience','comment_permission','image_uri','image_uris','image_url','image_path','media_url','media_urls','video_url','video_path','attachment_path','cover_url','attachment_name','attachment_mime'] loop
  if before_row->field is distinct from after_row->field and coalesce(after_row->field,'null'::jsonb) not in ('null'::jsonb,'""'::jsonb,'[]'::jsonb) then
   changed:=true;
   if field in ('image_uri','image_uris','image_url','image_path','media_url','media_urls','video_url','video_path','attachment_path','cover_url') then media_changed:=true; end if;
  end if;
 end loop;
 if changed and exists(select 1 from nexa_owner_internal.user_limits l where l.user_id=uid and (l.feature=TG_ARGV[0] or (media_changed and l.feature='MEDIA')) and (l.expires_at is null or l.expires_at>now())) then raise exception 'FEATURE_RESTRICTED' using errcode='42501'; end if;
 return new;
end $$;
revoke all on function nexa_owner_internal.guard_user_edit() from public,anon,authenticated;
do $$ declare t text; begin
 foreach t in array array['posts','group_posts','nexa_world_posts','clips','stories','pulse_entries'] loop
  execute format('drop trigger if exists owner_user_edit on public.%I',t);
  execute format('create trigger owner_user_edit before update on public.%I for each row execute function nexa_owner_internal.guard_user_edit(''POST'')',t);
 end loop;
 foreach t in array array['comments','group_post_comments','clip_comments','nexa_world_post_comments','pulse_comments'] loop
  execute format('drop trigger if exists owner_user_edit on public.%I',t);
  execute format('create trigger owner_user_edit before update on public.%I for each row execute function nexa_owner_internal.guard_user_edit(''COMMENT'')',t);
 end loop;
 drop trigger if exists owner_user_edit on public.messages;
 create trigger owner_user_edit before update on public.messages for each row execute function nexa_owner_internal.guard_user_edit('MESSAGE');
end $$;
create or replace function nexa_owner_internal.guard_community_edit() returns trigger language plpgsql security definer set search_path='' as $$
declare k text:=TG_ARGV[0]; b jsonb:=to_jsonb(old); a jsonb:=to_jsonb(new); entity uuid; field text; changed boolean:=false;
begin
 if auth.uid() is null or coalesce(public.nexa_is_owner(),false) then return new; end if;
 foreach field in array array['name','description','rules','category','privacy','avatar_url','cover_url','allow_member_posts','allow_member_invites','require_join_approval','is_archived','owner_id','role','status','content','body','title','media_url','media_urls','image_url','location','starts_at','resources','challenges','reaction','pinned_at'] loop
  if b->field is distinct from a->field then changed:=true; end if;
 end loop;
 if not changed then return new; end if;
 if TG_TABLE_NAME in ('groups','nexa_worlds') then entity:=(b->>'id')::uuid;
 elsif b ? 'group_id' then entity:=(b->>'group_id')::uuid;
 elsif b ? 'world_id' then entity:=(b->>'world_id')::uuid;
 elsif b ? 'post_id' then
  if k='groups' then select group_id into entity from public.group_posts where id=(b->>'post_id')::uuid;
  else select world_id into entity from public.nexa_world_posts where id=(b->>'post_id')::uuid; end if;
 elsif b ? 'event_id' then select world_id into entity from public.nexa_world_events where id=(b->>'event_id')::uuid; end if;
 if exists(select 1 from nexa_owner_internal.community_holds h where h.kind=k and h.entity_id=entity) then raise exception 'COMMUNITY_FROZEN' using errcode='42501'; end if;
 return new;
end $$;
revoke all on function nexa_owner_internal.guard_community_edit() from public,anon,authenticated;
do $$ declare t text; begin
 foreach t in array array['groups','group_posts','group_post_comments','group_members','group_invites','group_join_requests','group_post_reactions'] loop
  execute format('drop trigger if exists owner_community_edit on public.%I',t);
  execute format('create trigger owner_community_edit before update on public.%I for each row execute function nexa_owner_internal.guard_community_edit(''groups'')',t);
 end loop;
 foreach t in array array['nexa_worlds','nexa_world_posts','nexa_world_post_comments','nexa_world_members','nexa_world_invitations','nexa_world_requests','nexa_world_events','nexa_world_spaces','nexa_world_post_reactions','nexa_world_event_rsvps'] loop
  execute format('drop trigger if exists owner_community_edit on public.%I',t);
  execute format('create trigger owner_community_edit before update on public.%I for each row execute function nexa_owner_internal.guard_community_edit(''worlds'')',t);
 end loop;
end $$;
-- Restrictive policy means existing permissive Storage policies cannot bypass a media ban.
create or replace function nexa_owner_internal.media_upload_allowed() returns boolean language sql stable security definer set search_path='' as $$
 select not exists(select 1 from nexa_owner_internal.user_limits where user_id=auth.uid() and feature='MEDIA' and (expires_at is null or expires_at>now()))
$$;
revoke all on function nexa_owner_internal.media_upload_allowed() from public,anon;
grant execute on function nexa_owner_internal.media_upload_allowed() to authenticated;
drop policy if exists nexa_owner_limit_media_insert on storage.objects;
create policy nexa_owner_limit_media_insert on storage.objects as restrictive for insert to authenticated with check (bucket_id not in ('post-media','story-media','profile-media','group-media','message-media','clips-media','clip-covers','world-media','nexa-pulse','nexa-pulse-video','nexa-pulse-audio') or nexa_owner_internal.media_upload_allowed());
drop policy if exists nexa_owner_limit_media_update on storage.objects;
create policy nexa_owner_limit_media_update on storage.objects as restrictive for update to authenticated using (true) with check (bucket_id not in ('post-media','story-media','profile-media','group-media','message-media','clips-media','clip-covers','world-media','nexa-pulse','nexa-pulse-video','nexa-pulse-audio') or nexa_owner_internal.media_upload_allowed());
