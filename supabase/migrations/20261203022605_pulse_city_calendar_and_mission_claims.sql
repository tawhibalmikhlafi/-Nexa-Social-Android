
create table public.pulse_calendar_saves(event_id uuid references public.pulse_league_events on delete cascade,user_id uuid references auth.users on delete cascade default auth.uid(),created_at timestamptz default now(),primary key(event_id,user_id));
alter table public.pulse_calendar_saves enable row level security;
revoke all on public.pulse_calendar_saves from public,anon,authenticated;
grant select,delete on public.pulse_calendar_saves to authenticated;
grant insert(event_id) on public.pulse_calendar_saves to authenticated;
create policy calendar_save_read on public.pulse_calendar_saves for select to authenticated using(user_id=auth.uid() and pulse_internal.can_read_event(event_id));
create policy calendar_save_write on public.pulse_calendar_saves for insert to authenticated with check(user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and e.ends_at>now()));
create policy calendar_save_remove on public.pulse_calendar_saves for delete to authenticated using(user_id=auth.uid());
create table public.pulse_mission_claims(user_id uuid references auth.users on delete cascade,mission text not null check(mission in ('daily','weekly')),period_start date not null,coins integer not null check(coins in (5,15)),claimed_at timestamptz default now(),primary key(user_id,mission,period_start));
alter table public.pulse_mission_claims enable row level security;
revoke all on public.pulse_mission_claims from public,anon,authenticated;
grant select on public.pulse_mission_claims to authenticated;
create policy mission_claim_read on public.pulse_mission_claims for select to authenticated using(user_id=auth.uid());
create function pulse_internal.claim_mission(p_mission text) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); start_day date; amount integer; completed boolean;
begin
 if me is null then return false;end if;
 if p_mission='daily' then
   start_day:=(now() at time zone 'UTC')::date;amount:=5;
   select exists(select 1 from public.pulse_entries e where e.user_id=me and e.created_at>=start_day::timestamp at time zone 'UTC' and e.created_at<(start_day+1)::timestamp at time zone 'UTC') into completed;
 elsif p_mission='weekly' then
   start_day:=date_trunc('week',now() at time zone 'UTC')::date;amount:=15;
   select count(*)>=3 into completed from public.pulse_league_entries e where e.user_id=me and e.created_at>=start_day::timestamp at time zone 'UTC' and e.created_at<(start_day+7)::timestamp at time zone 'UTC';
 else return false;
 end if;
 if not completed then return false;end if;
 insert into public.pulse_mission_claims(user_id,mission,period_start,coins) values(me,p_mission,start_day,amount) on conflict do nothing;
 return found;
end $$;
revoke all on function pulse_internal.claim_mission(text) from public,anon,authenticated;
grant execute on function pulse_internal.claim_mission(text) to authenticated;
create function public.pulse_claim_mission(p_mission text) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.claim_mission(p_mission)$$;
revoke all on function public.pulse_claim_mission(text) from public,anon,authenticated;
grant execute on function public.pulse_claim_mission(text) to authenticated;
create or replace function pulse_internal.coin_balance(p_user uuid) returns bigint language sql stable security definer set search_path='' as $$
 select greatest(0,coalesce((select sum(case reward when 'xp100' then 100 when 'streak3' then 60 when 'firstwin' then 80 else 0 end) from public.pulse_league_rewards where user_id=p_user),0)+coalesce((select sum(coins) from public.pulse_mission_claims where user_id=p_user),0)-coalesce((select sum(cost) from public.pulse_shop_orders where buyer_id=p_user),0))
$$;
