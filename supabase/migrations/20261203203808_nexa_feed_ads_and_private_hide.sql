create table if not exists public.nexa_hidden_ads (
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 ad_id uuid not null references public.nexa_owner_ads(id) on delete cascade,
 hidden_at timestamptz not null default now(),
 primary key(user_id,ad_id)
);
alter table public.nexa_hidden_ads enable row level security;
revoke all on public.nexa_hidden_ads from public,anon,authenticated;
create or replace function public.nexa_feed_ads() returns jsonb
language sql stable security definer set search_path='' as $$
 select case when auth.uid() is null then '[]'::jsonb else coalesce((
 select jsonb_agg(to_jsonb(a) order by a.starts_at desc,a.id) from (
 select id,title,body,media_url,media_type,click_url,placement,starts_at,ends_at,
 least(frequency_per_session,coalesce((select (setting_value #>> '{}')::int from public.nexa_app_settings where setting_key='ads_frequency_per_session'),2)) as frequency_per_session
 from public.nexa_owner_ads a where a.is_enabled and a.starts_at<=now() and a.ends_at>now()
 and a.audience='ALL' and a.placement in ('FEED_TOP','FEED_INLINE')
 and a.media_type in ('NONE','IMAGE')
 and coalesce((select setting_value='true'::jsonb from public.nexa_app_settings where setting_key='ads_enabled'),false)
 and not exists(select 1 from public.nexa_hidden_ads h where h.user_id=auth.uid() and h.ad_id=a.id)
 order by starts_at desc,id limit 20
 ) a),'[]'::jsonb) end
$$;
revoke all on function public.nexa_feed_ads() from public,anon;
grant execute on function public.nexa_feed_ads() to authenticated;
create or replace function public.nexa_hide_feed_ad(p_ad_id uuid) returns boolean
language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null then return false; end if;
 if not exists(select 1 from public.nexa_owner_ads where id=p_ad_id and audience='ALL' and placement in ('FEED_TOP','FEED_INLINE') and is_enabled and starts_at<=now() and ends_at>now()) then return false; end if;
 insert into public.nexa_hidden_ads(user_id,ad_id) values(auth.uid(),p_ad_id) on conflict do nothing;
 return true;
end $$;
revoke all on function public.nexa_hide_feed_ad(uuid) from public,anon;
grant execute on function public.nexa_hide_feed_ad(uuid) to authenticated;
