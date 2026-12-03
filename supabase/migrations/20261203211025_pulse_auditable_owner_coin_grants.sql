create table if not exists pulse_internal.owner_coin_grants (
 user_id uuid not null references auth.users(id) on delete cascade,
 grant_code text not null,
 coins bigint not null check(coins>0),
 created_at timestamptz not null default now(),
 primary key(user_id,grant_code)
);
alter table pulse_internal.owner_coin_grants enable row level security;
revoke all on pulse_internal.owner_coin_grants from public,anon,authenticated;
create or replace function pulse_internal.coin_balance(p_user uuid)
returns bigint language sql stable security definer set search_path='' as $$
 select greatest(0,
 coalesce((select sum(case reward when 'xp100' then 100 when 'streak3' then 60 when 'firstwin' then 80 else 0 end) from public.pulse_league_rewards where user_id=p_user),0)
 +coalesce((select sum(coins) from public.pulse_mission_claims where user_id=p_user),0)
 +coalesce((select sum(coins)::bigint from pulse_internal.owner_coin_grants where user_id=p_user),0)
 -coalesce((select sum(cost) from public.pulse_shop_orders where buyer_id=p_user),0))
$$;
