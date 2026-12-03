create or replace function public.pulse_challenge_catalog(p_status text default 'OPEN',p_query text default '',p_kinds text[] default null,p_mine boolean default false,p_offset integer default 0) returns jsonb
language sql stable security invoker set search_path='' as $$
select coalesce(jsonb_agg(to_jsonb(x) order by x.sort_at,x.id),'[]'::jsonb) from (
 select e.*,case when e.ends_at<=now() then 'ENDED' when e.starts_at>now() then 'UPCOMING' else 'OPEN' end as challenge_status,
 exists(select 1 from public.pulse_league_members m where m.event_id=e.id and m.user_id=auth.uid()) as joined,
 exists(select 1 from public.pulse_league_entries s where s.event_id=e.id and s.user_id=auth.uid()) as submitted,
 exists(select 1 from public.pulse_league_votes v where v.event_id=e.id and v.user_id=auth.uid()) as voted,
 (select count(*) from public.pulse_league_members m where m.event_id=e.id) as member_count,
 (select count(*) from public.pulse_league_entries s where s.event_id=e.id) as entry_count,
 case when e.creator_id is null or exists(select 1 from public.pulse_event_final_results f where f.event_id=e.id and f.winner_id=auth.uid()) then true else false end as official_hint,
 case when e.ends_at<=now() then -extract(epoch from e.ends_at) else extract(epoch from case when e.starts_at>now() then e.starts_at else e.ends_at end) end as sort_at
 from public.pulse_league_events e where auth.uid() is not null
 and (p_kinds is null or cardinality(p_kinds)=0 or e.kind=any(p_kinds))
 and (case p_status when 'OPEN' then e.starts_at<=now() and e.ends_at>now() when 'UPCOMING' then e.starts_at>now() when 'ENDED' then e.ends_at<=now() when 'ALL' then true else false end)
 and (coalesce(trim(p_query),'')='' or position(lower(left(trim(p_query),100)) in lower(e.title||' '||e.description))>0)
 and (not coalesce(p_mine,false) or e.creator_id=auth.uid() or exists(select 1 from public.pulse_league_members m where m.event_id=e.id and m.user_id=auth.uid()) or exists(select 1 from public.pulse_league_votes v where v.event_id=e.id and v.user_id=auth.uid()))
 order by sort_at,e.id limit 40 offset greatest(0,least(coalesce(p_offset,0),10000))
)x
$$;
revoke all on function public.pulse_challenge_catalog(text,text,text[],boolean,integer) from public,anon;
grant execute on function public.pulse_challenge_catalog(text,text,text[],boolean,integer) to authenticated;
create or replace function public.pulse_my_challenge_rank(p_event uuid) returns jsonb
language sql stable security invoker set search_path='' as $$
select to_jsonb(r) from (select user_id, votes,rank() over(order by votes desc) as rank,count(*) over() as total from public.pulse_league_scores where event_id=p_event) r where r.user_id=auth.uid()
$$;
revoke all on function public.pulse_my_challenge_rank(uuid) from public,anon;
grant execute on function public.pulse_my_challenge_rank(uuid) to authenticated;
