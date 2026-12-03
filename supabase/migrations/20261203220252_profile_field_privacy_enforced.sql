
create table if not exists private.nexa_profile_field_privacy(
 user_id uuid not null references public.profiles(id) on delete cascade,
 field text not null check(field in ('bio','city','website','place_of_origin','current_residence','birth_date','skills','hobbies')),
 audience text not null check(audience in ('PUBLIC','FOLLOWERS','ONLY_ME')),
 value jsonb,
 primary key(user_id,field)
);
alter table private.nexa_profile_field_privacy enable row level security;
revoke all on private.nexa_profile_field_privacy from public,anon,authenticated;
create or replace function private.nexa_mask_profile_fields() returns trigger
language plpgsql security definer set search_path='' as $$
declare r record; incoming jsonb; prev jsonb; mask jsonb;
begin
 for r in select field,audience from private.nexa_profile_field_privacy where user_id=new.id and audience<>'PUBLIC' loop
  incoming:=to_jsonb(new)->r.field;
  prev:=to_jsonb(old)->r.field;
  mask:=case when r.field='bio' then '""'::jsonb when r.field in ('skills','hobbies') then '[]'::jsonb else 'null'::jsonb end;
  if incoming is distinct from prev and incoming is distinct from mask then
   update private.nexa_profile_field_privacy set value=incoming where user_id=new.id and field=r.field;
  end if;
  new:=jsonb_populate_record(new,jsonb_build_object(r.field,mask));
 end loop;
 return new;
end $$;
revoke all on function private.nexa_mask_profile_fields() from public,anon,authenticated;
drop trigger if exists nexa_mask_profile_fields on public.profiles;
create trigger nexa_mask_profile_fields before update on public.profiles for each row execute function private.nexa_mask_profile_fields();
create or replace function public.nexa_profile_personal_fields(p_user uuid,p_preview text default null) returns jsonb
language plpgsql stable security definer set search_path='' as $$
declare me uuid:=auth.uid(); base jsonb; r record; result jsonb:='{}'; k text; a text; v jsonb; own boolean; follower boolean; visible boolean;
begin
 if me is null or p_user is null then return null; end if;
 if p_preview is not null and (me<>p_user or p_preview not in ('PUBLIC','FOLLOWERS')) then return null; end if;
 own:=me=p_user and p_preview is null;
 follower:=case when p_preview is not null then p_preview='FOLLOWERS' else exists(select 1 from public.follows where follower_id=me and following_id=p_user) end;
 visible:=own or (case when p_preview is not null then follower or not coalesce((select coalesce(s.is_private_account,p.is_private_account,false) from public.profiles p left join public.user_privacy_settings s on s.user_id=p.id where p.id=p_user),true) else public.nexa_can_view_profile(p_user) end);
 select to_jsonb(p) into base from public.profiles p where id=p_user;
 if base is null then return null;end if;
 foreach k in array array['bio','city','website','place_of_origin','current_residence','birth_date','skills','hobbies'] loop
  select audience,value into a,v from private.nexa_profile_field_privacy where user_id=p_user and field=k;
  if not found then a:='PUBLIC';v:=base->k;elsif a='PUBLIC' then v:=base->k;end if;
  if visible and (own or a='PUBLIC' or (a='FOLLOWERS' and follower)) then result:=result||jsonb_build_object(k,v);end if;
  if own then result:=result||jsonb_build_object(k||'_audience',a);end if;
 end loop;
 return result;
end $$;
revoke all on function public.nexa_profile_personal_fields(uuid,text) from public,anon;
grant execute on function public.nexa_profile_personal_fields(uuid,text) to authenticated;
create or replace function public.nexa_profile_set_field_audiences(p_settings jsonb) returns boolean
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); base public.profiles; k text; a text; old_a text; v jsonb; patch jsonb:='{}'; mask jsonb;
begin
 if me is null or jsonb_typeof(p_settings)<>'object' then return false;end if;
 select * into base from public.profiles where id=me for update;
 if not found then return false;end if;
 for k,a in select key,value from jsonb_each_text(p_settings) loop
  if k not in ('bio','city','website','place_of_origin','current_residence','birth_date','skills','hobbies') or a not in ('PUBLIC','FOLLOWERS','ONLY_ME') then return false;end if;
 end loop;
 for k,a in select key,value from jsonb_each_text(p_settings) loop
  select audience,value into old_a,v from private.nexa_profile_field_privacy where user_id=me and field=k;
  if not found or old_a='PUBLIC' then v:=to_jsonb(base)->k;end if;
  insert into private.nexa_profile_field_privacy(user_id,field,audience,value) values(me,k,a,v) on conflict(user_id,field) do update set audience=excluded.audience,value=excluded.value;
  mask:=case when k='bio' then '""'::jsonb when k in ('skills','hobbies') then '[]'::jsonb else 'null'::jsonb end;
  patch:=patch||jsonb_build_object(k,case when a='PUBLIC' then coalesce(v,mask) else mask end);
 end loop;
 base:=jsonb_populate_record(base,patch);
 update public.profiles set bio=base.bio,city=base.city,website=base.website,place_of_origin=base.place_of_origin,current_residence=base.current_residence,birth_date=base.birth_date,skills=base.skills,hobbies=base.hobbies where id=me;
 return true;
end $$;
revoke all on function public.nexa_profile_set_field_audiences(jsonb) from public,anon;
grant execute on function public.nexa_profile_set_field_audiences(jsonb) to authenticated;
create or replace function public.nexa_profile_update_details(p_values jsonb) returns boolean
language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); base public.profiles; k text; v jsonb;
begin
 if me is null or jsonb_typeof(p_values)<>'object' then return false;end if;
 select * into base from public.profiles where id=me for update;
 if not found then return false;end if;
 if coalesce(length(trim(p_values->>'display_name')),0) not between 1 and 100 then return false;end if;
 if length(coalesce(p_values->>'bio',''))>2000 or length(coalesce(p_values->>'website',''))>2048 then return false;end if;
 if nullif(p_values->>'birth_date','') is not null and (p_values->>'birth_date')::date>current_date then return false;end if;
 for k,v in select key,value from jsonb_each(p_values) where key in ('bio','city','website','place_of_origin','current_residence','birth_date','skills','hobbies') loop
  update private.nexa_profile_field_privacy set value=v where user_id=me and field=k and audience<>'PUBLIC';
 end loop;
 base:=jsonb_populate_record(base,p_values);
 update public.profiles set display_name=base.display_name,bio=base.bio,avatar_url=base.avatar_url,cover_url=base.cover_url,city=base.city,website=base.website,place_of_origin=base.place_of_origin,current_residence=base.current_residence,birth_date=base.birth_date,skills=base.skills,hobbies=base.hobbies where id=me;
 return true;
end $$;
revoke all on function public.nexa_profile_update_details(jsonb) from public,anon;
grant execute on function public.nexa_profile_update_details(jsonb) to authenticated;

