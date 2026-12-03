create table if not exists public.pulse_duel_final_results(
 challenge_id uuid primary key references public.pulse_friend_challenges(id) on delete cascade,
 challenger_votes bigint not null, challenged_votes bigint not null,
 outcome text not null check(outcome in ('WIN_A','WIN_B','DRAW','NO_CONTEST','EXPIRED')),
 winner_id uuid references public.profiles(id) on delete set null,
 finalized_at timestamptz not null default now()
);
alter table public.pulse_duel_final_results enable row level security;
revoke all on public.pulse_duel_final_results from public,anon,authenticated;
grant select on public.pulse_duel_final_results to authenticated;
create policy pulse_duel_result_participant on public.pulse_duel_final_results for select to authenticated using(exists(select 1 from public.pulse_friend_challenges c where c.id=challenge_id and auth.uid() in(c.challenger_id,c.challenged_user_id)));
create table if not exists pulse_internal.competition_coin_awards(
 user_id uuid not null references auth.users(id) on delete cascade,
 source_kind text not null,source_id uuid not null,coins bigint not null check(coins>0),created_at timestamptz not null default now(),
 primary key(user_id,source_kind,source_id)
);
alter table pulse_internal.competition_coin_awards enable row level security;
revoke all on pulse_internal.competition_coin_awards from public,anon,authenticated;
create or replace function pulse_internal.coin_balance(p_user uuid) returns bigint language sql stable security definer set search_path='' as $$
select greatest(0,coalesce((select sum(case reward when 'xp100' then 100 when 'streak3' then 60 when 'firstwin' then 80 else 0 end) from public.pulse_league_rewards where user_id=p_user),0)+coalesce((select sum(coins) from public.pulse_mission_claims where user_id=p_user),0)+coalesce((select sum(coins)::bigint from pulse_internal.owner_coin_grants where user_id=p_user),0)+coalesce((select sum(coins)::bigint from pulse_internal.competition_coin_awards where user_id=p_user),0)-coalesce((select sum(cost) from public.pulse_shop_orders where buyer_id=p_user),0)) $$;
create or replace function pulse_internal.settle_duels() returns void language plpgsql security definer set search_path='' as $$
declare c record;a bigint;b bigint;ea boolean;eb boolean;outcome text;winner uuid;inserted uuid;
begin
 perform pg_advisory_xact_lock(944502);
 for c in select f.*,p.ends_at from public.pulse_friend_challenges f join public.pulse_prompts p on p.id=f.prompt_id where p.ends_at<=now() and f.status in ('pending','accepted') and not exists(select 1 from public.pulse_duel_final_results r where r.challenge_id=f.id) order by f.created_at,f.id loop
  a:=0;b:=0;winner:=null;
  if c.status='pending' then outcome:='EXPIRED';
  else
   select exists(select 1 from public.pulse_entries where prompt_id=c.prompt_id and user_id=c.challenger_id),exists(select 1 from public.pulse_entries where prompt_id=c.prompt_id and user_id=c.challenged_user_id) into ea,eb;
   select count(*) filter(where e.user_id=c.challenger_id),count(*) filter(where e.user_id=c.challenged_user_id) into a,b
   from public.pulse_entries e join public.pulse_reactions r on r.entry_id=e.id
   where e.prompt_id=c.prompt_id and e.user_id in(c.challenger_id,c.challenged_user_id) and r.user_id not in(c.challenger_id,c.challenged_user_id) and r.created_at<c.ends_at;
   if not ea or not eb then outcome:='NO_CONTEST';
   elsif a=b then outcome:='DRAW';
   elsif a>b then outcome:='WIN_A';winner:=c.challenger_id;
   else outcome:='WIN_B';winner:=c.challenged_user_id;end if;
  end if;
  inserted:=null;
  insert into public.pulse_duel_final_results(challenge_id,challenger_votes,challenged_votes,outcome,winner_id) values(c.id,a,b,outcome,winner) on conflict do nothing returning challenge_id into inserted;
  if inserted is not null then
   if winner is not null then insert into pulse_internal.competition_coin_awards(user_id,source_kind,source_id,coins) values(winner,'DUEL_DAILY',c.prompt_id,25) on conflict do nothing;end if;
   perform pulse_internal.send_notice(c.challenger_id,'results','نتيجة تحدي الأصدقاء',case outcome when 'EXPIRED' then 'انتهت الدعوة دون قبول' when 'NO_CONTEST' then 'لم يشارك الطرفان' when 'DRAW' then 'تعادل الطرفان' else case when winner=c.challenger_id then 'فزت بالمواجهة' else 'فاز صديقك بالمواجهة' end end,'duel','duel-result:'||c.id);
   perform pulse_internal.send_notice(c.challenged_user_id,'results','نتيجة تحدي الأصدقاء',case outcome when 'EXPIRED' then 'انتهت الدعوة دون قبول' when 'NO_CONTEST' then 'لم يشارك الطرفان' when 'DRAW' then 'تعادل الطرفان' else case when winner=c.challenged_user_id then 'فزت بالمواجهة' else 'فاز صديقك بالمواجهة' end end,'duel','duel-result:'||c.id);
  end if;
 end loop;
end $$;
revoke all on function pulse_internal.settle_duels() from public,anon,authenticated;
create or replace function pulse_internal.guard_daily_vote() returns trigger language plpgsql security definer set search_path='' as $$
declare eid uuid;author uuid;deadline timestamptz;
begin
 perform pg_advisory_xact_lock(944502);
 eid:=case when tg_op='DELETE' then old.entry_id else new.entry_id end;
 select e.user_id,p.ends_at into author,deadline from public.pulse_entries e join public.pulse_prompts p on p.id=e.prompt_id where e.id=eid;
 if tg_op='INSERT' and (new.user_id=author or deadline<=now()) then raise exception 'PULSE_VOTE_CLOSED_OR_SELF' using errcode='42501';end if;
 if tg_op='DELETE' and deadline<=now() then perform pulse_internal.settle_duels();end if;
 if tg_op='DELETE' then return old;else return new;end if;
end $$;
revoke all on function pulse_internal.guard_daily_vote() from public,anon,authenticated;
create trigger pulse_guard_daily_vote before insert or delete on public.pulse_reactions for each row execute function pulse_internal.guard_daily_vote();
create or replace function pulse_internal.guard_daily_entry_delete() returns trigger language plpgsql security definer set search_path='' as $$
begin
 perform pg_advisory_xact_lock(944502);
 if exists(select 1 from public.pulse_prompts where id=old.prompt_id and ends_at<=now()) then perform pulse_internal.settle_duels();end if;
 return old;
end $$;
revoke all on function pulse_internal.guard_daily_entry_delete() from public,anon,authenticated;
create trigger pulse_daily_entry_before_delete before delete on public.pulse_entries for each row execute function pulse_internal.guard_daily_entry_delete();
create or replace function public.guard_pulse_friend_challenge_response() returns trigger language plpgsql set search_path='' as $$
begin
 perform pg_advisory_xact_lock(944502);
 if old.status<>'pending' or old.challenged_user_id is distinct from auth.uid() or new.id<>old.id or new.prompt_id<>old.prompt_id or new.challenger_id<>old.challenger_id or new.challenged_user_id<>old.challenged_user_id or new.message<>old.message or new.created_at<>old.created_at or new.status not in ('accepted','declined') or not exists(select 1 from public.pulse_prompts where id=old.prompt_id and is_published and starts_at<=now() and ends_at>now()) then raise exception 'Invalid or expired Pulse challenge response';end if;
 if new.status='accepted' and (not exists(select 1 from public.pulse_get_mutual_friends() f where f.id=old.challenger_id) or exists(select 1 from public.pulse_friend_challenges c where c.prompt_id=old.prompt_id and c.id<>old.id and c.status='accepted' and (c.challenger_id in(old.challenger_id,old.challenged_user_id) or c.challenged_user_id in(old.challenger_id,old.challenged_user_id)))) then raise exception 'One accepted challenge per prompt';end if;
 new.responded_at:=now();return new;
end $$;
create or replace function public.pulse_send_friend_challenge(p_prompt uuid,p_friend uuid,p_message text) returns text language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();
begin
 if me is null then return 'AUTH_REQUIRED';end if;
 if p_friend is null or p_friend=me or not exists(select 1 from private.pulse_mutual_friends_for_current_user() f where f.id=p_friend) or not public.nexa_can_view_profile(p_friend) then return 'NOT_MUTUAL';end if;
 perform pg_advisory_xact_lock(944502);
 if not exists(select 1 from public.pulse_prompts where id=p_prompt and is_published and starts_at<=now() and ends_at>now()) then return 'PROMPT_CLOSED';end if;
 if exists(select 1 from public.pulse_friend_challenges c where c.prompt_id=p_prompt and c.status='accepted' and (c.challenger_id in(me,p_friend) or c.challenged_user_id in(me,p_friend))) then return 'ALREADY_ACCEPTED';end if;
 if exists(select 1 from public.pulse_friend_challenges c where c.prompt_id=p_prompt and c.status='pending' and ((c.challenger_id=me and c.challenged_user_id=p_friend) or (c.challenger_id=p_friend and c.challenged_user_id=me))) then return 'ALREADY_PENDING';end if;
 if (select count(*) from public.pulse_friend_challenges where challenger_id=me and prompt_id=p_prompt)>=5 then return 'LIMIT';end if;
 insert into public.pulse_friend_challenges(prompt_id,challenger_id,challenged_user_id,message,status) values(p_prompt,me,p_friend,left(trim(coalesce(p_message,'')),240),'pending');return 'SENT';
end $$;
revoke insert on public.pulse_friend_challenges from authenticated,anon;
create or replace view public.pulse_league_duel_results with (security_invoker=true) as
select c.id,c.status,c.challenger_id,c.challenged_user_id,c.prompt_id,p.title,p.ends_at,coalesce(a.display_name,a.username,'مشارك') challenger_name,coalesce(b.display_name,b.username,'مشارك') challenged_name,
coalesce(f.challenger_votes,(select count(*) from public.pulse_reactions r join public.pulse_entries s on s.id=r.entry_id where s.prompt_id=c.prompt_id and s.user_id=c.challenger_id and r.user_id not in(c.challenger_id,c.challenged_user_id) and r.created_at<p.ends_at)) challenger_votes,
coalesce(f.challenged_votes,(select count(*) from public.pulse_reactions r join public.pulse_entries s on s.id=r.entry_id where s.prompt_id=c.prompt_id and s.user_id=c.challenged_user_id and r.user_id not in(c.challenger_id,c.challenged_user_id) and r.created_at<p.ends_at)) challenged_votes,
f.outcome,f.winner_id,f.finalized_at
from public.pulse_friend_challenges c join public.pulse_prompts p on p.id=c.prompt_id left join public.profiles a on a.id=c.challenger_id left join public.profiles b on b.id=c.challenged_user_id left join public.pulse_duel_final_results f on f.challenge_id=c.id where c.status='accepted' or f.outcome='EXPIRED';
select cron.schedule('nexa-pulse-settle-duels','* * * * *','select pulse_internal.settle_duels()');

