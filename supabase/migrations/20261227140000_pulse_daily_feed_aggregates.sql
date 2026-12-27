-- Additive, non-conflicting migration for Nexa Pulse daily feed aggregates.
-- Provides server-side reaction_count, liked_by_me, and comment_count per entry
-- to avoid PostgREST's 1,000-row cap on raw pulse_reactions fetches and reduce round-trips.

create or replace function public.pulse_daily_feed_page(
  p_prompt_id uuid,
  p_limit integer default 40,
  p_offset integer default 0
)
returns table (
  id uuid,
  user_id uuid,
  username text,
  display_name text,
  avatar_url text,
  body text,
  image_path text,
  video_path text,
  world_id text,
  world_name text,
  created_at timestamptz,
  reaction_count bigint,
  liked_by_me boolean,
  comment_count bigint
)
language sql
stable
security invoker
set search_path = ''
as $$
  with page_entries as (
    select
      e.id,
      e.user_id,
      e.body,
      e.image_path,
      e.video_path,
      e.world_id,
      e.world_name,
      e.created_at
    from public.pulse_entries e
    where e.prompt_id = p_prompt_id
    order by e.created_at desc, e.id desc
    limit greatest(1, least(coalesce(p_limit, 40), 100))
    offset greatest(0, coalesce(p_offset, 0))
  ),
  reaction_stats as (
    select
      r.entry_id,
      count(*)::bigint as reaction_count,
      bool_or(r.user_id = (select auth.uid())) as liked_by_me
    from public.pulse_reactions r
    join page_entries pe on pe.id = r.entry_id
    group by r.entry_id
  ),
  comment_stats as (
    select
      c.entry_id,
      count(*)::bigint as comment_count
    from public.pulse_comments c
    join page_entries pe on pe.id = c.entry_id
    group by c.entry_id
  )
  select
    pe.id,
    pe.user_id,
    coalesce(pr.username, 'user') as username,
    coalesce(pr.display_name, pr.username, 'user') as display_name,
    pr.avatar_url,
    pe.body,
    pe.image_path,
    pe.video_path,
    pe.world_id,
    pe.world_name,
    pe.created_at,
    coalesce(rs.reaction_count, 0::bigint) as reaction_count,
    coalesce(rs.liked_by_me, false) as liked_by_me,
    coalesce(cs.comment_count, 0::bigint) as comment_count
  from page_entries pe
  left join public.profiles pr on pr.id = pe.user_id
  left join reaction_stats rs on rs.entry_id = pe.id
  left join comment_stats cs on cs.entry_id = pe.id
  order by pe.created_at desc, pe.id desc;
$$;

revoke all on function public.pulse_daily_feed_page(uuid, integer, integer) from public, anon;
grant execute on function public.pulse_daily_feed_page(uuid, integer, integer) to authenticated;
