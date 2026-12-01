CREATE OR REPLACE FUNCTION public.nexa_can_view_story_author(target_user uuid)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO 'public','pg_temp'
AS $function$
SELECT (SELECT auth.uid()) IS NOT NULL AND (
 target_user = (SELECT auth.uid()) OR (
 public.nexa_can_view_profile(target_user) AND
 public.nexa_audience_allows((SELECT s.story_audience FROM public.user_privacy_settings s WHERE s.user_id=target_user),target_user)
 ));
$function$;
REVOKE ALL ON FUNCTION public.nexa_can_view_story_author(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexa_can_view_story_author(uuid) TO authenticated;
ALTER POLICY nexa_stories_select ON public.stories USING (expires_at > now() AND public.nexa_can_view_story_author(author_id));
ALTER POLICY nexa_story_media_private_read ON storage.objects USING (bucket_id='story-media' AND (SELECT auth.uid()) IS NOT NULL AND ((storage.foldername(name))[1]=(SELECT auth.uid())::text OR EXISTS (SELECT 1 FROM public.stories s WHERE s.image_uri IS NOT NULL AND split_part(s.image_uri,'/story-media/',2)=objects.name AND s.expires_at>now() AND public.nexa_can_view_story_author(s.author_id))));
