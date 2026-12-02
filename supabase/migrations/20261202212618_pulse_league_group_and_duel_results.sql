
create view public.pulse_league_group_scores with(security_invoker=true) as
select s.event_id,coalesce(s.team,s.world_id::text) group_id,
case when s.team='aurora' then 'أورورا' when s.team='nova' then 'نوفا' else coalesce(w.name,'عالم') end group_name,
sum(s.votes)::bigint votes,count(*) entries
from public.pulse_league_scores s left join public.nexa_worlds w on w.id=s.world_id
where s.team is not null or s.world_id is not null
group by s.event_id,s.team,s.world_id,w.name;
revoke all on public.pulse_league_group_scores from public,anon,authenticated;
grant select on public.pulse_league_group_scores to authenticated;
create function pulse_internal.guard_duel_capacity() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if exists(select 1 from public.pulse_league_events e where e.id=new.event_id and e.kind='duel') then
  perform pg_advisory_xact_lock(hashtextextended(new.event_id::text,0));
  if (select count(*) from public.pulse_league_members where event_id=new.event_id)>=2 then raise exception 'Duel is full'; end if;
 end if;
 return new;
end $$;
create trigger league_duel_capacity before insert on public.pulse_league_members for each row execute function pulse_internal.guard_duel_capacity();
revoke all on function pulse_internal.guard_duel_capacity() from public,anon,authenticated;
create view public.pulse_league_duel_results with(security_invoker=true) as
select c.id,c.status,c.challenger_id,c.challenged_user_id,c.prompt_id,p.title,p.ends_at,
coalesce(a.display_name,a.username,'مشارك') challenger_name,coalesce(b.display_name,b.username,'مشارك') challenged_name,
(select count(*) from public.pulse_reactions r join public.pulse_entries s on s.id=r.entry_id where s.prompt_id=c.prompt_id and s.user_id=c.challenger_id) challenger_votes,
(select count(*) from public.pulse_reactions r join public.pulse_entries s on s.id=r.entry_id where s.prompt_id=c.prompt_id and s.user_id=c.challenged_user_id) challenged_votes
from public.pulse_friend_challenges c join public.pulse_prompts p on p.id=c.prompt_id
left join public.profiles a on a.id=c.challenger_id left join public.profiles b on b.id=c.challenged_user_id
where c.status='accepted';
revoke all on public.pulse_league_duel_results from public,anon,authenticated;
grant select on public.pulse_league_duel_results to authenticated;
