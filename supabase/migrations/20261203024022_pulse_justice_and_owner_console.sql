
-- Competition appeals, owner decisions and audit trail. No automatic penalties.
create table public.pulse_appeals(id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users on delete cascade default auth.uid(),event_id uuid references public.pulse_league_events on delete cascade,reason text not null check(char_length(trim(reason)) between 10 and 500),status text not null default 'pending' check(status in ('pending','accepted','rejected')),decision text,created_at timestamptz default now(),resolved_at timestamptz,unique(user_id,event_id));
alter table public.pulse_appeals enable row level security;
revoke all on public.pulse_appeals from public,anon,authenticated;
grant select on public.pulse_appeals to authenticated;
grant insert(event_id,reason) on public.pulse_appeals to authenticated;
create policy appeals_read on public.pulse_appeals for select to authenticated using(user_id=auth.uid() or public.nexa_is_owner());
create policy appeals_create on public.pulse_appeals for insert to authenticated with check(user_id=auth.uid() and exists(select 1 from public.pulse_league_members m join public.pulse_league_events e on e.id=m.event_id where m.event_id=pulse_appeals.event_id and m.user_id=auth.uid() and e.ends_at<=now() and e.ends_at>now()-interval '14 days'));
alter table pulse_internal.anon_reports add column status text not null default 'pending' check(status in ('pending','reviewed','dismissed'));
create table public.pulse_feature_flags(key text primary key,enabled boolean not null default true);
insert into public.pulse_feature_flags(key) values('anon'),('shop'),('kingdoms'),('academy'),('polls'),('collab');
alter table public.pulse_feature_flags enable row level security;
revoke all on public.pulse_feature_flags from public,anon,authenticated;
grant select on public.pulse_feature_flags to authenticated;
create policy pulse_flags_read on public.pulse_feature_flags for select to authenticated using(true);
create function pulse_internal.owner_pulse_data() returns jsonb language plpgsql stable security definer set search_path='' as $$
begin
 if auth.uid() is null or not public.nexa_is_owner() then return null;end if;
 return jsonb_build_object(
 'events',(select count(*) from public.pulse_league_events),
 'entries',(select count(*) from public.pulse_league_entries),
 'kingdoms',(select count(*) from public.pulse_kingdoms),
 'students',(select count(distinct user_id) from public.pulse_academy_progress),
 'appeals',coalesce((select jsonb_agg(to_jsonb(a)) from (select id,event_id,reason,status,decision,created_at from public.pulse_appeals order by created_at desc limit 50)a),'[]'::jsonb),
 'reports',coalesce((select jsonb_agg(to_jsonb(r)) from (select r.post_id,r.reason,r.status,r.created_at,p.body,p.hidden,r.reporter_id from pulse_internal.anon_reports r join pulse_internal.anon_posts p on p.id=r.post_id order by r.created_at desc limit 50)r),'[]'::jsonb),
 'catalog',coalesce((select jsonb_agg(to_jsonb(c)) from public.pulse_shop_catalog c),'[]'::jsonb),
 'flags',coalesce((select jsonb_agg(to_jsonb(f)) from public.pulse_feature_flags f),'[]'::jsonb),
 'audit',coalesce((select jsonb_agg(to_jsonb(a)) from (select action,entity_type,created_at,details from public.nexa_owner_audit_events where entity_type like 'pulse_%' order by created_at desc limit 30)a),'[]'::jsonb)
 );
end $$;
create function pulse_internal.owner_pulse_action(p_action text,p_id text,p_value text default '',p_extra text default '') returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); affected integer; entity uuid;
begin
 if me is null or not public.nexa_is_owner() then return false;end if;
 case p_action
 when 'resolve_appeal' then
   if p_value not in ('accepted','rejected') or char_length(trim(p_extra)) not between 5 and 500 then return false;end if;
   entity:=p_id::uuid;
   update public.pulse_appeals set status=p_value,decision=trim(p_extra),resolved_at=now() where id=entity and status='pending';
 when 'hide_anon' then
   entity:=p_id::uuid;
   update pulse_internal.anon_posts set hidden=true where id=entity and not hidden;
   update pulse_internal.anon_reports set status='reviewed' where post_id=entity and status='pending';
 when 'dismiss_anon' then
   entity:=p_id::uuid;
   update pulse_internal.anon_reports set status='dismissed' where post_id=entity and reporter_id=p_value::uuid and status='pending';
 when 'catalog_toggle' then
   if p_value not in ('true','false') then return false;end if;
   update public.pulse_shop_catalog set active=p_value::boolean where id=p_id;
 when 'catalog_price' then
   if p_value !~ '^[0-9]{1,5}$' or p_value::int not between 1 and 10000 then return false;end if;
   update public.pulse_shop_catalog set price=p_value::int where id=p_id;
 when 'feature' then
   if p_value not in ('true','false') then return false;end if;
   update public.pulse_feature_flags set enabled=p_value::boolean where key=p_id;
 when 'event' then
   if p_id not in ('custom','live','team','world','creative','talent','charity','collab','country','opinion','lightning') or char_length(trim(p_value)) not between 3 and 120 or char_length(trim(p_extra)) not between 3 and 1000 then return false;end if;
   insert into public.pulse_league_events(kind,title,description,starts_at,ends_at,creator_id) values(p_id,trim(p_value),trim(p_extra),now(),now()+interval '24 hours',me) returning id into entity;
 else return false;
 end case;
 get diagnostics affected=row_count;
 if affected=0 then return false;end if;
 insert into public.nexa_owner_audit_events(actor_id,action,entity_type,entity_id,details) values(me,p_action,'pulse_'||p_action,entity,jsonb_build_object('target',p_id,'value',p_value));
 return true;
end $$;
revoke all on function pulse_internal.owner_pulse_data(),pulse_internal.owner_pulse_action(text,text,text,text) from public,anon,authenticated;
grant execute on function pulse_internal.owner_pulse_data(),pulse_internal.owner_pulse_action(text,text,text,text) to authenticated;
create function public.pulse_owner_data() returns jsonb language sql stable security invoker set search_path='' as $$select pulse_internal.owner_pulse_data()$$;
create function public.pulse_owner_action(p_action text,p_id text,p_value text default '',p_extra text default '') returns boolean language sql security invoker set search_path='' as $$select pulse_internal.owner_pulse_action(p_action,p_id,p_value,p_extra)$$;
revoke all on function public.pulse_owner_data(),public.pulse_owner_action(text,text,text,text) from public,anon,authenticated;
grant execute on function public.pulse_owner_data(),public.pulse_owner_action(text,text,text,text) to authenticated;
-- Flag enforcement, including direct API writes.
create function pulse_internal.feature_enabled(p_key text) returns boolean language sql stable security invoker set search_path='' as $$select coalesce((select enabled from public.pulse_feature_flags where key=p_key),true)$$;
revoke all on function pulse_internal.feature_enabled(text) from public,anon,authenticated;
grant execute on function pulse_internal.feature_enabled(text) to authenticated;
create function pulse_internal.guard_feature() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if not pulse_internal.feature_enabled(TG_ARGV[0]) then raise exception 'Pulse feature paused';end if;
 return new;
end $$;
revoke all on function pulse_internal.guard_feature() from public,anon,authenticated;
create trigger pulse_pause_anon before insert on pulse_internal.anon_posts for each row execute function pulse_internal.guard_feature('anon');
create trigger pulse_pause_shop before insert on public.pulse_shop_orders for each row execute function pulse_internal.guard_feature('shop');
create trigger pulse_pause_kingdom before insert on public.pulse_kingdoms for each row execute function pulse_internal.guard_feature('kingdoms');
create trigger pulse_pause_kingdom_member before insert on public.pulse_kingdom_members for each row execute function pulse_internal.guard_feature('kingdoms');
create trigger pulse_pause_academy before insert on public.pulse_academy_progress for each row execute function pulse_internal.guard_feature('academy');
create trigger pulse_pause_poll before insert on public.pulse_polls for each row execute function pulse_internal.guard_feature('polls');
create trigger pulse_pause_poll_vote before insert on public.pulse_poll_votes for each row execute function pulse_internal.guard_feature('polls');
