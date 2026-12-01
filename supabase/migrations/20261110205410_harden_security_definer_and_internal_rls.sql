
-- Harden all currently exposed SECURITY DEFINER functions.
DO $$
DECLARE f record;
BEGIN
  FOR f IN
    SELECT p.oid, p.prorettype
    FROM pg_proc p
    JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = 'public'
      AND p.prosecdef
      AND has_function_privilege('anon', p.oid, 'EXECUTE')
  LOOP
    EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM PUBLIC, anon', f.oid::regprocedure);
    IF f.prorettype IN ('trigger'::regtype, 'event_trigger'::regtype) THEN
      EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM authenticated', f.oid::regprocedure);
    END IF;
  END LOOP;
END $$;

-- Keep only the intentionally public, read-only registration switch available to anon.
GRANT EXECUTE ON FUNCTION public.nexa_signup_allowed() TO anon;

-- Harden search_path on exposed-schema SECURITY DEFINER functions.
DO $$
DECLARE f record;
BEGIN
  FOR f IN
    SELECT p.oid
    FROM pg_proc p
    JOIN pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = 'public'
      AND p.prosecdef
      AND NOT coalesce(p.proconfig::text, '') LIKE '%search_path=""%'
      AND NOT coalesce(p.proconfig::text, '') LIKE '%search_path=pg_catalog%'
  LOOP
    EXECUTE format('ALTER FUNCTION %s SET search_path = public, pg_temp', f.oid::regprocedure);
  END LOOP;
END $$;

-- Group authorization helpers must only answer for the caller, never an arbitrary user id.
CREATE OR REPLACE FUNCTION public.nexa_is_group_admin(p_group_id uuid, p_uid uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
  SELECT auth.uid() IS NOT NULL
     AND p_uid = auth.uid()
     AND EXISTS (
       SELECT 1
       FROM public.group_members m
       WHERE m.group_id = p_group_id
         AND m.user_id = auth.uid()
         AND m.status = 'active'
         AND m.role IN ('owner', 'admin')
     );
$function$;

CREATE OR REPLACE FUNCTION public.nexa_is_group_member(p_group_id uuid, p_uid uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $function$
  SELECT auth.uid() IS NOT NULL
     AND p_uid = auth.uid()
     AND EXISTS (
       SELECT 1
       FROM public.group_members m
       WHERE m.group_id = p_group_id
         AND m.user_id = auth.uid()
         AND m.status = 'active'
     );
$function$;

-- Group policies using caller-bound helpers are authenticated-only.
DO $$
DECLARE p record;
BEGIN
  FOR p IN
    SELECT schemaname, tablename, policyname
    FROM pg_policies
    WHERE schemaname = 'public'
      AND 'public' = ANY(roles)
      AND (coalesce(qual, '') || ' ' || coalesce(with_check, '')) ~* 'nexa_is_group_(admin|member)'
  LOOP
    EXECUTE format('ALTER POLICY %I ON %I.%I TO authenticated',
                   p.policyname, p.schemaname, p.tablename);
  END LOOP;
END $$;

-- Preserve anonymous discovery of public groups without invoking membership helpers.
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies
    WHERE schemaname = 'public' AND tablename = 'groups'
      AND policyname = 'groups_public_anon_select'
  ) THEN
    CREATE POLICY groups_public_anon_select
      ON public.groups FOR SELECT TO anon
      USING (privacy = 'public');
  END IF;
END $$;

-- These internal/admin tables intentionally remain inaccessible through client roles.
DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
    'nexa_admin_roles',
    'nexa_owner_ads',
    'nexa_owner_audit_events',
    'nexa_owner_content_deletion_log',
    'nexa_owner_report_audit',
    'nexa_user_moderation_log',
    'pulse_prompt_bank'
  ]
  LOOP
    IF NOT EXISTS (
      SELECT 1 FROM pg_policies
      WHERE schemaname = 'public' AND tablename = t
        AND policyname = 'nexa_internal_deny_api_access'
    ) THEN
      EXECUTE format(
        'CREATE POLICY nexa_internal_deny_api_access ON public.%I AS RESTRICTIVE FOR ALL TO anon, authenticated USING (false) WITH CHECK (false)',
        t
      );
    END IF;
  END LOOP;
END $$;

-- Prevent future functions from inheriting broad PUBLIC execution by default.
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public
  REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC, anon;

