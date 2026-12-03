-- Durable cleanup for media associated with future owner content deletions only.
create extension if not exists pg_net with schema extensions;
create table if not exists nexa_owner_internal.cleanup_jobs(
 id uuid primary key default gen_random_uuid(), bucket text not null, path text not null,
 object_id uuid not null, object_version text, owner_id uuid not null,
 deletion_id uuid not null, state text not null default 'PENDING' check(state in ('PENDING','RUNNING','DONE','FAILED','SKIPPED')),
 attempts int not null default 0, next_at timestamptz not null default now()+interval '2 minutes',
 lease uuid, lease_until timestamptz, last_error text, created_at timestamptz not null default now(), finished_at timestamptz,
 unique(object_id,deletion_id));
create index if not exists owner_cleanup_due on nexa_owner_internal.cleanup_jobs(next_at) where state in ('PENDING','RUNNING');
create table if not exists nexa_owner_internal.worker_key(id boolean primary key default true check(id), secret text not null);
insert into nexa_owner_internal.worker_key(id,secret) values(true,replace(gen_random_uuid()::text,'-','')||replace(gen_random_uuid()::text,'-','')) on conflict do nothing;
alter table nexa_owner_internal.cleanup_jobs enable row level security;
alter table nexa_owner_internal.worker_key enable row level security;
revoke all on nexa_owner_internal.cleanup_jobs,nexa_owner_internal.worker_key from public,anon,authenticated;
create or replace function nexa_owner_internal.enqueue_deleted_media() returns trigger language plpgsql security definer set search_path='' as $$
declare snap jsonb:=new.content_snapshot; uid uuid; item text; b text; p text; obj record; refs text[]:='{}'; uri_match text[]; 
begin
 uid:=nullif(coalesce(snap->>'author_id',snap->>'user_id'),'')::uuid;
 if uid is null then return new; end if;
 case new.content_type
 when 'POST' then
  refs:=array[snap->>'image_uri']; if jsonb_typeof(snap->'image_uris')='array' then refs:=refs||array(select jsonb_array_elements_text(snap->'image_uris')); end if;
 when 'COMMENT' then refs:=array[snap->>'image_uri'];
 when 'GROUP_POST' then
  refs:=array[snap->>'media_url']; if jsonb_typeof(snap->'media_urls')='array' then refs:=refs||array(select jsonb_array_elements_text(snap->'media_urls')); end if;
 when 'CLIP' then refs:=array[snap->>'cover_url',snap->>'video_url',case when snap->>'video_path' is not null then 'https://mqtggplwghyidmchzovj.supabase.co/storage/v1/object/public/clips-media/'||(snap->>'video_path') else null end];
 when 'STORY' then refs:=array[snap->>'image_uri'];
 when 'WORLD_POST' then refs:=array[snap->>'image_url'];
 else return new;
 end case;
 foreach item in array refs loop
  if item is null then continue; end if;
  uri_match:=regexp_match(item,'^https://mqtggplwghyidmchzovj\.supabase\.co/storage/v1/object/(public|sign)/(post-media|group-media|clips-media|clip-covers|story-media|world-media)/([^?#]+)');
  if uri_match is null then continue; end if;
  b:=uri_match[2]; p:=uri_match[3];
  if split_part(p,'/',1)<>uid::text or p !~ '^[A-Za-z0-9_./-]+$' or p like '%..%' then continue; end if;
  select id,version into obj from storage.objects where bucket_id=b and name=p and (owner_id=uid::text or owner=uid);
  if found then insert into nexa_owner_internal.cleanup_jobs(bucket,path,object_id,object_version,owner_id,deletion_id) values(b,p,obj.id,obj.version,uid,new.id) on conflict do nothing; end if;
 end loop;
 return new;
end $$;
revoke all on function nexa_owner_internal.enqueue_deleted_media() from public,anon,authenticated;
drop trigger if exists owner_cleanup_after_delete on public.nexa_owner_content_deletion_log;
create trigger owner_cleanup_after_delete after insert on public.nexa_owner_content_deletion_log for each row execute function nexa_owner_internal.enqueue_deleted_media();

-- Conservative: skip a candidate if any known live media-bearing row references its path.
create or replace function nexa_owner_internal.media_referenced(p_path text) returns boolean language plpgsql stable security definer set search_path='' as $$
declare t text; hit boolean;
begin
 foreach t in array array['posts','comments','group_posts','group_post_comments','clips','stories','nexa_world_posts','nexa_worlds','nexa_world_post_comments','profiles','groups','messages','pulse_entries','pulse_comments','nexa_owner_ads','nexa_announcements','nexa_world_spaces','nexa_profile_favorites'] loop
  if to_regclass('public.'||t) is not null then
   execute format('select exists(select 1 from public.%I x where strpos(to_jsonb(x)::text,$1)>0)',t) into hit using p_path;
   if hit then return true; end if;
  end if;
 end loop;
 return false;
end $$;
revoke all on function nexa_owner_internal.media_referenced(text) from public,anon,authenticated;
create or replace function public.nexa_cleanup_claim(p_key text) returns jsonb language plpgsql security definer set search_path='' as $$
declare j record; obj record; token uuid; result jsonb:='[]';
begin
 if p_key is null or not exists(select 1 from nexa_owner_internal.worker_key where secret=p_key) then raise exception 'WORKER_REQUIRED' using errcode='42501'; end if;
 for j in select * from nexa_owner_internal.cleanup_jobs where (state='PENDING' and next_at<=now()) or (state='RUNNING' and lease_until<=now()) order by next_at limit 10 for update skip locked loop
  select id,version,updated_at into obj from storage.objects where bucket_id=j.bucket and name=j.path and (owner_id=j.owner_id::text or owner=j.owner_id);
  if not found then
   update nexa_owner_internal.cleanup_jobs set state='DONE',finished_at=now(),last_error=null where id=j.id;
  elsif obj.id<>j.object_id or obj.version is distinct from j.object_version or obj.updated_at>j.created_at or nexa_owner_internal.media_referenced(j.path) then
   update nexa_owner_internal.cleanup_jobs set state='SKIPPED',finished_at=now(),last_error='object_changed_or_referenced' where id=j.id;
  elsif j.attempts>=8 then
   update nexa_owner_internal.cleanup_jobs set state='FAILED',finished_at=now(),last_error='retry_limit' where id=j.id;
  else
   token:=gen_random_uuid();
   update nexa_owner_internal.cleanup_jobs set state='RUNNING',attempts=attempts+1,lease=token,lease_until=now()+interval '5 minutes' where id=j.id;
   result:=result||jsonb_build_array(jsonb_build_object('id',j.id,'bucket',j.bucket,'path',j.path,'lease',token));
  end if;
 end loop;
 return result;
end $$;
revoke all on function public.nexa_cleanup_claim(text) from public,anon,authenticated;
grant execute on function public.nexa_cleanup_claim(text) to service_role;
create or replace function public.nexa_cleanup_finish(p_key text,p_id uuid,p_lease uuid,p_ok boolean) returns boolean language plpgsql security definer set search_path='' as $$
begin
 if p_key is null or not exists(select 1 from nexa_owner_internal.worker_key where secret=p_key) then raise exception 'WORKER_REQUIRED' using errcode='42501'; end if;
 update nexa_owner_internal.cleanup_jobs set state=case when p_ok then 'DONE' when attempts>=8 then 'FAILED' else 'PENDING' end,
 next_at=now()+make_interval(mins=>least(120,power(2,least(attempts,6))::int)),lease=null,lease_until=null,
 last_error=case when p_ok then null else 'storage_api_failed' end,finished_at=case when p_ok or attempts>=8 then now() else null end
 where id=p_id and lease=p_lease and state='RUNNING';
 return found;
end $$;
revoke all on function public.nexa_cleanup_finish(text,uuid,uuid,boolean) from public,anon,authenticated;
grant execute on function public.nexa_cleanup_finish(text,uuid,uuid,boolean) to service_role;
create or replace function nexa_owner_internal.kick_cleanup() returns void language plpgsql security definer set search_path='' as $$
declare key text;
begin
 if not exists(select 1 from nexa_owner_internal.cleanup_jobs where (state='PENDING' and next_at<=now()) or (state='RUNNING' and lease_until<=now())) then return; end if;
 select secret into key from nexa_owner_internal.worker_key where id=true;
 perform net.http_post(url:='https://mqtggplwghyidmchzovj.supabase.co/functions/v1/owner-media-cleanup',headers:=jsonb_build_object('Content-Type','application/json','x-nexa-cleanup-key',key),body:='{}'::jsonb,timeout_milliseconds:=60000);
end $$;
revoke all on function nexa_owner_internal.kick_cleanup() from public,anon,authenticated;
select cron.schedule('nexa-owner-media-cleanup','*/2 * * * *','select nexa_owner_internal.kick_cleanup()');

create or replace function nexa_owner_internal.cleanup_stats() returns jsonb language plpgsql stable security definer set search_path='' as $$
begin
 if auth.uid() is null or not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 return jsonb_build_object('pending',(select count(*) from nexa_owner_internal.cleanup_jobs where state in ('PENDING','RUNNING')),'done',(select count(*) from nexa_owner_internal.cleanup_jobs where state='DONE'),'failed',(select count(*) from nexa_owner_internal.cleanup_jobs where state='FAILED'),'skipped',(select count(*) from nexa_owner_internal.cleanup_jobs where state='SKIPPED'));
end $$;
revoke all on function nexa_owner_internal.cleanup_stats() from public,anon;
grant execute on function nexa_owner_internal.cleanup_stats() to authenticated;
create or replace function public.nexa_owner_cleanup_stats() returns jsonb language sql stable security invoker set search_path='' as $$select nexa_owner_internal.cleanup_stats()$$;
revoke all on function public.nexa_owner_cleanup_stats() from public,anon;
grant execute on function public.nexa_owner_cleanup_stats() to authenticated;
