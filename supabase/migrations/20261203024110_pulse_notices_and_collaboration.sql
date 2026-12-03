
-- In-app notifications with deduplication and per-category preferences.
create table public.pulse_notice_preferences(user_id uuid primary key references auth.users on delete cascade default auth.uid(),reminders boolean not null default true,invites boolean not null default true,gifts boolean not null default true,results boolean not null default true);
create table public.pulse_notices(id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users on delete cascade,kind text not null check(kind in ('reminders','invites','gifts','results')),title text not null,body text not null,route text not null,unique_key text not null,created_at timestamptz not null default now(),read_at timestamptz,unique(user_id,unique_key));
alter table public.pulse_notice_preferences enable row level security;
alter table public.pulse_notices enable row level security;
revoke all on public.pulse_notice_preferences,public.pulse_notices from public,anon,authenticated;
grant select,insert,update on public.pulse_notice_preferences to authenticated;
grant select on public.pulse_notices to authenticated;
grant update(read_at) on public.pulse_notices to authenticated;
create policy notice_preferences_self on public.pulse_notice_preferences for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
create policy notice_self on public.pulse_notices for select to authenticated using(user_id=auth.uid());
create policy notice_read_mark on public.pulse_notices for update to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
create index pulse_notices_user_date on public.pulse_notices(user_id,created_at desc);
create function pulse_internal.send_notice(p_user uuid,p_kind text,p_title text,p_body text,p_route text,p_key text) returns void language plpgsql security definer set search_path='' as $$
begin
 if p_user is null then return;end if;
 if exists(select 1 from public.pulse_notice_preferences p where p.user_id=p_user and not(case p_kind when 'reminders' then p.reminders when 'invites' then p.invites when 'gifts' then p.gifts when 'results' then p.results else false end)) then return;end if;
 insert into public.pulse_notices(user_id,kind,title,body,route,unique_key) values(p_user,p_kind,p_title,p_body,p_route,p_key) on conflict do nothing;
end $$;
revoke all on function pulse_internal.send_notice(uuid,text,text,text,text,text) from public,anon,authenticated;
create function pulse_internal.notice_trigger() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if TG_TABLE_NAME='pulse_kingdom_invites' then
 perform pulse_internal.send_notice(new.user_id,'invites','دعوة مملكة','وصلتك دعوة للانضمام إلى مملكة نبض.','kingdoms','kingdom:'||new.kingdom_id||':'||new.created_at);
 elsif TG_TABLE_NAME='pulse_private_invites' then
 perform pulse_internal.send_notice(new.recipient_id,'invites','دعوة تحدٍّ','وصلتك دعوة إلى تحدٍّ خاص.','private','private:'||new.event_id);
 elsif TG_TABLE_NAME='pulse_shop_orders' and new.buyer_id<>new.recipient_id then
 perform pulse_internal.send_notice(new.recipient_id,'gifts','هدية جديدة','أرسل لك صديق هدية تقديرية.','gifts','gift:'||new.id);
 elsif TG_TABLE_NAME='pulse_appeals' and old.status<>new.status then
 perform pulse_internal.send_notice(new.user_id,'results','نتيجة الاعتراض','تمت مراجعة اعتراضك.','justice','appeal:'||new.id||':'||new.status);
 end if;
 return new;
end $$;
revoke all on function pulse_internal.notice_trigger() from public,anon,authenticated;
create trigger notice_kingdom after insert on public.pulse_kingdom_invites for each row execute function pulse_internal.notice_trigger();
create trigger notice_private after insert on public.pulse_private_invites for each row execute function pulse_internal.notice_trigger();
create trigger notice_gift after insert on public.pulse_shop_orders for each row execute function pulse_internal.notice_trigger();
create trigger notice_appeal after update of status on public.pulse_appeals for each row execute function pulse_internal.notice_trigger();
create function pulse_internal.notice_tick() returns void language plpgsql security invoker set search_path='' as $$
declare r record;
begin
 for r in select s.user_id,e.id,e.title from public.pulse_calendar_saves s join public.pulse_league_events e on e.id=s.event_id where e.starts_at between now()-interval '10 minutes' and now()+interval '30 minutes' and (e.kind<>'private' or e.creator_id=s.user_id or exists(select 1 from public.pulse_private_invites i where i.event_id=e.id and i.recipient_id=s.user_id)) loop
 perform pulse_internal.send_notice(r.user_id,'reminders','موعد منافسة',r.title,'calendar','start:'||r.id);
 end loop;
 for r in select m.user_id,e.id,e.title from public.pulse_league_members m join public.pulse_league_events e on e.id=m.event_id where e.ends_at between now()-interval '1 day' and now() loop
 perform pulse_internal.send_notice(r.user_id,'results','انتهت منافسة',r.title,'passport','end:'||r.id);
 end loop;
end $$;
revoke all on function pulse_internal.notice_tick() from public,anon,authenticated;
select cron.schedule('nexa-pulse-notices','*/10 * * * *','select pulse_internal.notice_tick()');
-- Collaborative projects with append-only contributions and leader closure.
create table public.pulse_projects(id uuid primary key default gen_random_uuid(),owner_id uuid not null references auth.users on delete cascade default auth.uid(),title text not null check(char_length(trim(title)) between 3 and 100),description text not null check(char_length(trim(description)) between 3 and 500),closed boolean not null default false,created_at timestamptz default now());
create table public.pulse_project_parts(id uuid primary key default gen_random_uuid(),project_id uuid references public.pulse_projects on delete cascade,user_id uuid not null references auth.users on delete cascade default auth.uid(),body text not null check(char_length(trim(body)) between 3 and 1000),created_at timestamptz default now());
alter table public.pulse_projects enable row level security;
alter table public.pulse_project_parts enable row level security;
revoke all on public.pulse_projects,public.pulse_project_parts from public,anon,authenticated;
grant select on public.pulse_projects,public.pulse_project_parts to authenticated;
grant insert(title,description),update(closed) on public.pulse_projects to authenticated;
grant insert(project_id,body) on public.pulse_project_parts to authenticated;
create policy projects_read on public.pulse_projects for select to authenticated using(true);
create policy projects_create on public.pulse_projects for insert to authenticated with check(owner_id=auth.uid());
create policy projects_close on public.pulse_projects for update to authenticated using(owner_id=auth.uid()) with check(owner_id=auth.uid());
create policy parts_read on public.pulse_project_parts for select to authenticated using(true);
create policy parts_write on public.pulse_project_parts for insert to authenticated with check(user_id=auth.uid() and exists(select 1 from public.pulse_projects p where p.id=project_id and not p.closed));
create trigger pulse_pause_projects before insert on public.pulse_projects for each row execute function pulse_internal.guard_feature('collab');
create trigger pulse_pause_parts before insert on public.pulse_project_parts for each row execute function pulse_internal.guard_feature('collab');
create function pulse_internal.limit_project() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 perform pg_advisory_xact_lock(hashtextextended(auth.uid()::text,931));
 if TG_TABLE_NAME='pulse_projects' then
 if (select count(*) from public.pulse_projects where owner_id=auth.uid() and created_at>now()-interval '1 day')>=3 then raise exception 'Daily project limit';end if;
 else
 if (select count(*) from public.pulse_project_parts where user_id=auth.uid() and created_at>now()-interval '1 day')>=20 then raise exception 'Daily contribution limit';end if;
 end if;return new;
end $$;
revoke all on function pulse_internal.limit_project() from public,anon,authenticated;
create trigger project_rate before insert on public.pulse_projects for each row execute function pulse_internal.limit_project();
create trigger part_rate before insert on public.pulse_project_parts for each row execute function pulse_internal.limit_project();
create view public.pulse_project_feed with(security_invoker=true) as select p.*,coalesce(u.display_name,u.username,'مشارك') display_name from public.pulse_project_parts p left join public.profiles u on u.id=p.user_id;
revoke all on public.pulse_project_feed from public,anon,authenticated;
grant select on public.pulse_project_feed to authenticated;
