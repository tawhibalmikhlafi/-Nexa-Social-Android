CREATE OR REPLACE FUNCTION public.nexa_can_view_post(target_post_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
    SELECT EXISTS (
        SELECT 1
        FROM public.posts p
        WHERE p.id = target_post_id
          AND (
            p.author_id = auth.uid()
            OR (
                NOT EXISTS (
                    SELECT 1
                    FROM public.blocks b
                    WHERE (b.blocker_id = auth.uid() AND b.blocked_id = p.author_id)
                       OR (b.blocker_id = p.author_id AND b.blocked_id = auth.uid())
                )
                AND EXISTS (
                    SELECT 1
                    FROM public.profiles owner_profile
                    WHERE owner_profile.id = p.author_id
                      AND owner_profile.account_status = 'ACTIVE'
                )
                AND (p.audience = 'PUBLIC_LOCAL' OR p.audience = 'FOLLOWERS')
                AND (
                    NOT coalesce((
                        SELECT coalesce(s.is_private_account, owner_profile.is_private_account, false)
                        FROM public.profiles owner_profile
                        LEFT JOIN public.user_privacy_settings s ON s.user_id = owner_profile.id
                        WHERE owner_profile.id = p.author_id
                    ), false)
                    OR EXISTS (
                        SELECT 1 FROM public.follows f
                        WHERE f.follower_id = auth.uid()
                          AND f.following_id = p.author_id
                    )
                )
                AND (
                    p.audience = 'PUBLIC_LOCAL'
                    OR EXISTS (
                        SELECT 1 FROM public.follows f
                        WHERE f.follower_id = auth.uid()
                          AND f.following_id = p.author_id
                    )
                )
            )
          )
    );
$function$;

CREATE OR REPLACE FUNCTION public.nexa_can_view_note(note_owner uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
    SELECT auth.uid() = note_owner
       OR (
         auth.uid() IS NOT NULL
         AND NOT EXISTS (
           SELECT 1 FROM public.blocks b
           WHERE (b.blocker_id = auth.uid() AND b.blocked_id = note_owner)
              OR (b.blocker_id = note_owner AND b.blocked_id = auth.uid())
         )
         AND EXISTS (
           SELECT 1 FROM public.user_notes n
           WHERE n.user_id = note_owner
             AND n.expires_at > now()
             AND (
               n.visibility = 'EVERYONE'
               OR (n.visibility = 'FOLLOWING' AND EXISTS (
                 SELECT 1 FROM public.follows f
                 WHERE f.follower_id = note_owner AND f.following_id = auth.uid()
               ))
               OR (n.visibility = 'FOLLOWERS' AND EXISTS (
                 SELECT 1 FROM public.follows f
                 WHERE f.follower_id = auth.uid() AND f.following_id = note_owner
               ))
             )
         )
       );
$function$;

CREATE OR REPLACE FUNCTION public.nexa_can_view_profile(target_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public', 'pg_temp'
AS $function$
  SELECT target_user = (SELECT auth.uid())
    OR (
      NOT EXISTS (
        SELECT 1 FROM public.blocks b
        WHERE (b.blocker_id = (SELECT auth.uid()) AND b.blocked_id = target_user)
           OR (b.blocker_id = target_user AND b.blocked_id = (SELECT auth.uid()))
      )
      AND EXISTS (
        SELECT 1
        FROM public.profiles p
        LEFT JOIN public.user_privacy_settings s ON s.user_id = p.id
        WHERE p.id = target_user
          AND p.account_status = 'ACTIVE'
          AND (
            NOT coalesce(s.is_private_account, p.is_private_account, false)
            OR EXISTS (
              SELECT 1 FROM public.follows f
              WHERE f.follower_id = (SELECT auth.uid())
                AND f.following_id = target_user
            )
          )
      )
    );
$function$;
