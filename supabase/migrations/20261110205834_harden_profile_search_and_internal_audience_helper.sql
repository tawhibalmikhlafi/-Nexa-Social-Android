CREATE OR REPLACE FUNCTION public.nexa_search_users(q text, lim integer DEFAULT 20)
RETURNS SETOF public.profiles
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
    SELECT p.*
    FROM public.profiles p
    LEFT JOIN public.user_privacy_settings s ON s.user_id = p.id
    WHERE p.account_status = 'ACTIVE'
      AND (p.id = auth.uid() OR coalesce(s.show_in_search, true))
      AND public.nexa_can_view_profile(p.id)
      AND NOT EXISTS (
          SELECT 1
          FROM public.blocks b
          WHERE (b.blocker_id = auth.uid() AND b.blocked_id = p.id)
             OR (b.blocker_id = p.id AND b.blocked_id = auth.uid())
      )
      AND (
          p.username ILIKE '%' || coalesce(q, '') || '%'
          OR p.display_name ILIKE '%' || coalesce(q, '') || '%'
      )
    ORDER BY
      CASE
        WHEN p.username = coalesce(q, '') THEN 0
        WHEN p.username ILIKE coalesce(q, '') || '%' THEN 1
        ELSE 2
      END,
      p.username
    LIMIT greatest(1, least(coalesce(lim, 20), 50));
$function$;

REVOKE EXECUTE ON FUNCTION public.nexa_audience_allows(text, uuid) FROM PUBLIC, anon, authenticated;
