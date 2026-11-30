
create or replace function public.users_online(target_uids uuid[])
returns table(user_id uuid, is_online boolean)
language sql
stable
security definer
set search_path = 'public', 'pg_temp'
as $function$
  select
    p.id as user_id,
    coalesce(
      coalesce(s.show_activity_status, true)
      and p.account_status = 'ACTIVE'
      and p.last_seen_at is not null
      and p.last_seen_at > now() - interval '90 seconds'
      and not exists (
        select 1
        from public.blocks b
        where (b.blocker_id = (select auth.uid()) and b.blocked_id = p.id)
           or (b.blocker_id = p.id and b.blocked_id = (select auth.uid()))
      ),
      false
    ) as is_online
  from public.profiles p
  left join public.user_privacy_settings s on s.user_id = p.id
  where (select auth.uid()) is not null
    and target_uids is not null
    and cardinality(target_uids) between 1 and 100
    and p.id = any(target_uids);
$function$;

