
drop policy if exists nexa_story_media_read on storage.objects;
drop policy if exists nexa_clip_storage_read on storage.objects;
drop policy if exists nexa_clip_covers_read on storage.objects;

create policy nexa_story_media_private_read
on storage.objects for select to authenticated
using (
  bucket_id = 'story-media'
  and (select auth.uid()) is not null
  and (
    (storage.foldername(name))[1] = (select auth.uid())::text
    or exists (
      select 1
      from public.stories s
      where s.image_uri is not null
        and split_part(s.image_uri, '/story-media/', 2) = storage.objects.name
        and s.expires_at > now()
        and public.nexa_can_view_profile(s.author_id)
    )
  )
);

create policy nexa_clip_storage_private_read
on storage.objects for select to authenticated
using (
  bucket_id = 'clips-media'
  and (select auth.uid()) is not null
  and (
    (storage.foldername(name))[1] = (select auth.uid())::text
    or exists (
      select 1
      from public.clips c
      where c.video_path = storage.objects.name
        and public.nexa_can_view_profile(c.author_id)
    )
  )
);

create policy nexa_clip_covers_private_read
on storage.objects for select to authenticated
using (
  bucket_id = 'clip-covers'
  and (select auth.uid()) is not null
  and (
    (storage.foldername(name))[1] = (select auth.uid())::text
    or exists (
      select 1
      from public.clips c
      where c.cover_url is not null
        and split_part(c.cover_url, '/clip-covers/', 2) = storage.objects.name
        and public.nexa_can_view_profile(c.author_id)
    )
  )
);

