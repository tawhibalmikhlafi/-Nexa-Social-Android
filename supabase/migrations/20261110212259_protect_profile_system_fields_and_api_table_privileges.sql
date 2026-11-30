
create or replace function public.nexa_protect_profile_admin_fields()
returns trigger
language plpgsql
security definer
set search_path = 'public', 'pg_temp'
as $function$
begin
  if auth.uid() = old.id and not public.nexa_is_owner() then
    -- Fields that must only be changed by trusted server/owner workflows.
    new.id := old.id;
    new.created_at := old.created_at;
    new.followers_count := old.followers_count;
    new.following_count := old.following_count;
    new.account_status := old.account_status;
    new.account_origin := old.account_origin;
    new.email_verification := old.email_verification;
    new.is_verified := old.is_verified;
    new.verified_label := old.verified_label;
    new.restriction_expires_at := old.restriction_expires_at;
  end if;
  return new;
end;
$function$;

-- Anonymous clients may read rows allowed by RLS, but must not write directly.
revoke insert, update, delete, truncate, references, trigger
on all tables in schema public from anon;

-- API clients do not need schema-level table-management privileges.
revoke truncate, references, trigger
on all tables in schema public from authenticated;

-- Apply the same safe defaults to tables created later by this migration owner.
alter default privileges in schema public
revoke insert, update, delete, truncate, references, trigger on tables from anon;

alter default privileges in schema public
revoke truncate, references, trigger on tables from authenticated;

