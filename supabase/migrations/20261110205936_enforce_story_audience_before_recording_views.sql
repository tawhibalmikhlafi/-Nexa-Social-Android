CREATE OR REPLACE FUNCTION public.record_story_view(target_story_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
    viewer uuid := auth.uid();
    story_author uuid;
    story_expires timestamptz;
    author_private boolean;
    story_rule text;
BEGIN
    IF viewer IS NULL THEN
        RAISE EXCEPTION 'not authenticated' USING errcode = '42501';
    END IF;

    SELECT s.author_id, s.expires_at
      INTO story_author, story_expires
      FROM public.stories s
     WHERE s.id = target_story_id;

    IF story_author IS NULL OR story_expires <= now() THEN
        RETURN false;
    END IF;
    IF story_author = viewer THEN
        RETURN false;
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.blocks b
        WHERE (b.blocker_id = viewer AND b.blocked_id = story_author)
           OR (b.blocker_id = story_author AND b.blocked_id = viewer)
    ) THEN
        RETURN false;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = story_author AND p.account_status = 'ACTIVE'
    ) THEN
        RETURN false;
    END IF;

    SELECT coalesce(s.story_audience, 'everyone'),
           coalesce(s.is_private_account, p.is_private_account, false)
      INTO story_rule, author_private
      FROM public.profiles p
      LEFT JOIN public.user_privacy_settings s ON s.user_id = p.id
     WHERE p.id = story_author;

    IF NOT public.nexa_audience_allows(story_rule, story_author) THEN
        RETURN false;
    END IF;

    IF author_private AND NOT EXISTS (
        SELECT 1 FROM public.follows f
        WHERE f.follower_id = viewer AND f.following_id = story_author
    ) THEN
        RETURN false;
    END IF;

    INSERT INTO public.story_views (story_id, viewer_id)
    VALUES (target_story_id, viewer)
    ON CONFLICT (story_id, viewer_id) DO NOTHING;

    RETURN true;
END;
$function$;
