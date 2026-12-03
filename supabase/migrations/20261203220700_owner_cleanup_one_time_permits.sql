-- One-time worker permits; no long-lived credential leaves the private schema.
create table if not exists nexa_owner_internal.worker_permits(
 permit_hash bytea primary key, expires_at timestamptz not null, consumed_at timestamptz);
alter table nexa_owner_internal.worker_permits enable row level security;
revoke all on nexa_owner_internal.worker_permits from public,anon,authenticated;
create or replace function public.nexa_cleanup_claim(p_key text) returns jsonb language plpgsql security definer set search_path='' as $$
declare j record; obj record; token uuid; result jsonb:='[]';
begin
 if p_key is null or length(p_key)<>64 then raise exception 'WORKER_REQUIRED' using errcode='42501'; end if;
 update nexa_owner_internal.worker_permits set consumed_at=now() where permit_hash=sha256(convert_to(p_key,'UTF8')) and consumed_at is null and expires_at>now();
 if not found then raise exception 'WORKER_REQUIRED' using errcode='42501'; end if;
 for j in select * from nexa_owner_internal.cleanup_jobs where (state='PENDING' and next_at<=now()) or (state='RUNNING' and lease_until<=now()) order by next_at limit 10 for update skip locked loop
  select id,version,updated_at,owner_id,owner into obj from storage.objects where bucket_id=j.bucket and name=j.path;
  if not found then
   update nexa_owner_internal.cleanup_jobs set state='DONE',finished_at=now(),last_error=null where id=j.id;
  elsif not (coalesce(obj.owner_id=j.owner_id::text,false) or coalesce(obj.owner=j.owner_id,false)) or obj.id<>j.object_id or obj.version is distinct from j.object_version or obj.updated_at>j.created_at or nexa_owner_internal.media_referenced(j.path) then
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
 if p_key is null or not exists(select 1 from nexa_owner_internal.worker_permits where permit_hash=sha256(convert_to(p_key,'UTF8')) and consumed_at is not null and expires_at>now()) then raise exception 'WORKER_REQUIRED' using errcode='42501'; end if;
 update nexa_owner_internal.cleanup_jobs set state=case when p_ok then 'DONE' when attempts>=8 then 'FAILED' else 'PENDING' end,
 next_at=now()+make_interval(mins=>least(120,power(2,least(attempts,6))::int)),lease=null,lease_until=null,
 last_error=case when p_ok then null else 'storage_api_failed' end,finished_at=case when p_ok or attempts>=8 then now() else null end
 where id=p_id and lease=p_lease and state='RUNNING';
 return found;
end $$;
revoke all on function public.nexa_cleanup_finish(text,uuid,uuid,boolean) from public,anon,authenticated;
grant execute on function public.nexa_cleanup_finish(text,uuid,uuid,boolean) to service_role;
create or replace function nexa_owner_internal.kick_cleanup() returns void language plpgsql security definer set search_path='' as $$
declare permit text;
begin
 delete from nexa_owner_internal.worker_permits where expires_at<now();
 if not exists(select 1 from nexa_owner_internal.cleanup_jobs where (state='PENDING' and next_at<=now()) or (state='RUNNING' and lease_until<=now())) then return; end if;
 permit:=replace(gen_random_uuid()::text,'-','')||replace(gen_random_uuid()::text,'-','');
 insert into nexa_owner_internal.worker_permits(permit_hash,expires_at) values(sha256(convert_to(permit,'UTF8')),now()+interval '5 minutes');
 perform net.http_post(url:='https://mqtggplwghyidmchzovj.supabase.co/functions/v1/owner-media-cleanup',headers:=jsonb_build_object('Content-Type','application/json','x-nexa-cleanup-key',permit),body:='{}'::jsonb,timeout_milliseconds:=60000);
end $$;
revoke all on function nexa_owner_internal.kick_cleanup() from public,anon,authenticated;
-- The retired key table is no longer used by any worker operation.
delete from nexa_owner_internal.worker_key;
