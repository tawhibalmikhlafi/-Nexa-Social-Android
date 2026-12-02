-- Keep private and unlisted world identities out of public Pulse league events.
alter policy league_members_join on public.pulse_league_members with check(
 user_id=auth.uid() and exists(select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at
 and ((e.kind='team' and team is not null and world_id is null) or
 (e.kind='world' and team is null and world_id is not null and exists(select 1 from public.nexa_world_members m join public.nexa_worlds w on w.id=m.world_id where m.world_id=pulse_league_members.world_id and m.user_id=auth.uid() and w.privacy='PUBLIC_LISTED')) or
 (e.kind not in ('team','world') and team is null and world_id is null)))
);
create function pulse_internal.guard_league_creation_rate() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if new.creator_id is not null then
  perform pg_advisory_xact_lock(hashtextextended(new.creator_id::text,1));
  if (select count(*) from public.pulse_league_events where creator_id=new.creator_id and starts_at>=now()-interval '24 hours')>=5 then
   raise exception 'Daily challenge creation limit reached';
  end if;
 end if;
 return new;
end $$;
create trigger league_creation_rate before insert on public.pulse_league_events for each row execute function pulse_internal.guard_league_creation_rate();
revoke all on function pulse_internal.guard_league_creation_rate() from public,anon,authenticated;
