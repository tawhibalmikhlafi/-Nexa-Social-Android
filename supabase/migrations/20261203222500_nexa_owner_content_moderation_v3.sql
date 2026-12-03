-- Content moderation with bounded server-side search, soft hiding, and owner-only destructive actions.
create schema if not exists nexa_content_guard;
revoke all on schema nexa_content_guard from public;
grant usage on schema nexa_content_guard to anon,authenticated;
create table if not exists nexa_content_guard.holds(kind text not null,content_id uuid not null,actor_id uuid not null,reason text not null,created_at timestamptz not null default now(),primary key(kind,content_id));
alter table nexa_content_guard.holds enable row level security;
revoke all on nexa_content_guard.holds from public,anon,authenticated;
create or replace function nexa_content_guard.visible(p_kind text,p_id uuid) returns boolean language sql stable security definer set search_path='' as $$
 select not exists(select 1 from nexa_content_guard.holds h where h.kind=p_kind and h.content_id=p_id)
$$;
revoke all on function nexa_content_guard.visible(text,uuid) from public;
grant execute on function nexa_content_guard.visible(text,uuid) to anon,authenticated;
drop policy if exists owner_content_visibility on public.posts;
create policy owner_content_visibility on public.posts as restrictive for select to public using(nexa_content_guard.visible('POST',id));
drop policy if exists owner_content_visibility on public.comments;
create policy owner_content_visibility on public.comments as restrictive for select to public using(nexa_content_guard.visible('COMMENT',id));
drop policy if exists owner_content_visibility on public.clips;
create policy owner_content_visibility on public.clips as restrictive for select to public using(nexa_content_guard.visible('CLIP',id));
drop policy if exists owner_content_visibility on public.clip_comments;
create policy owner_content_visibility on public.clip_comments as restrictive for select to public using(nexa_content_guard.visible('CLIP_COMMENT',id));
drop policy if exists owner_content_visibility on public.group_posts;
create policy owner_content_visibility on public.group_posts as restrictive for select to public using(nexa_content_guard.visible('GROUP_POST',id));
drop policy if exists owner_content_visibility on public.group_post_comments;
create policy owner_content_visibility on public.group_post_comments as restrictive for select to public using(nexa_content_guard.visible('GROUP_COMMENT',id));
drop policy if exists owner_content_visibility on public.stories;
create policy owner_content_visibility on public.stories as restrictive for select to public using(nexa_content_guard.visible('STORY',id));
drop policy if exists owner_content_visibility on public.nexa_world_posts;
create policy owner_content_visibility on public.nexa_world_posts as restrictive for select to public using(nexa_content_guard.visible('WORLD_POST',id));
drop policy if exists owner_content_visibility on public.nexa_world_post_comments;
create policy owner_content_visibility on public.nexa_world_post_comments as restrictive for select to public using(nexa_content_guard.visible('WORLD_COMMENT',id));
drop policy if exists owner_content_visibility on public.pulse_entries;
create policy owner_content_visibility on public.pulse_entries as restrictive for select to public using(nexa_content_guard.visible('PULSE_ENTRY',id));
drop policy if exists owner_content_visibility on public.pulse_comments;
create policy owner_content_visibility on public.pulse_comments as restrictive for select to public using(nexa_content_guard.visible('PULSE_COMMENT',id));
-- Children of hidden parents are not independently readable or newly insertable.
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='comments' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.comments'; execute 'create policy owner_parent_visibility on public.comments as restrictive for select to public using(nexa_content_guard.visible(''POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.comments'; execute 'create policy owner_parent_insert on public.comments as restrictive for insert to public with check(nexa_content_guard.visible(''POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='clip_comments' and column_name='clip_id') then execute 'drop policy if exists owner_parent_visibility on public.clip_comments'; execute 'create policy owner_parent_visibility on public.clip_comments as restrictive for select to public using(nexa_content_guard.visible(''CLIP'',clip_id))'; execute 'drop policy if exists owner_parent_insert on public.clip_comments'; execute 'create policy owner_parent_insert on public.clip_comments as restrictive for insert to public with check(nexa_content_guard.visible(''CLIP'',clip_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='group_post_comments' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.group_post_comments'; execute 'create policy owner_parent_visibility on public.group_post_comments as restrictive for select to public using(nexa_content_guard.visible(''GROUP_POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.group_post_comments'; execute 'create policy owner_parent_insert on public.group_post_comments as restrictive for insert to public with check(nexa_content_guard.visible(''GROUP_POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='nexa_world_post_comments' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.nexa_world_post_comments'; execute 'create policy owner_parent_visibility on public.nexa_world_post_comments as restrictive for select to public using(nexa_content_guard.visible(''WORLD_POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.nexa_world_post_comments'; execute 'create policy owner_parent_insert on public.nexa_world_post_comments as restrictive for insert to public with check(nexa_content_guard.visible(''WORLD_POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='pulse_comments' and column_name='entry_id') then execute 'drop policy if exists owner_parent_visibility on public.pulse_comments'; execute 'create policy owner_parent_visibility on public.pulse_comments as restrictive for select to public using(nexa_content_guard.visible(''PULSE_ENTRY'',entry_id))'; execute 'drop policy if exists owner_parent_insert on public.pulse_comments'; execute 'create policy owner_parent_insert on public.pulse_comments as restrictive for insert to public with check(nexa_content_guard.visible(''PULSE_ENTRY'',entry_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='post_likes' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.post_likes'; execute 'create policy owner_parent_visibility on public.post_likes as restrictive for select to public using(nexa_content_guard.visible(''POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.post_likes'; execute 'create policy owner_parent_insert on public.post_likes as restrictive for insert to public with check(nexa_content_guard.visible(''POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='post_saves' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.post_saves'; execute 'create policy owner_parent_visibility on public.post_saves as restrictive for select to public using(nexa_content_guard.visible(''POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.post_saves'; execute 'create policy owner_parent_insert on public.post_saves as restrictive for insert to public with check(nexa_content_guard.visible(''POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='clip_likes' and column_name='clip_id') then execute 'drop policy if exists owner_parent_visibility on public.clip_likes'; execute 'create policy owner_parent_visibility on public.clip_likes as restrictive for select to public using(nexa_content_guard.visible(''CLIP'',clip_id))'; execute 'drop policy if exists owner_parent_insert on public.clip_likes'; execute 'create policy owner_parent_insert on public.clip_likes as restrictive for insert to public with check(nexa_content_guard.visible(''CLIP'',clip_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='clip_saves' and column_name='clip_id') then execute 'drop policy if exists owner_parent_visibility on public.clip_saves'; execute 'create policy owner_parent_visibility on public.clip_saves as restrictive for select to public using(nexa_content_guard.visible(''CLIP'',clip_id))'; execute 'drop policy if exists owner_parent_insert on public.clip_saves'; execute 'create policy owner_parent_insert on public.clip_saves as restrictive for insert to public with check(nexa_content_guard.visible(''CLIP'',clip_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='story_reactions' and column_name='story_id') then execute 'drop policy if exists owner_parent_visibility on public.story_reactions'; execute 'create policy owner_parent_visibility on public.story_reactions as restrictive for select to public using(nexa_content_guard.visible(''STORY'',story_id))'; execute 'drop policy if exists owner_parent_insert on public.story_reactions'; execute 'create policy owner_parent_insert on public.story_reactions as restrictive for insert to public with check(nexa_content_guard.visible(''STORY'',story_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='story_views' and column_name='story_id') then execute 'drop policy if exists owner_parent_visibility on public.story_views'; execute 'create policy owner_parent_visibility on public.story_views as restrictive for select to public using(nexa_content_guard.visible(''STORY'',story_id))'; execute 'drop policy if exists owner_parent_insert on public.story_views'; execute 'create policy owner_parent_insert on public.story_views as restrictive for insert to public with check(nexa_content_guard.visible(''STORY'',story_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='group_post_reactions' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.group_post_reactions'; execute 'create policy owner_parent_visibility on public.group_post_reactions as restrictive for select to public using(nexa_content_guard.visible(''GROUP_POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.group_post_reactions'; execute 'create policy owner_parent_insert on public.group_post_reactions as restrictive for insert to public with check(nexa_content_guard.visible(''GROUP_POST'',post_id))'; end if; end $$;
do $$ begin if exists(select 1 from information_schema.columns where table_schema='public' and table_name='nexa_world_post_reactions' and column_name='post_id') then execute 'drop policy if exists owner_parent_visibility on public.nexa_world_post_reactions'; execute 'create policy owner_parent_visibility on public.nexa_world_post_reactions as restrictive for select to public using(nexa_content_guard.visible(''WORLD_POST'',post_id))'; execute 'drop policy if exists owner_parent_insert on public.nexa_world_post_reactions'; execute 'create policy owner_parent_insert on public.nexa_world_post_reactions as restrictive for insert to public with check(nexa_content_guard.visible(''WORLD_POST'',post_id))'; end if; end $$;
create or replace function nexa_owner_internal.content_page(p_kind text,p_query text,p_offset int) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare result jsonb;
begin
 if not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 if p_kind is null or p_kind not in ('POST','COMMENT','CLIP','CLIP_COMMENT','GROUP_POST','GROUP_COMMENT','STORY','WORLD_POST','WORLD_COMMENT','PULSE_ENTRY','PULSE_COMMENT','ALL') then raise exception 'INVALID_CONTENT_TYPE'; end if;
 with rows as (select p.id,'POST'::text as content_type,p.author_id as author_id,case when (p.audience='PUBLIC_LOCAL' and not coalesce(pr.is_private_account,false)) then left(coalesce(p.text,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.posts p left join public.profiles pr on pr.id=p.author_id 
 union all
 select p.id,'COMMENT'::text as content_type,p.author_id as author_id,case when (exists(select 1 from public.posts a join public.profiles ap on ap.id=a.author_id where a.id=p.post_id and a.audience='PUBLIC_LOCAL' and not ap.is_private_account)) then left(coalesce(p.text,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.comments p left join public.profiles pr on pr.id=p.author_id 
 union all
 select p.id,'CLIP'::text as content_type,p.author_id as author_id,case when (not coalesce(pr.is_private_account,false)) then left(coalesce(p.caption,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.clips p left join public.profiles pr on pr.id=p.author_id 
 union all
 select p.id,'CLIP_COMMENT'::text as content_type,p.author_id as author_id,case when (exists(select 1 from public.clips a join public.profiles ap on ap.id=a.author_id where a.id=p.clip_id and not ap.is_private_account)) then left(coalesce(p.content,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.clip_comments p left join public.profiles pr on pr.id=p.author_id where not p.is_deleted
 union all
 select p.id,'GROUP_POST'::text as content_type,p.author_id as author_id,case when (g.privacy='public') then left(coalesce(p.content,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,g.name as group_name from public.group_posts p left join public.profiles pr on pr.id=p.author_id left join public.groups g on g.id=p.group_id where not p.is_deleted
 union all
 select p.id,'GROUP_COMMENT'::text as content_type,p.author_id as author_id,case when (g.privacy='public') then left(coalesce(p.content,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,g.name as group_name from public.group_post_comments p left join public.profiles pr on pr.id=p.author_id join public.group_posts a on a.id=p.post_id left join public.groups g on g.id=a.group_id where not p.is_deleted
 union all
 select p.id,'STORY'::text as content_type,p.author_id as author_id,case when (false) then left(coalesce(p.text,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.stories p left join public.profiles pr on pr.id=p.author_id 
 union all
 select p.id,'WORLD_POST'::text as content_type,p.author_id as author_id,case when (w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED')) then left(coalesce(p.body,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,w.name as group_name from public.nexa_world_posts p left join public.profiles pr on pr.id=p.author_id left join public.nexa_worlds w on w.id=p.world_id
 union all
 select p.id,'WORLD_COMMENT'::text as content_type,p.author_id as author_id,case when (w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED')) then left(coalesce(p.body,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,w.name as group_name from public.nexa_world_post_comments p left join public.profiles pr on pr.id=p.author_id join public.nexa_world_posts a on a.id=p.post_id left join public.nexa_worlds w on w.id=a.world_id
 union all
 select p.id,'PULSE_ENTRY'::text as content_type,p.user_id as author_id,case when (p.world_id is null and not coalesce(pr.is_private_account,false)) then left(coalesce(p.body,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,p.world_name as group_name from public.pulse_entries p left join public.profiles pr on pr.id=p.user_id 
 union all
 select p.id,'PULSE_COMMENT'::text as content_type,p.user_id as author_id,case when (false) then left(coalesce(p.body,''),500) else 'محتوى غير عام — البيانات التعريفية فقط' end as body,coalesce(nullif(pr.display_name,''),pr.username,'مستخدم') as author_name,p.created_at,null::text as group_name from public.pulse_comments p left join public.profiles pr on pr.id=p.user_id )
 select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.id desc),'[]') into result
 from (select r.*,not nexa_content_guard.visible(r.content_type,r.id) as hidden from rows r
 where (p_kind='ALL' or r.content_type=p_kind) and (coalesce(p_query,'')='' or strpos(lower(r.body||' '||r.author_name||' '||coalesce(r.group_name,'')||' '||r.id::text),lower(p_query))>0)
 order by r.created_at desc,r.id desc limit 50 offset greatest(coalesce(p_offset,0),0)) x;
 return result;
end $$;
revoke all on function nexa_owner_internal.content_page(text,text,int) from public,anon;
grant execute on function nexa_owner_internal.content_page(text,text,int) to authenticated;
create or replace function public.nexa_owner_content_page(p_kind text default 'ALL',p_query text default '',p_offset int default 0) returns jsonb language sql stable security invoker set search_path='' as $$select nexa_owner_internal.content_page(p_kind,p_query,p_offset)$$;
revoke all on function public.nexa_owner_content_page(text,text,int) from public,anon;
grant execute on function public.nexa_owner_content_page(text,text,int) to authenticated;

alter table public.nexa_owner_content_deletion_log drop constraint if exists nexa_owner_content_deletion_log_content_type_check;
alter table public.nexa_owner_content_deletion_log add constraint nexa_owner_content_deletion_log_content_type_check check(content_type in ('POST','COMMENT','CLIP','CLIP_COMMENT','GROUP_POST','GROUP_COMMENT','STORY','WORLD_POST','WORLD_COMMENT','PULSE_ENTRY','PULSE_COMMENT'));
create or replace function public.nexa_owner_delete_content(p_type text,p_content_id uuid,p_reason text default 'حذف إداري من لوحة مالك Nexa') returns jsonb language plpgsql security definer set search_path='' as $$
declare k text:=upper(coalesce(p_type,'')); t text; snap jsonb; clean_reason text:=trim(coalesce(p_reason,''));
begin
 if not nexa_owner_internal.sensitive_access() then raise exception 'OWNER_REQUIRED_OR_MFA' using errcode='42501'; end if;
 if p_content_id is null or length(clean_reason) not between 3 and 1000 then raise exception 'INVALID_DELETE_REQUEST'; end if;
 t:=case k when 'POST' then 'posts' when 'COMMENT' then 'comments' when 'CLIP' then 'clips' when 'CLIP_COMMENT' then 'clip_comments' when 'GROUP_POST' then 'group_posts' when 'GROUP_COMMENT' then 'group_post_comments' when 'STORY' then 'stories' when 'WORLD_POST' then 'nexa_world_posts' when 'WORLD_COMMENT' then 'nexa_world_post_comments' when 'PULSE_ENTRY' then 'pulse_entries' when 'PULSE_COMMENT' then 'pulse_comments' else null end;
 if t is null then raise exception 'INVALID_CONTENT_TYPE'; end if;
 execute format('delete from public.%I where id=$1 returning to_jsonb(%I.*)',t,t) into snap using p_content_id;
 if snap is null then raise exception 'CONTENT_NOT_FOUND'; end if;
 delete from nexa_content_guard.holds where kind=k and content_id=p_content_id;
 insert into public.nexa_owner_content_deletion_log(actor_user_id,content_type,content_id,reason,content_snapshot) values(auth.uid(),k,p_content_id,clean_reason,snap);
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(auth.uid(),'DELETED',k,p_content_id,jsonb_build_object('reason',clean_reason,'media_cleanup','QUEUED_IF_ELIGIBLE'));
 return jsonb_build_object('success',true,'content_type',k,'content_id',p_content_id,'media_paths','[]'::jsonb);
end $$;
revoke all on function public.nexa_owner_delete_content(text,uuid,text) from public,anon;
grant execute on function public.nexa_owner_delete_content(text,uuid,text) to authenticated;
create or replace function public.nexa_owner_delete_content_batch(p_items jsonb,p_reason text default 'حذف جماعي من لوحة مالك Nexa') returns jsonb language plpgsql security definer set search_path='' as $$
declare item jsonb; result jsonb; total int:=0; deleted jsonb:='[]';
begin
 if not nexa_owner_internal.sensitive_access() then raise exception 'OWNER_REQUIRED_OR_MFA' using errcode='42501'; end if;
 if jsonb_typeof(p_items)<>'array' or jsonb_array_length(p_items) not between 1 and 200 then raise exception 'INVALID_BATCH'; end if;
 for item in select value from jsonb_array_elements(p_items) loop
  result:=public.nexa_owner_delete_content(item->>'type',(item->>'id')::uuid,p_reason);
  total:=total+1; deleted:=deleted||jsonb_build_array(jsonb_build_object('type',item->>'type','id',item->>'id'));
 end loop;
 return jsonb_build_object('success',true,'deleted_count',total,'deleted',deleted,'media_paths','[]'::jsonb);
end $$;
revoke all on function public.nexa_owner_delete_content_batch(jsonb,text) from public,anon;
grant execute on function public.nexa_owner_delete_content_batch(jsonb,text) to authenticated;
create or replace function nexa_owner_internal.content_visibility(p_kind text,p_id uuid,p_hidden boolean,p_reason text) returns boolean language plpgsql security definer set search_path='' as $$
declare t text; found_row boolean;
begin
 if not nexa_owner_internal.sensitive_access() then raise exception 'OWNER_REQUIRED_OR_MFA' using errcode='42501'; end if;
 if p_id is null or p_hidden is null or length(trim(coalesce(p_reason,''))) not between 3 and 1000 then raise exception 'INVALID_ACTION'; end if;
 t:=case p_kind when 'POST' then 'posts' when 'COMMENT' then 'comments' when 'CLIP' then 'clips' when 'CLIP_COMMENT' then 'clip_comments' when 'GROUP_POST' then 'group_posts' when 'GROUP_COMMENT' then 'group_post_comments' when 'STORY' then 'stories' when 'WORLD_POST' then 'nexa_world_posts' when 'WORLD_COMMENT' then 'nexa_world_post_comments' when 'PULSE_ENTRY' then 'pulse_entries' when 'PULSE_COMMENT' then 'pulse_comments' else null end;
 if t is null then raise exception 'INVALID_CONTENT_TYPE'; end if;
 execute format('select exists(select 1 from public.%I where id=$1)',t) into found_row using p_id;
 if not found_row then return false; end if;
 if p_hidden then
   insert into nexa_content_guard.holds(kind,content_id,actor_id,reason) values(p_kind,p_id,auth.uid(),trim(p_reason)) on conflict(kind,content_id) do update set reason=excluded.reason,actor_id=excluded.actor_id,created_at=now();
 else delete from nexa_content_guard.holds where kind=p_kind and content_id=p_id; end if;
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(auth.uid(),case when p_hidden then 'HIDDEN' else 'RESTORED' end,p_kind,p_id,jsonb_build_object('reason',trim(p_reason)));
 return true;
end $$;
revoke all on function nexa_owner_internal.content_visibility(text,uuid,boolean,text) from public,anon;
grant execute on function nexa_owner_internal.content_visibility(text,uuid,boolean,text) to authenticated;
create or replace function public.nexa_owner_content_visibility(p_kind text,p_id uuid,p_hidden boolean,p_reason text) returns boolean language sql security invoker set search_path='' as $$select nexa_owner_internal.content_visibility(p_kind,p_id,p_hidden,p_reason)$$;
revoke all on function public.nexa_owner_content_visibility(text,uuid,boolean,text) from public,anon;
grant execute on function public.nexa_owner_content_visibility(text,uuid,boolean,text) to authenticated;

-- World report decisions are separate from reporter-controlled rows.
create table if not exists nexa_owner_internal.world_report_decisions(
 report_id uuid primary key references public.nexa_world_reports(id) on delete cascade, status text not null check(status in ('REVIEWED','RESOLVED','DISMISSED')), note text not null, actor_id uuid not null, reviewed_at timestamptz not null default now());
alter table nexa_owner_internal.world_report_decisions enable row level security;
revoke all on nexa_owner_internal.world_report_decisions from public,anon,authenticated;
create or replace function nexa_owner_internal.world_reports(p_offset int) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare result jsonb;
begin
 if not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.id desc),'[]') into result from (
 select r.id,r.world_id,r.post_id,r.reason,r.created_at,coalesce(w.name,'عالم محذوف') as world_name,coalesce(pr.display_name,pr.username,'مستخدم') as reporter_name,coalesce(p.body,'') as preview,coalesce(d.status,'PENDING') as status,d.note
 from public.nexa_world_reports r left join public.nexa_worlds w on w.id=r.world_id left join public.nexa_world_posts p on p.id=r.post_id left join public.profiles pr on pr.id=r.reporter_id left join nexa_owner_internal.world_report_decisions d on d.report_id=r.id
 order by r.created_at desc,r.id desc limit 50 offset greatest(coalesce(p_offset,0),0)) x;
 return result;
end $$;
revoke all on function nexa_owner_internal.world_reports(int) from public,anon;
grant execute on function nexa_owner_internal.world_reports(int) to authenticated;
create or replace function public.nexa_owner_world_reports(p_offset int default 0) returns jsonb language sql stable security invoker set search_path='' as $$select nexa_owner_internal.world_reports(p_offset)$$;
revoke all on function public.nexa_owner_world_reports(int) from public,anon;
grant execute on function public.nexa_owner_world_reports(int) to authenticated;
create or replace function nexa_owner_internal.world_report_decision(p_id uuid,p_status text,p_note text) returns boolean language plpgsql security definer set search_path='' as $$
begin
 if not nexa_owner_internal.sensitive_access() then raise exception 'OWNER_REQUIRED_OR_MFA' using errcode='42501'; end if;
 if p_status is null or p_status not in ('REVIEWED','RESOLVED','DISMISSED') or length(trim(coalesce(p_note,''))) not between 3 and 1000 then raise exception 'INVALID_DECISION'; end if;
 if not exists(select 1 from public.nexa_world_reports where id=p_id) then return false; end if;
 insert into nexa_owner_internal.world_report_decisions(report_id,status,note,actor_id) values(p_id,p_status,trim(p_note),auth.uid()) on conflict(report_id) do update set status=excluded.status,note=excluded.note,actor_id=excluded.actor_id,reviewed_at=now();
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(auth.uid(),p_status,'WORLD_REPORT',p_id,jsonb_build_object('reason',trim(p_note)));
 return true;
end $$;
revoke all on function nexa_owner_internal.world_report_decision(uuid,text,text) from public,anon;
grant execute on function nexa_owner_internal.world_report_decision(uuid,text,text) to authenticated;
create or replace function public.nexa_owner_world_report_decision(p_id uuid,p_status text,p_note text) returns boolean language sql security invoker set search_path='' as $$select nexa_owner_internal.world_report_decision(p_id,p_status,p_note)$$;
revoke all on function public.nexa_owner_world_report_decision(uuid,text,text) from public,anon;
grant execute on function public.nexa_owner_world_report_decision(uuid,text,text) to authenticated;
-- Correct lower-case status values in the existing dashboard counts.
do $$ declare d text; begin d:=pg_get_functiondef('public.nexa_owner_dashboard_stats()'::regprocedure); d:=replace(d,'status in (''OPEN'',''PENDING'')','lower(status) in (''open'',''pending'')'); execute d; end $$;
