
-- Structured opinion polls. Votes are private; only totals are displayed.
create table public.pulse_polls(id uuid primary key default gen_random_uuid(),creator_id uuid references auth.users on delete cascade default auth.uid(),question text not null check(char_length(trim(question)) between 5 and 160),options text[] not null check(cardinality(options) between 2 and 4),ends_at timestamptz not null,created_at timestamptz not null default now());
create table public.pulse_poll_votes(poll_id uuid references public.pulse_polls on delete cascade,user_id uuid references auth.users on delete cascade default auth.uid(),choice integer not null check(choice between 0 and 3),primary key(poll_id,user_id));
alter table public.pulse_polls enable row level security;
alter table public.pulse_poll_votes enable row level security;
revoke all on public.pulse_polls,public.pulse_poll_votes from public,anon,authenticated;
grant select on public.pulse_polls,public.pulse_poll_votes to authenticated;
grant insert(question,options,ends_at) on public.pulse_polls to authenticated;
grant insert(poll_id,choice) on public.pulse_poll_votes to authenticated;
grant delete on public.pulse_poll_votes to authenticated;
create policy polls_read on public.pulse_polls for select to authenticated using(true);
create policy polls_create on public.pulse_polls for insert to authenticated with check(creator_id=auth.uid() and ends_at>now() and ends_at<=now()+interval '7 days');
create policy poll_vote_self on public.pulse_poll_votes for select to authenticated using(user_id=auth.uid());
create policy poll_vote_insert on public.pulse_poll_votes for insert to authenticated with check(user_id=auth.uid() and exists(select 1 from public.pulse_polls p where p.id=poll_id and now()<p.ends_at and choice<cardinality(p.options)));
create policy poll_vote_delete on public.pulse_poll_votes for delete to authenticated using(user_id=auth.uid() and exists(select 1 from public.pulse_polls p where p.id=poll_id and now()<p.ends_at));
create function pulse_internal.poll_validate() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if exists(select 1 from unnest(new.options) x where x is null or char_length(trim(x)) not between 1 and 80) or (select count(distinct lower(trim(x))) from unnest(new.options)x)<>cardinality(new.options) then raise exception 'Invalid poll options'; end if;
 if new.creator_id is not null then
 perform pg_advisory_xact_lock(hashtextextended(new.creator_id::text,332));
 if (select count(*) from public.pulse_polls where creator_id=new.creator_id and created_at>now()-interval '24 hours')>=5 then raise exception 'Daily poll limit'; end if;
 end if;
 return new;
end $$;
revoke all on function pulse_internal.poll_validate() from public,anon,authenticated;
create trigger pulse_poll_validate before insert on public.pulse_polls for each row execute function pulse_internal.poll_validate();
create function pulse_internal.poll_results(p_poll uuid) returns table(choice integer,votes bigint) language sql stable security definer set search_path='' as $$
 select v.choice,count(*) from public.pulse_poll_votes v where auth.uid() is not null and v.poll_id=p_poll group by v.choice
$$;
revoke all on function pulse_internal.poll_results(uuid) from public,anon,authenticated;
grant execute on function pulse_internal.poll_results(uuid) to authenticated;
create function public.pulse_poll_results(p_poll uuid) returns table(choice integer,votes bigint) language sql stable security invoker set search_path='' as $$select * from pulse_internal.poll_results(p_poll)$$;
revoke all on function public.pulse_poll_results(uuid) from public,anon,authenticated;
grant execute on function public.pulse_poll_results(uuid) to authenticated;
-- Anonymous posts: identity stays in a non-exposed table, available for administrator review.
create table pulse_internal.anon_posts(id uuid primary key default gen_random_uuid(),author_id uuid not null references auth.users on delete cascade,body text not null check(char_length(trim(body)) between 3 and 500),created_at timestamptz not null default now(),hidden boolean not null default false);
create table pulse_internal.anon_reports(post_id uuid references pulse_internal.anon_posts on delete cascade,reporter_id uuid references auth.users on delete cascade,reason text not null check(char_length(trim(reason)) between 3 and 300),created_at timestamptz default now(),primary key(post_id,reporter_id));
revoke all on pulse_internal.anon_posts,pulse_internal.anon_reports from public,anon,authenticated;
create function pulse_internal.anon_list() returns table(id uuid,body text,created_at timestamptz,is_mine boolean,reported boolean) language sql stable security definer set search_path='' as $$
 select p.id,p.body,p.created_at,p.author_id=auth.uid(),exists(select 1 from pulse_internal.anon_reports r where r.post_id=p.id and r.reporter_id=auth.uid())
 from pulse_internal.anon_posts p where auth.uid() is not null and not p.hidden order by p.created_at desc limit 50
$$;
create function pulse_internal.anon_publish(p_body text) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();
begin
 if me is null or p_body is null or char_length(trim(p_body)) not between 3 and 500 then return false; end if;
 perform pg_advisory_xact_lock(hashtextextended(me::text,334));
 if (select count(*) from pulse_internal.anon_posts where author_id=me and created_at>now()-interval '24 hours')>=3 then return false; end if;
 insert into pulse_internal.anon_posts(author_id,body) values(me,trim(p_body));return true;
end $$;
create function pulse_internal.anon_report(p_post uuid,p_reason text) returns boolean language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or p_reason is null or char_length(trim(p_reason)) not between 3 and 300 or not exists(select 1 from pulse_internal.anon_posts where id=p_post and not hidden and author_id<>auth.uid()) then return false; end if;
 insert into pulse_internal.anon_reports(post_id,reporter_id,reason) values(p_post,auth.uid(),trim(p_reason)) on conflict do nothing;
 return found;
end $$;
create function pulse_internal.anon_remove(p_post uuid) returns boolean language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null then return false; end if;
 update pulse_internal.anon_posts set hidden=true where id=p_post and author_id=auth.uid() and not hidden;return found;
end $$;
revoke all on function pulse_internal.anon_list(),pulse_internal.anon_publish(text),pulse_internal.anon_report(uuid,text),pulse_internal.anon_remove(uuid) from public,anon,authenticated;
grant execute on function pulse_internal.anon_list(),pulse_internal.anon_publish(text),pulse_internal.anon_report(uuid,text),pulse_internal.anon_remove(uuid) to authenticated;
create function public.pulse_anon_list() returns table(id uuid,body text,created_at timestamptz,is_mine boolean,reported boolean) language sql stable security invoker set search_path='' as $$select * from pulse_internal.anon_list()$$;
create function public.pulse_anon_publish(p_body text) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.anon_publish(p_body)$$;
create function public.pulse_anon_report(p_post uuid,p_reason text) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.anon_report(p_post,p_reason)$$;
create function public.pulse_anon_remove(p_post uuid) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.anon_remove(p_post)$$;
revoke all on function public.pulse_anon_list(),public.pulse_anon_publish(text),public.pulse_anon_report(uuid,text),public.pulse_anon_remove(uuid) from public,anon,authenticated;
grant execute on function public.pulse_anon_list(),public.pulse_anon_publish(text),public.pulse_anon_report(uuid,text),public.pulse_anon_remove(uuid) to authenticated;
