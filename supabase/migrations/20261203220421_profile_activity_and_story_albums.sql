create or replace function public.nexa_profile_activity(p_kind text default 'ALL',p_offset integer default 0) returns jsonb
language sql stable security invoker set search_path='' as $$
select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.kind,x.id),'[]'::jsonb) from (
 select 'POST'::text kind,id,id as post_id,left(text,200) as preview,created_at from public.posts where author_id=auth.uid() and archived_at is null
 union all
 select 'COMMENT',id,post_id,left(text,200),created_at from public.comments where author_id=auth.uid()
 union all
 select 'REACTION',l.post_id,l.post_id,coalesce(l.emoji,'❤️')||' '||left(p.text,160),l.created_at from public.post_likes l join public.posts p on p.id=l.post_id where l.user_id=auth.uid()
 union all
 select 'SAVE',s.post_id,s.post_id,left(p.text,200),s.created_at from public.post_saves s join public.posts p on p.id=s.post_id where s.user_id=auth.uid()
 ) x where auth.uid() is not null and (p_kind='ALL' or x.kind=p_kind)
$$;
-- Limit each returned page without materializing all events in the client.
create or replace function public.nexa_profile_activity(p_kind text default 'ALL',p_offset integer default 0) returns jsonb
language sql stable security invoker set search_path='' as $$
 select coalesce(jsonb_agg(to_jsonb(x) order by x.created_at desc,x.kind,x.id),'[]'::jsonb) from (
 select * from (
 select 'POST'::text kind,id,id as post_id,left(text,200) as preview,created_at from public.posts where author_id=auth.uid() and archived_at is null
 union all select 'COMMENT',id,post_id,left(text,200),created_at from public.comments where author_id=auth.uid()
 union all select 'REACTION',l.post_id,l.post_id,coalesce(l.emoji,'❤️')||' '||left(p.text,160),l.created_at from public.post_likes l join public.posts p on p.id=l.post_id where l.user_id=auth.uid()
 union all select 'SAVE',s.post_id,s.post_id,left(p.text,200),s.created_at from public.post_saves s join public.posts p on p.id=s.post_id where s.user_id=auth.uid()
 ) all_rows where auth.uid() is not null and (p_kind='ALL' or kind=p_kind)
 order by created_at desc,kind,id limit 30 offset greatest(0,least(coalesce(p_offset,0),10000))
 ) x
$$;
revoke all on function public.nexa_profile_activity(text,integer) from public,anon;
grant execute on function public.nexa_profile_activity(text,integer) to authenticated;
create or replace function public.nexa_profile_remove_activity(p_kind text,p_id uuid) returns boolean
language plpgsql security invoker set search_path='' as $$
begin
 if auth.uid() is null then return false;end if;
 if p_kind='COMMENT' then delete from public.comments where id=p_id and author_id=auth.uid();
 elsif p_kind='REACTION' then delete from public.post_likes where post_id=p_id and user_id=auth.uid();
 elsif p_kind='SAVE' then delete from public.post_saves where post_id=p_id and user_id=auth.uid();
 else return false;end if;
 return found;
end $$;
revoke all on function public.nexa_profile_remove_activity(text,uuid) from public,anon;
grant execute on function public.nexa_profile_remove_activity(text,uuid) to authenticated;
create or replace function public.nexa_profile_rename_album(p_old text,p_new text) returns boolean
language plpgsql security definer set search_path='' as $$
begin
 if auth.uid() is null or length(trim(coalesce(p_new,''))) not between 1 and 40 then return false;end if;
 update public.nexa_story_highlights set title=trim(p_new) where user_id=auth.uid() and title=p_old;
 return found;
end $$;
revoke all on function public.nexa_profile_rename_album(text,text) from public,anon;
grant execute on function public.nexa_profile_rename_album(text,text) to authenticated;
