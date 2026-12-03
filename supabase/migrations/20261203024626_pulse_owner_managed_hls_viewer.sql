
-- Viewer endpoint for owner-managed external HLS streams. No publishing credentials stored here.
create table public.pulse_live_streams(event_id uuid primary key references public.pulse_league_events on delete cascade,stream_url text not null check(char_length(stream_url)<=1000 and stream_url ~ '^https://[^[:space:]]+\.m3u8([?][^[:space:]]*)?$'),enabled boolean not null default true,updated_at timestamptz default now());
alter table public.pulse_live_streams enable row level security;
revoke all on public.pulse_live_streams from public,anon,authenticated;
grant select on public.pulse_live_streams to authenticated;
create policy live_stream_read on public.pulse_live_streams for select to authenticated using(public.nexa_is_owner() or (enabled and exists(select 1 from public.pulse_league_events e where e.id=event_id and e.kind='live' and e.starts_at<=now() and e.ends_at>now())));
create function pulse_internal.set_live_stream(p_event uuid,p_url text,p_enabled boolean) returns boolean language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or not public.nexa_is_owner() or not exists(select 1 from public.pulse_league_events e where e.id=p_event and e.kind='live' and e.ends_at>now()) then return false;end if;
 if not p_enabled then
  update public.pulse_live_streams set enabled=false,updated_at=now() where event_id=p_event;
  if not found then return false;end if;
 else
  if p_url is null or p_url !~ '^https://[^/@[:space:]]+(/[^[:space:]]*)?\.m3u8([?][^[:space:]]*)?$' or char_length(p_url)>1000 then return false;end if;
  insert into public.pulse_live_streams(event_id,stream_url,enabled) values(p_event,p_url,true) on conflict(event_id) do update set stream_url=excluded.stream_url,enabled=true,updated_at=now();
 end if;
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(auth.uid(),'live_stream','pulse_live_stream',p_event,jsonb_build_object('enabled',p_enabled));
 return true;
end $$;
revoke all on function pulse_internal.set_live_stream(uuid,text,boolean) from public,anon,authenticated;
grant execute on function pulse_internal.set_live_stream(uuid,text,boolean) to authenticated;
create function public.pulse_set_live_stream(p_event uuid,p_url text default '',p_enabled boolean default true) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.set_live_stream(p_event,p_url,p_enabled)$$;
revoke all on function public.pulse_set_live_stream(uuid,text,boolean) from public,anon,authenticated;
grant execute on function public.pulse_set_live_stream(uuid,text,boolean) to authenticated;
