create or replace function public.nexa_mention_candidates(q text default '', lim integer default 30)
returns setof public.profiles language sql stable security definer set search_path='' as $$
 select p.* from public.profiles p left join public.user_privacy_settings s on s.user_id=p.id
 where auth.uid() is not null and p.id<>auth.uid() and p.account_status='ACTIVE'
 and coalesce(s.show_in_search,true) and public.nexa_can_view_profile(p.id) and public.nexa_can_mention(p.id)
 and (position(lower(coalesce(q,'')) in lower(p.username))>0 or position(lower(coalesce(q,'')) in lower(p.display_name))>0)
 order by case when p.username ilike coalesce(q,'')||'%' then 0 else 1 end,p.username
 limit greatest(1,least(coalesce(lim,30),50))
$$;
revoke all on function public.nexa_mention_candidates(text,integer) from public,anon;
grant execute on function public.nexa_mention_candidates(text,integer) to authenticated;
create or replace function public.pulse_send_friend_challenge(p_prompt uuid,p_friend uuid,p_message text)
returns text language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); new_id uuid;
begin
 if me is null then return 'AUTH_REQUIRED'; end if;
 if p_friend is null or p_friend=me or not exists(select 1 from private.pulse_mutual_friends_for_current_user() f where f.id=p_friend) or not public.nexa_can_view_profile(p_friend) then return 'NOT_MUTUAL'; end if;
 if not exists(select 1 from public.pulse_prompts where id=p_prompt and is_published and starts_at<=now() and ends_at>now()) then return 'PROMPT_CLOSED'; end if;
 insert into public.pulse_friend_challenges(prompt_id,challenger_id,challenged_user_id,message,status)
 values(p_prompt,me,p_friend,left(trim(coalesce(p_message,'')),240),'pending')
 on conflict (prompt_id,challenger_id,challenged_user_id) where status='pending' do nothing returning id into new_id;
 return case when new_id is null then 'ALREADY_PENDING' else 'SENT' end;
end $$;
revoke all on function public.pulse_send_friend_challenge(uuid,uuid,text) from public,anon;
grant execute on function public.pulse_send_friend_challenge(uuid,uuid,text) to authenticated;
create or replace function private.pulse_notify_friend_challenge() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if tg_op='INSERT' then
 insert into public.notifications(user_id,actor_id,type,preview) values(new.challenged_user_id,new.challenger_id,'system','تحداك صديق في نبض نيكسا' || case when new.message<>'' then ': '||left(new.message,100) else '' end);
 elsif old.status='pending' and new.status in ('accepted','declined') then
 insert into public.notifications(user_id,actor_id,type,preview) values(new.challenger_id,new.challenged_user_id,'system',case when new.status='accepted' then 'قبل صديقك تحدي نبض نيكسا' else 'رفض صديقك تحدي نبض نيكسا' end);
 end if;
 return new;
end $$;
revoke all on function private.pulse_notify_friend_challenge() from public,anon,authenticated;
drop trigger if exists pulse_friend_challenge_notification on public.pulse_friend_challenges;
create trigger pulse_friend_challenge_notification after insert or update of status on public.pulse_friend_challenges for each row execute function private.pulse_notify_friend_challenge();

