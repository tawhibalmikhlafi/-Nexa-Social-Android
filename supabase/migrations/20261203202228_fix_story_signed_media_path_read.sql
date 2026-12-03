-- Match the actual object path, not the temporary signed URL query string.
-- Retain author ownership, story visibility, expiry and private storage.
ALTER POLICY nexa_story_media_private_read ON storage.objects USING (
  bucket_id = 'story-media'
  AND (SELECT auth.uid()) IS NOT NULL
  AND (
    (storage.foldername(name))[1] = (SELECT auth.uid())::text
    OR EXISTS (
      SELECT 1 FROM public.stories s
      WHERE s.image_uri IS NOT NULL
        AND s.expires_at > now()
        AND public.nexa_can_view_story_author(s.author_id)
        AND (storage.foldername(objects.name))[1] = s.author_id::text
        AND split_part(split_part(split_part(s.image_uri, '/story-media/', 2), '?', 1), '#', 1) = objects.name
    )
  )
);
