CREATE OR REPLACE FUNCTION public.invite_to_group(p_group_id uuid, p_invitee_id uuid)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_allowed boolean;
    v_invitee_status text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    if not exists (select 1 from public.groups where id = p_group_id) then
        raise exception 'GROUP_NOT_FOUND';
    end if;
    if not public.nexa_is_group_member(p_group_id, v_uid) then
        raise exception 'NOT_AUTHORIZED';
    end if;
    if not public.nexa_is_group_admin(p_group_id,v_uid) and not exists (select 1 from public.groups where id=p_group_id and allow_member_invites is true) then
        raise exception 'NOT_AUTHORIZED';
    end if;
    if not exists (select 1 from public.profiles where id = p_invitee_id) then
        raise exception 'USER_NOT_FOUND';
    end if;

    select status into v_invitee_status from public.group_members
    where group_id = p_group_id and user_id = p_invitee_id;
    if v_invitee_status = 'active' then raise exception 'ALREADY_MEMBER'; end if;
    if v_invitee_status = 'banned' then raise exception 'BANNED'; end if;

    select public.nexa_audience_allows(
        coalesce((select s.group_invites_from from public.user_privacy_settings s where s.user_id = p_invitee_id), 'everyone'),
        p_invitee_id
    ) into v_allowed;
    if v_allowed is null then v_allowed := true; end if;
    if not v_allowed then raise exception 'INVITES_DISABLED'; end if;

    insert into public.group_invites (group_id, inviter_id, invitee_id, status)
    values (p_group_id, v_uid, p_invitee_id, 'pending')
    on conflict (group_id, invitee_id) do update
    set inviter_id = excluded.inviter_id, status = 'pending', created_at = now();
end;
$function$
;
CREATE OR REPLACE FUNCTION public.join_group(p_group_id uuid)
 RETURNS text
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
begin
 return public.request_join_group(p_group_id,NULL::text);
end;
$function$

