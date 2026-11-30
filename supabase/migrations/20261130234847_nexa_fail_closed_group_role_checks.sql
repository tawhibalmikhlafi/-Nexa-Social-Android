CREATE OR REPLACE FUNCTION public.update_group_details(p_group_id uuid, p_name text DEFAULT NULL::text, p_description text DEFAULT NULL::text, p_rules text DEFAULT NULL::text, p_category text DEFAULT NULL::text, p_privacy text DEFAULT NULL::text, p_avatar_url text DEFAULT NULL::text, p_cover_url text DEFAULT NULL::text, p_allow_member_posts boolean DEFAULT NULL::boolean, p_allow_member_invites boolean DEFAULT NULL::boolean, p_require_join_approval boolean DEFAULT NULL::boolean)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_role text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    select role into v_role from public.group_members
        where group_id = p_group_id and user_id = v_uid and status = 'active';
    if v_role is null or v_role not in ('owner', 'admin') then raise exception 'NOT_AUTHORIZED'; end if;
    if p_name is not null and (char_length(trim(p_name)) < 2 or char_length(trim(p_name)) > 100) then
        raise exception 'INVALID_NAME';
    end if;
    if p_privacy is not null and p_privacy not in ('public', 'private') then
        raise exception 'INVALID_PRIVACY';
    end if;
    update public.groups set
        name = coalesce(nullif(trim(p_name), ''), name),
        description = coalesce(p_description, description),
        rules = coalesce(p_rules, rules),
        category = coalesce(p_category, category),
        privacy = coalesce(p_privacy, privacy),
        avatar_url = coalesce(p_avatar_url, avatar_url),
        cover_url = coalesce(p_cover_url, cover_url),
        allow_member_posts = coalesce(p_allow_member_posts, allow_member_posts),
        allow_member_invites = coalesce(p_allow_member_invites, allow_member_invites),
        require_join_approval = coalesce(p_require_join_approval, require_join_approval),
        updated_at = now()
    where id = p_group_id;
    insert into public.group_moderation_log (group_id, actor_id, action)
    values (p_group_id, v_uid, 'update_details');
end;
$function$
;
CREATE OR REPLACE FUNCTION public.approve_join_request(p_request_id uuid, p_approve boolean)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_gid uuid;
    v_requester uuid;
    v_role text;
    v_member_status text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    select group_id, user_id into v_gid, v_requester
        from public.group_join_requests
        where id = p_request_id and status = 'pending';
    if v_gid is null then raise exception 'REQUEST_NOT_FOUND'; end if;

    select role into v_role from public.group_members
        where group_id = v_gid and user_id = v_uid and status = 'active';
    if v_role is null or v_role not in ('owner', 'admin') then raise exception 'NOT_AUTHORIZED'; end if;

    update public.group_join_requests
        set status = case when p_approve then 'approved' else 'rejected' end,
            reviewed_by = v_uid,
            reviewed_at = now()
        where id = p_request_id;

    if p_approve then
        select status into v_member_status from public.group_members
            where group_id = v_gid and user_id = v_requester;
        if v_member_status = 'banned' then raise exception 'BANNED'; end if;
        insert into public.group_members (group_id, user_id, role, status)
        values (v_gid, v_requester, 'member', 'active')
        on conflict (group_id, user_id) do update set status = 'active';
        insert into public.group_moderation_log (group_id, actor_id, target_user_id, action)
        values (v_gid, v_uid, v_requester, 'approve_join');
    else
        insert into public.group_moderation_log (group_id, actor_id, target_user_id, action)
        values (v_gid, v_uid, v_requester, 'reject_join');
    end if;
end;
$function$
;
CREATE OR REPLACE FUNCTION public.remove_member(p_group_id uuid, p_user_id uuid, p_ban boolean DEFAULT false)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_my_role text;
    v_target_role text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    select role into v_my_role from public.group_members
        where group_id = p_group_id and user_id = v_uid and status = 'active';
    select role into v_target_role from public.group_members
        where group_id = p_group_id and user_id = p_user_id;
    if v_target_role = 'owner' then raise exception 'CANNOT_REMOVE_OWNER'; end if;
    if v_my_role is null or v_my_role not in ('owner', 'admin') then raise exception 'NOT_AUTHORIZED'; end if;
    if v_my_role = 'admin' and v_target_role = 'admin' then raise exception 'NOT_AUTHORIZED'; end if;
    if v_target_role is null then raise exception 'MEMBER_NOT_FOUND'; end if;

    if p_ban then
        update public.group_members set status = 'banned'
            where group_id = p_group_id and user_id = p_user_id;
    else
        delete from public.group_members
            where group_id = p_group_id and user_id = p_user_id;
    end if;
    insert into public.group_moderation_log (group_id, actor_id, target_user_id, action)
    values (p_group_id, v_uid, p_user_id, case when p_ban then 'ban' else 'remove' end);
end;
$function$
;
CREATE OR REPLACE FUNCTION public.unban_member(p_group_id uuid, p_user_id uuid)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_my_role text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    select role into v_my_role from public.group_members
        where group_id = p_group_id and user_id = v_uid and status = 'active';
    if v_my_role is null or v_my_role not in ('owner', 'admin') then raise exception 'NOT_AUTHORIZED'; end if;
    delete from public.group_members
        where group_id = p_group_id and user_id = p_user_id and status = 'banned';
    insert into public.group_moderation_log (group_id, actor_id, target_user_id, action)
    values (p_group_id, v_uid, p_user_id, 'unban');
end;
$function$
;
CREATE OR REPLACE FUNCTION public.set_group_archived(p_group_id uuid, p_archived boolean)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
declare
    v_uid uuid := auth.uid();
    v_role text;
begin
    if v_uid is null then raise exception 'NOT_AUTHENTICATED'; end if;
    select role into v_role from public.group_members
        where group_id = p_group_id and user_id = v_uid and status = 'active';
    if v_role is null or v_role not in ('owner', 'admin') then raise exception 'NOT_AUTHORIZED'; end if;

    update public.groups
        set is_archived = p_archived,
            updated_at = now()
        where id = p_group_id;

    insert into public.group_moderation_log (group_id, actor_id, action, metadata)
    values (
        p_group_id,
        v_uid,
        case when p_archived then 'archive' else 'unarchive' end,
        jsonb_build_object('is_archived', p_archived)
    );
end;
$function$
;
