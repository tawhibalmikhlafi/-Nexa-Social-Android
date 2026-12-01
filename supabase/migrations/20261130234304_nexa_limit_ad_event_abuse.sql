CREATE TABLE public.nexa_ad_event_limits (ad_id uuid NOT NULL REFERENCES public.nexa_owner_ads(id) ON DELETE CASCADE, user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE, window_start timestamptz NOT NULL, impressions integer NOT NULL DEFAULT 0, clicks integer NOT NULL DEFAULT 0, PRIMARY KEY(ad_id,user_id,window_start));
ALTER TABLE public.nexa_ad_event_limits ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.nexa_ad_event_limits FROM PUBLIC,anon,authenticated;
CREATE INDEX nexa_ad_event_limits_user_idx ON public.nexa_ad_event_limits(user_id);
CREATE OR REPLACE FUNCTION public.nexa_owner_record_ad_event(p_ad_id uuid,p_event text) RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO 'public','pg_temp' AS $function$
DECLARE v_uid uuid:=auth.uid(); v_limit integer; v_window timestamptz:=date_trunc('hour',now()); v_count integer;
BEGIN
 IF v_uid IS NULL OR p_event IS NULL OR p_event NOT IN ('IMPRESSION','CLICK') THEN RETURN false; END IF;
 SELECT greatest(1,least(coalesce(frequency_per_session,1),10)) INTO v_limit FROM public.nexa_owner_ads WHERE id=p_ad_id AND is_enabled AND starts_at<=now() AND ends_at>now() FOR UPDATE;
 IF NOT FOUND THEN RETURN false; END IF;
 INSERT INTO public.nexa_ad_event_limits(ad_id,user_id,window_start) VALUES(p_ad_id,v_uid,v_window) ON CONFLICT DO NOTHING;
 IF p_event='IMPRESSION' THEN
 UPDATE public.nexa_ad_event_limits SET impressions=impressions+1 WHERE ad_id=p_ad_id AND user_id=v_uid AND window_start=v_window AND impressions<v_limit RETURNING impressions INTO v_count;
 ELSE
 UPDATE public.nexa_ad_event_limits SET clicks=clicks+1 WHERE ad_id=p_ad_id AND user_id=v_uid AND window_start=v_window AND clicks<impressions RETURNING clicks INTO v_count;
 END IF;
 IF NOT FOUND THEN RETURN false; END IF;
 UPDATE public.nexa_owner_ads SET impressions=impressions+CASE WHEN p_event='IMPRESSION' THEN 1 ELSE 0 END,clicks=clicks+CASE WHEN p_event='CLICK' THEN 1 ELSE 0 END WHERE id=p_ad_id;
 RETURN true;
END $function$;
REVOKE EXECUTE ON FUNCTION public.nexa_owner_record_ad_event(uuid,text) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.nexa_owner_record_ad_event(uuid,text) TO authenticated;
