alter table public.comments add column if not exists voice_path text, add column if not exists voice_duration_ms integer, add column if not exists voice_waveform integer[];
alter table public.comments drop constraint comments_text_check;
alter table public.comments add constraint comments_text_check check (length(text)<=1000 and (length(text)>=1 or image_uri is not null or voice_path is not null));
alter table public.comments add constraint comments_voice_check check (
 (voice_path is null and voice_duration_ms is null and voice_waveform is null) or
 (voice_path is not null and voice_path like author_id::text || '/%.m4a' and voice_path ~ '^[0-9a-f-]{36}/[0-9a-f-]{36}\.m4a$' and voice_duration_ms is not null and voice_duration_ms between 500 and 120000 and voice_waveform is not null and cardinality(voice_waveform) between 1 and 40 and array_position(voice_waveform,null) is null and 0 <= all(voice_waveform) and 100 >= all(voice_waveform))
);
create unique index comments_voice_path_unique on public.comments(voice_path) where voice_path is not null;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('comment-voice','comment-voice',false,2097152,array['audio/mp4','audio/m4a','audio/x-m4a']) on conflict(id) do nothing;
create policy comment_voice_insert on storage.objects for insert to authenticated with check(bucket_id='comment-voice' and (storage.foldername(name))[1]=(select auth.uid())::text and name ~ '^[0-9a-f-]{36}/[0-9a-f-]{36}\.m4a$' and public.nexa_can_use_feature('comments_enabled'));
create policy comment_voice_read on storage.objects for select to authenticated using(bucket_id='comment-voice' and ((storage.foldername(name))[1]=(select auth.uid())::text or exists(select 1 from public.comments c where c.voice_path=storage.objects.name and public.nexa_can_view_post(c.post_id))));
create policy comment_voice_delete on storage.objects for delete to authenticated using(bucket_id='comment-voice' and (storage.foldername(name))[1]=(select auth.uid())::text);
