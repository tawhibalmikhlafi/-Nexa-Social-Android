-- Serialize joins to the same gathering, while retaining the existing REST API and RLS policies.
create or replace function public.nexa_check_gathering_rsvp()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
declare
    gathering public.nexa_gatherings%rowtype;
begin
    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexa_gathering_rsvp:' || new.gathering_id::text, 0)
    );

    -- A retried INSERT ... ON CONFLICT DO NOTHING is still a no-op.
    if exists (
        select 1 from public.nexa_gathering_attendees
        where gathering_id = new.gathering_id and user_id = new.user_id
    ) then
        return new;
    end if;

    select * into gathering from public.nexa_gatherings where id = new.gathering_id;

    -- Keep the original foreign-key behavior when the gathering is absent.
    if not found then
        return new;
    end if;

    if gathering.starts_at <= pg_catalog.clock_timestamp() and new.user_id <> gathering.host_id then
        raise exception using errcode = '23514', message = 'nexa_gathering_started';
    end if;

    if gathering.capacity > 0 and (
        select count(*) from public.nexa_gathering_attendees where gathering_id = new.gathering_id
    ) >= gathering.capacity then
        raise exception using errcode = '23514', message = 'nexa_gathering_full';
    end if;

    return new;
end;
$$;

revoke all on function public.nexa_check_gathering_rsvp() from public, anon, authenticated;
drop trigger if exists nexa_check_gathering_rsvp on public.nexa_gathering_attendees;
create trigger nexa_check_gathering_rsvp
before insert on public.nexa_gathering_attendees
for each row execute function public.nexa_check_gathering_rsvp();
