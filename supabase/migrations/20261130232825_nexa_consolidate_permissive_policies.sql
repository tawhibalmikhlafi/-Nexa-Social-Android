SET LOCAL lock_timeout = '5s';
DROP POLICY "content_reports_select_group_admins" ON public."content_reports";
DROP POLICY "content_reports_select_own" ON public."content_reports";
DROP POLICY "nexa_reports_owner_read" ON public."content_reports";
CREATE POLICY "nexa_combined_select" ON public."content_reports" FOR SELECT TO authenticated USING ((((group_id IS NOT NULL) AND nexa_is_group_admin(group_id, ( SELECT auth.uid() AS uid)))) OR ((reporter_id = ( SELECT auth.uid() AS uid))) OR (nexa_is_owner()));
DROP POLICY "content_reports_update_group_admins" ON public."content_reports";
DROP POLICY "nexa_reports_owner_update" ON public."content_reports";
CREATE POLICY "nexa_combined_update" ON public."content_reports" FOR UPDATE TO authenticated USING ((((group_id IS NOT NULL) AND nexa_is_group_admin(group_id, ( SELECT auth.uid() AS uid)))) OR (nexa_is_owner())) WITH CHECK ((((group_id IS NOT NULL) AND nexa_is_group_admin(group_id, ( SELECT auth.uid() AS uid)) AND (reviewed_by = ( SELECT auth.uid() AS uid)))) OR (nexa_is_owner()));
DROP POLICY "nexa_follows_delete" ON public."follows";
DROP POLICY "nexa_follows_delete_own_followers" ON public."follows";
CREATE POLICY "nexa_combined_delete" ON public."follows" FOR DELETE TO authenticated USING (((follower_id = ( SELECT auth.uid() AS uid))) OR ((following_id = ( SELECT auth.uid() AS uid))));
DROP POLICY "gpc_update_admin" ON public."group_post_comments";
DROP POLICY "gpc_update_own" ON public."group_post_comments";
CREATE POLICY "nexa_combined_update" ON public."group_post_comments" FOR UPDATE TO public USING ((current_user = 'authenticated' AND ((EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND nexa_is_group_admin(gp.group_id, ( SELECT auth.uid() AS uid))))))) OR (((( SELECT auth.uid() AS uid) = author_id)))) WITH CHECK ((current_user = 'authenticated' AND ((EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND nexa_is_group_admin(gp.group_id, ( SELECT auth.uid() AS uid))))))) OR (((( SELECT auth.uid() AS uid) = author_id))));
DROP POLICY "group_posts_update_admin" ON public."group_posts";
DROP POLICY "group_posts_update_own" ON public."group_posts";
CREATE POLICY "nexa_combined_update" ON public."group_posts" FOR UPDATE TO public USING ((current_user = 'authenticated' AND (nexa_is_group_admin(group_id, ( SELECT auth.uid() AS uid)))) OR ((((( SELECT auth.uid() AS uid) = author_id) AND (NOT is_deleted))))) WITH CHECK ((current_user = 'authenticated' AND (nexa_is_group_admin(group_id, ( SELECT auth.uid() AS uid)))) OR (((( SELECT auth.uid() AS uid) = author_id))));
DROP POLICY "nexa_credentials_owner_write" ON public."nexa_profile_credentials";
CREATE POLICY "nexa_credentials_owner_write_insert" ON public."nexa_profile_credentials" FOR INSERT TO authenticated WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_credentials_owner_write_update" ON public."nexa_profile_credentials" FOR UPDATE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid))) WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_credentials_owner_write_delete" ON public."nexa_profile_credentials" FOR DELETE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid)));
DROP POLICY "nexa_favorites_owner_write" ON public."nexa_profile_favorites";
CREATE POLICY "nexa_favorites_owner_write_insert" ON public."nexa_profile_favorites" FOR INSERT TO authenticated WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_favorites_owner_write_update" ON public."nexa_profile_favorites" FOR UPDATE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid))) WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_favorites_owner_write_delete" ON public."nexa_profile_favorites" FOR DELETE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid)));
DROP POLICY "nexa_languages_owner_write" ON public."nexa_profile_languages";
CREATE POLICY "nexa_languages_owner_write_insert" ON public."nexa_profile_languages" FOR INSERT TO authenticated WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_languages_owner_write_update" ON public."nexa_profile_languages" FOR UPDATE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid))) WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_languages_owner_write_delete" ON public."nexa_profile_languages" FOR DELETE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid)));
DROP POLICY "nexa_status_owner_write" ON public."nexa_profile_status";
CREATE POLICY "nexa_status_owner_write_insert" ON public."nexa_profile_status" FOR INSERT TO authenticated WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_status_owner_write_update" ON public."nexa_profile_status" FOR UPDATE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid))) WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_status_owner_write_delete" ON public."nexa_profile_status" FOR DELETE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid)));
DROP POLICY "nexa_timeline_owner_write" ON public."nexa_profile_timeline";
CREATE POLICY "nexa_timeline_owner_write_insert" ON public."nexa_profile_timeline" FOR INSERT TO authenticated WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_timeline_owner_write_update" ON public."nexa_profile_timeline" FOR UPDATE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid))) WITH CHECK ((user_id = ( SELECT auth.uid() AS uid)));
CREATE POLICY "nexa_timeline_owner_write_delete" ON public."nexa_profile_timeline" FOR DELETE TO authenticated USING ((user_id = ( SELECT auth.uid() AS uid)));
