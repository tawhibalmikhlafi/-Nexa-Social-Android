create table if not exists public.nexa_story_highlights(
 story_id uuid primary key references public.stories(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 title text not null check(char_length(title) between 1 and 40),
 created_at timestamptz not null default now()
);
alter table public.nexa_story_highlights enable row level security;
revoke all on public.nexa_story_highlights from public,anon,authenticated;
create or replace function public.nexa_profile_story_list(p_user uuid,p_archive boolean default false) returns jsonb
language sql stable security definer set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc),'[]'::jsonb) from (
 select s.id,s.text,s.created_at,s.expires_at,h.title,
 case when s.image_uri is null then null when s.image_uri like '%/story-media/%' then split_part(split_part(split_part(s.image_uri,'/story-media/',2),'?',1),'#',1) when s.image_uri not like 'http%' then s.image_uri else null end as media_path
 from public.stories s left join public.nexa_story_highlights h on h.story_id=s.id and h.user_id=s.author_id
 where s.author_id=p_user and auth.uid() is not null and nexa_content_guard.visible('STORY',s.id)
 and ((p_archive and p_user=auth.uid()) or (not p_archive and h.story_id is not null and public.nexa_can_view_story_author(p_user)))
 order by s.created_at desc limit 100
 ) x
$$;
revoke all on function public.nexa_profile_story_list(uuid,boolean) from public,anon;
grant execute on function public.nexa_profile_story_list(uuid,boolean) to authenticated;
create or replace function public.nexa_profile_story_highlight(p_story uuid,p_title text) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid();
begin
 if me is null or not exists(select 1 from public.stories s where s.id=p_story and s.author_id=me and nexa_content_guard.visible('STORY',s.id)) then return false; end if;
 if p_title is null then delete from public.nexa_story_highlights where story_id=p_story and user_id=me;return true; end if;
 if length(trim(p_title)) not between 1 and 40 then return false;end if;
 insert into public.nexa_story_highlights(story_id,user_id,title) values(p_story,me,trim(p_title))
 on conflict(story_id) do update set title=excluded.title where public.nexa_story_highlights.user_id=me;
 return found;
end $$;
revoke all on function public.nexa_profile_story_highlight(uuid,text) from public,anon;
grant execute on function public.nexa_profile_story_highlight(uuid,text) to authenticated;
create or replace function public.nexa_can_read_highlight_media(p_path text) returns boolean language sql stable security definer set search_path='' as $$
 select auth.uid() is not null and exists(select 1 from public.nexa_story_highlights h join public.stories s on s.id=h.story_id and s.author_id=h.user_id
 where public.nexa_can_view_story_author(s.author_id) and nexa_content_guard.visible('STORY',s.id)
 and split_part(p_path,'/',1)=s.author_id::text
 and (case when s.image_uri like '%/story-media/%' then split_part(split_part(split_part(s.image_uri,'/story-media/',2),'?',1),'#',1) else s.image_uri end)=p_path)
$$;
revoke all on function public.nexa_can_read_highlight_media(text) from public,anon;
grant execute on function public.nexa_can_read_highlight_media(text) to authenticated;
create policy nexa_highlight_media_read on storage.objects for select to authenticated using(bucket_id='story-media' and public.nexa_can_read_highlight_media(name));
