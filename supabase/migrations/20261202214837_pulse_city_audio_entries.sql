
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('nexa-pulse-audio','nexa-pulse-audio',true,10485760,array['audio/mpeg','audio/mp4','audio/aac','audio/ogg','audio/wav','audio/x-wav','audio/webm','audio/flac','audio/3gpp']) on conflict(id) do nothing;
create policy pulse_audio_read on storage.objects for select to authenticated using(bucket_id='nexa-pulse-audio');
create policy pulse_audio_insert on storage.objects for insert to authenticated with check(bucket_id='nexa-pulse-audio' and (storage.foldername(name))[1]=auth.uid()::text);
create policy pulse_audio_delete on storage.objects for delete to authenticated using(bucket_id='nexa-pulse-audio' and (storage.foldername(name))[1]=auth.uid()::text);
alter table public.pulse_league_entries add column audio_path text;
alter table public.pulse_league_entries drop constraint pulse_league_one_media;
alter table public.pulse_league_entries add constraint pulse_league_one_media check(num_nonnulls(image_path,video_path,audio_path)<=1);
alter table public.pulse_league_entries drop constraint pulse_league_entries_body_check;
alter table public.pulse_league_entries add constraint pulse_league_entries_body_check check(char_length(trim(body))<=1000 and (char_length(trim(body))>0 or image_path is not null or video_path is not null or audio_path is not null));
grant insert(audio_path) on public.pulse_league_entries to authenticated;
alter policy league_entries_write on public.pulse_league_entries with check(user_id=auth.uid() and exists(
 select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at and (e.kind<>'private' or (image_path is null and video_path is null and audio_path is null)))
 and (image_path is null or split_part(image_path,'/',1)=auth.uid()::text)
 and (video_path is null or split_part(video_path,'/',1)=auth.uid()::text)
 and (audio_path is null or split_part(audio_path,'/',1)=auth.uid()::text));
create or replace view public.pulse_league_scores with(security_invoker=true) as
select s.id,s.event_id,s.user_id,s.body,s.created_at,m.team,m.world_id,coalesce(t.votes,0) votes,
 coalesce(p.display_name,p.username,'مشارك') display_name,s.image_path,s.video_path,s.audio_path
from public.pulse_league_entries s join public.pulse_league_members m using(event_id,user_id)
left join pulse_internal.league_vote_totals() t on t.entry_id=s.id left join public.profiles p on p.id=s.user_id;
