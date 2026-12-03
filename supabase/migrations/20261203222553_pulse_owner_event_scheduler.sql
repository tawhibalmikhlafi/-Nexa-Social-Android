create or replace function public.pulse_owner_schedule_event(p_kind text,p_title text,p_description text,p_delay_minutes integer,p_duration_minutes integer) returns boolean
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); start_at timestamptz; eventid uuid;
begin
 if me is null or not public.nexa_is_owner() then return false;end if;
 if p_kind not in ('custom','world','team','creative','live','lightning','talent','opinion','country','collab','charity') or length(trim(coalesce(p_title,''))) not between 3 and 100 or length(trim(coalesce(p_description,''))) not between 3 and 500 or coalesce(p_delay_minutes,-1) not between 0 and 129600 or coalesce(p_duration_minutes,0) not between 5 and 43200 then return false;end if;
 if p_kind='lightning' and p_duration_minutes not in(5,15,30) then return false;end if;
 start_at:=now()+make_interval(mins=>p_delay_minutes);
 insert into public.pulse_league_events(kind,title,description,starts_at,ends_at,creator_id) values(p_kind,trim(p_title),trim(p_description),start_at,start_at+make_interval(mins=>p_duration_minutes),me) returning id into eventid;
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(me,'schedule_event','pulse_event',eventid,jsonb_build_object('start',start_at,'duration_minutes',p_duration_minutes));
 return true;
end $$;
revoke all on function public.pulse_owner_schedule_event(text,text,text,integer,integer) from public,anon;
grant execute on function public.pulse_owner_schedule_event(text,text,text,integer,integer) to authenticated;
create or replace function public.pulse_owner_upcoming_events() returns jsonb language sql stable security definer set search_path='' as $$
 select case when auth.uid() is not null and public.nexa_is_owner() then coalesce((select jsonb_agg(to_jsonb(e) order by starts_at) from (select id,kind,title,starts_at,ends_at from public.pulse_league_events where ends_at>now() order by starts_at limit 100)e),'[]'::jsonb) else null end
$$;
revoke all on function public.pulse_owner_upcoming_events() from public,anon;
grant execute on function public.pulse_owner_upcoming_events() to authenticated;
