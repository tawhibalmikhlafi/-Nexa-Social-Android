CREATE OR REPLACE FUNCTION public.get_story_audience(target_story_id uuid)
 RETURNS TABLE(user_id uuid, username text, display_name text, avatar_url text, account_origin text, viewed_at timestamp with time zone, interacted_at timestamp with time zone, interaction_text text, interaction_count bigint)
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    viewer uuid := auth.uid();
    story_author uuid;
begin
    if viewer is null then
        raise exception 'not authenticated' using errcode = '42501';
    end if;

    select s.author_id into story_author
    from public.stories s
    where s.id = target_story_id;

    if story_author is null then
        raise exception 'story not found' using errcode = 'P0002';
    end if;
    if story_author <> viewer then
        raise exception 'not story owner' using errcode = '42501';
    end if;

    return query
    with story_view_rows as (
        select sv.viewer_id as uid, min(sv.viewed_at) as first_viewed_at
        from public.story_views sv
        where sv.story_id = target_story_id
        group by sv.viewer_id
    ),
    story_reply_rows as (
        select
            m.sender_id as uid,
            count(*)::bigint as reply_count,
            max(m.created_at) as last_replied_at,
            (array_agg(nullif(m.text, '') order by m.created_at desc))[1] as last_reply
        from public.messages m
        join public.conversations c on c.id = m.conversation_id
        where m.reply_to_story_id = target_story_id
          and (c.user_a = viewer or c.user_b = viewer)
          and m.sender_id <> viewer
          and not exists (select 1 from public.message_deletions md where md.message_id=m.id and md.user_id=viewer)
          and not m.is_deleted
        group by m.sender_id
    ),
    audience as (
        select uid from story_view_rows
        union
        select uid from story_reply_rows
    )
    select
        a.uid,
        p.username,
        p.display_name,
        p.avatar_url,
        p.account_origin,
        v.first_viewed_at,
        r.last_replied_at,
        r.last_reply,
        coalesce(r.reply_count, 0)
    from audience a
    join public.profiles p on p.id = a.uid
    left join story_view_rows v on v.uid = a.uid
    left join story_reply_rows r on r.uid = a.uid
    order by coalesce(r.last_replied_at, v.first_viewed_at) desc nulls last,
             p.display_name asc;
end;
$function$

