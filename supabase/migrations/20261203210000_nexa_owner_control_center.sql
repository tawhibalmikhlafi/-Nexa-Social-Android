-- Owner-only additive read APIs, no writes to user data.
create schema if not exists nexa_owner_internal;
revoke all on schema nexa_owner_internal from public, anon;
grant usage on schema nexa_owner_internal to authenticated;
create or replace function public.nexa_owner_dashboard_stats()
returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
 if auth.uid() is null or not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 return jsonb_build_object(
 'users_total',(select count(*) from auth.users),
 'users_today',(select count(*) from auth.users where created_at >= date_trunc('day',now())),
 'posts_total',(select count(*) from public.posts),
 'reports_open',(select count(*) from public.content_reports where status is null or status in ('OPEN','PENDING')),
 'suspended_users',(select count(*) from public.profiles where account_status='SUSPENDED'),
 'banned_users',(select count(*) from public.profiles where account_status='BANNED'),
 'clips_total',(select count(*) from public.clips),
 'stories_total',(select count(*) from public.stories),
 'groups_total',(select count(*) from public.groups),
 'worlds_total',(select count(*) from public.nexa_worlds),
 'pulse_total',(select count(*) from public.pulse_entries),
 'support_total',(select count(*) from public.nexa_support_tickets),
 'world_reports_total',(select count(*) from public.nexa_world_reports),
 'active_7d',(select count(*) from public.profiles where last_seen_at >= now()-interval '7 days'));
end $$;
revoke all on function public.nexa_owner_dashboard_stats() from public,anon;
grant execute on function public.nexa_owner_dashboard_stats() to authenticated;
create or replace function nexa_owner_internal.community_directory(p_kind text,p_search text,p_offset integer)
returns jsonb language plpgsql stable security definer set search_path='' as $$
declare result jsonb;
begin
 if auth.uid() is null or not public.nexa_is_owner() then raise exception 'OWNER_REQUIRED' using errcode='42501'; end if;
 if p_kind='groups' then
  select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.id desc),'[]'::jsonb) into result from (
    select g.id,g.name,g.privacy,g.created_at,g.is_archived as archived,
      (select count(*) from public.group_members m where m.group_id=g.id) as members,
      (select count(*) from public.group_posts p where p.group_id=g.id) as posts,
      (select count(*) from public.content_reports r where r.group_id=g.id) as reports
    from public.groups g where strpos(lower(g.name),lower(coalesce(p_search,'')))>0 or coalesce(p_search,'')=''
    order by g.created_at desc,g.id desc limit 50 offset greatest(coalesce(p_offset,0),0)
  ) x;
 elsif p_kind='worlds' then
  select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.id desc),'[]'::jsonb) into result from (
    select w.id,w.name,w.privacy,w.created_at,
      (select count(*) from public.nexa_world_members m where m.world_id=w.id) as members,
      (select count(*) from public.nexa_world_posts p where p.world_id=w.id) as posts,
      (select count(*) from public.nexa_world_reports r where r.world_id=w.id) as reports
    from public.nexa_worlds w where strpos(lower(w.name),lower(coalesce(p_search,'')))>0 or coalesce(p_search,'')=''
    order by w.created_at desc,w.id desc limit 50 offset greatest(coalesce(p_offset,0),0)
  ) x;
 else raise exception 'INVALID_KIND' using errcode='22023';
 end if;
 return result;
end $$;
revoke all on function nexa_owner_internal.community_directory(text,text,integer) from public,anon;
grant execute on function nexa_owner_internal.community_directory(text,text,integer) to authenticated;
create or replace function public.nexa_owner_community_directory(p_kind text,p_search text default '',p_offset integer default 0)
returns jsonb language sql stable security invoker set search_path='' as $$
 select nexa_owner_internal.community_directory(p_kind,p_search,p_offset)
$$;
revoke all on function public.nexa_owner_community_directory(text,text,integer) from public,anon;
grant execute on function public.nexa_owner_community_directory(text,text,integer) to authenticated;
