SET LOCAL lock_timeout = '5s';
ALTER POLICY "nexa_blocks_delete" ON public."blocks" USING ((blocker_id = (SELECT auth.uid())));
ALTER POLICY "nexa_blocks_insert" ON public."blocks" WITH CHECK ((blocker_id = (SELECT auth.uid())));
ALTER POLICY "nexa_blocks_select" ON public."blocks" USING ((blocker_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_comments_delete" ON public."clip_comments" USING ((author_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_comments_insert" ON public."clip_comments" WITH CHECK ((author_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_comments_update" ON public."clip_comments" USING ((author_id = (SELECT auth.uid()))) WITH CHECK ((author_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_likes_delete" ON public."clip_likes" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_likes_insert" ON public."clip_likes" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_saves_delete" ON public."clip_saves" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_saves_insert" ON public."clip_saves" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_saves_read" ON public."clip_saves" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_views_insert" ON public."clip_views" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clip_views_select" ON public."clip_views" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_clips_delete" ON public."clips" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('reels_enabled'::text)));
ALTER POLICY "nexa_clips_insert" ON public."clips" WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('reels_enabled'::text)));
ALTER POLICY "nexa_clips_update" ON public."clips" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('reels_enabled'::text))) WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('reels_enabled'::text)));
ALTER POLICY "nexa_comment_likes_delete" ON public."comment_likes" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_comment_likes_insert" ON public."comment_likes" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM comments c
  WHERE ((c.id = comment_likes.comment_id) AND nexa_can_view_post(c.post_id) AND nexa_can_react_to(c.post_id))))));
ALTER POLICY "nexa_comment_likes_update" ON public."comment_likes" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_comments_delete" ON public."comments" USING ((nexa_can_use_feature('comments_enabled'::text) AND ((author_id = (SELECT auth.uid())) OR (EXISTS ( SELECT 1
   FROM posts p
  WHERE ((p.id = comments.post_id) AND (p.author_id = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_comments_insert" ON public."comments" WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('comments_enabled'::text) AND nexa_can_view_post(post_id) AND nexa_can_comment_on_post(post_id)));
ALTER POLICY "nexa_comments_update" ON public."comments" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('comments_enabled'::text))) WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('comments_enabled'::text)));
ALTER POLICY "nexa_conversations_insert" ON public."conversations" WITH CHECK ((((user_a = (SELECT auth.uid())) OR (user_b = (SELECT auth.uid()))) AND nexa_can_message(
CASE
    WHEN (user_a = (SELECT auth.uid())) THEN user_b
    ELSE user_a
END)));
ALTER POLICY "nexa_conversations_select" ON public."conversations" USING (((user_a = (SELECT auth.uid())) OR (user_b = (SELECT auth.uid()))));
ALTER POLICY "nexa_device_tokens_delete" ON public."device_tokens" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_device_tokens_insert" ON public."device_tokens" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_device_tokens_select" ON public."device_tokens" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_device_tokens_update" ON public."device_tokens" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_follow_requests_insert" ON public."follow_requests" WITH CHECK (((requester_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM profiles p
  WHERE (p.id = follow_requests.target_id))) AND COALESCE(( SELECT s.is_private_account
   FROM user_privacy_settings s
  WHERE (s.user_id = follow_requests.target_id)), false)));
ALTER POLICY "nexa_follow_requests_select" ON public."follow_requests" USING (((requester_id = (SELECT auth.uid())) OR (target_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_follows_delete" ON public."follows" USING ((follower_id = (SELECT auth.uid())));
ALTER POLICY "invites_select" ON public."group_invites" USING (((inviter_id = (SELECT auth.uid())) OR (invitee_id = (SELECT auth.uid()))));
ALTER POLICY "join_req_insert_self" ON public."group_join_requests" WITH CHECK (((user_id = (SELECT auth.uid())) AND (status = 'pending'::text)));
ALTER POLICY "join_req_select_own_or_admin" ON public."group_join_requests" USING (((user_id = (SELECT auth.uid())) OR nexa_is_group_admin(group_id, (SELECT auth.uid()))));
ALTER POLICY "join_req_update_admin" ON public."group_join_requests" USING (nexa_is_group_admin(group_id, (SELECT auth.uid()))) WITH CHECK ((nexa_is_group_admin(group_id, (SELECT auth.uid())) AND (status = ANY (ARRAY['pending'::text, 'approved'::text, 'rejected'::text]))));
ALTER POLICY "members_select" ON public."group_members" USING (((user_id = (SELECT auth.uid())) OR nexa_is_group_admin(group_id, (SELECT auth.uid())) OR ((status = 'active'::text) AND nexa_is_group_member(group_id, (SELECT auth.uid())))));
ALTER POLICY "gml_select_admins" ON public."group_moderation_log" USING (nexa_is_group_admin(group_id, (SELECT auth.uid())));
ALTER POLICY "gpc_insert_members" ON public."group_post_comments" WITH CHECK ((((SELECT auth.uid()) = author_id) AND (EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND (NOT gp.is_deleted) AND nexa_is_group_member(gp.group_id, (SELECT auth.uid())))))));
ALTER POLICY "gpc_select_members" ON public."group_post_comments" USING (((NOT is_deleted) AND (EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND (NOT gp.is_deleted) AND nexa_is_group_member(gp.group_id, (SELECT auth.uid())))))));
ALTER POLICY "gpc_update_admin" ON public."group_post_comments" USING ((EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND nexa_is_group_admin(gp.group_id, (SELECT auth.uid())))))) WITH CHECK ((EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_comments.post_id) AND nexa_is_group_admin(gp.group_id, (SELECT auth.uid()))))));
ALTER POLICY "gpc_update_own" ON public."group_post_comments" USING (((SELECT auth.uid()) = author_id)) WITH CHECK (((SELECT auth.uid()) = author_id));
ALTER POLICY "gpr_delete_self" ON public."group_post_reactions" USING (((SELECT auth.uid()) = user_id));
ALTER POLICY "gpr_insert_self" ON public."group_post_reactions" WITH CHECK ((((SELECT auth.uid()) = user_id) AND (EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_reactions.post_id) AND (NOT gp.is_deleted) AND nexa_is_group_member(gp.group_id, (SELECT auth.uid())))))));
ALTER POLICY "gpr_select_members" ON public."group_post_reactions" USING ((EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_reactions.post_id) AND (NOT gp.is_deleted) AND nexa_is_group_member(gp.group_id, (SELECT auth.uid()))))));
ALTER POLICY "gpr_update_self" ON public."group_post_reactions" USING (((SELECT auth.uid()) = user_id)) WITH CHECK ((((SELECT auth.uid()) = user_id) AND (EXISTS ( SELECT 1
   FROM group_posts gp
  WHERE ((gp.id = group_post_reactions.post_id) AND (NOT gp.is_deleted) AND nexa_is_group_member(gp.group_id, (SELECT auth.uid())))))));
ALTER POLICY "group_posts_delete_own" ON public."group_posts" USING ((((SELECT auth.uid()) = author_id) OR nexa_is_group_admin(group_id, (SELECT auth.uid()))));
ALTER POLICY "group_posts_insert" ON public."group_posts" WITH CHECK ((((SELECT auth.uid()) = author_id) AND nexa_is_group_member(group_id, (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM groups g
  WHERE ((g.id = group_posts.group_id) AND (NOT g.is_archived) AND (g.allow_member_posts OR nexa_is_group_admin(g.id, (SELECT auth.uid()))))))));
ALTER POLICY "group_posts_select" ON public."group_posts" USING (((NOT is_deleted) AND nexa_is_group_member(group_id, (SELECT auth.uid()))));
ALTER POLICY "group_posts_update_admin" ON public."group_posts" USING (nexa_is_group_admin(group_id, (SELECT auth.uid()))) WITH CHECK (nexa_is_group_admin(group_id, (SELECT auth.uid())));
ALTER POLICY "group_posts_update_own" ON public."group_posts" USING ((((SELECT auth.uid()) = author_id) AND (NOT is_deleted))) WITH CHECK (((SELECT auth.uid()) = author_id));
ALTER POLICY "groups_delete" ON public."groups" USING (((SELECT auth.uid()) = owner_id));
ALTER POLICY "groups_select" ON public."groups" USING (((privacy = 'public'::text) OR nexa_is_group_member(id, (SELECT auth.uid())) OR (EXISTS ( SELECT 1
   FROM group_invites i
  WHERE ((i.group_id = groups.id) AND (i.invitee_id = (SELECT auth.uid())) AND (i.status = 'pending'::text))))));
ALTER POLICY "groups_update" ON public."groups" USING ((((SELECT auth.uid()) = owner_id) OR nexa_is_group_admin(id, (SELECT auth.uid())))) WITH CHECK ((((SELECT auth.uid()) = owner_id) OR nexa_is_group_admin(id, (SELECT auth.uid()))));
ALTER POLICY "nexa_message_deletions_delete" ON public."message_deletions" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_message_deletions_insert" ON public."message_deletions" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM (messages m
     JOIN conversations c ON ((c.id = m.conversation_id)))
  WHERE ((m.id = message_deletions.message_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_message_deletions_select" ON public."message_deletions" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_message_reactions_delete" ON public."message_reactions" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_message_reactions_insert" ON public."message_reactions" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM (messages m
     JOIN conversations c ON ((c.id = m.conversation_id)))
  WHERE ((m.id = message_reactions.message_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_message_reactions_select" ON public."message_reactions" USING ((EXISTS ( SELECT 1
   FROM (messages m
     JOIN conversations c ON ((c.id = m.conversation_id)))
  WHERE ((m.id = message_reactions.message_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid())))))));
ALTER POLICY "nexa_message_reactions_update" ON public."message_reactions" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "message_request_decisions_insert_self" ON public."message_request_decisions" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = message_request_decisions.conversation_id) AND (((SELECT auth.uid()) = c.user_a) OR ((SELECT auth.uid()) = c.user_b)))))));
ALTER POLICY "message_request_decisions_select_self" ON public."message_request_decisions" USING (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = message_request_decisions.conversation_id) AND (((SELECT auth.uid()) = c.user_a) OR ((SELECT auth.uid()) = c.user_b)))))));
ALTER POLICY "message_request_decisions_update_self" ON public."message_request_decisions" USING (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = message_request_decisions.conversation_id) AND (((SELECT auth.uid()) = c.user_a) OR ((SELECT auth.uid()) = c.user_b))))))) WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = message_request_decisions.conversation_id) AND (((SELECT auth.uid()) = c.user_a) OR ((SELECT auth.uid()) = c.user_b)))))));
ALTER POLICY "nexa_message_stars_delete" ON public."message_stars" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_message_stars_insert" ON public."message_stars" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM (messages m
     JOIN conversations c ON ((c.id = m.conversation_id)))
  WHERE ((m.id = message_stars.message_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_message_stars_select" ON public."message_stars" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_messages_delete" ON public."messages" USING ((sender_id = (SELECT auth.uid())));
ALTER POLICY "nexa_messages_insert" ON public."messages" WITH CHECK (((sender_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = messages.conversation_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_messages_select" ON public."messages" USING (((EXISTS ( SELECT 1
   FROM conversations c
  WHERE ((c.id = messages.conversation_id) AND ((c.user_a = (SELECT auth.uid())) OR (c.user_b = (SELECT auth.uid())))))) AND (NOT is_deleted) AND (NOT (EXISTS ( SELECT 1
   FROM message_deletions d
  WHERE ((d.message_id = messages.id) AND (d.user_id = (SELECT auth.uid()))))))));
ALTER POLICY "nexa_achievements_select" ON public."nexa_profile_achievements" USING (((is_visible AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_analytics_insert" ON public."nexa_profile_analytics_events" WITH CHECK (((viewer_id = (SELECT auth.uid())) AND (profile_id <> (SELECT auth.uid()))));
ALTER POLICY "nexa_analytics_select" ON public."nexa_profile_analytics_events" USING ((profile_id = (SELECT auth.uid())));
ALTER POLICY "nexa_credentials_owner_write" ON public."nexa_profile_credentials" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_credentials_select" ON public."nexa_profile_credentials" USING (((is_visible AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_favorites_owner_write" ON public."nexa_profile_favorites" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_favorites_select" ON public."nexa_profile_favorites" USING (((is_visible AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_languages_owner_write" ON public."nexa_profile_languages" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_languages_select" ON public."nexa_profile_languages" USING ((((NOT is_private) AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_status_owner_write" ON public."nexa_profile_status" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_status_select" ON public."nexa_profile_status" USING (((is_visible AND ((expires_at IS NULL) OR (expires_at > now())) AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_status_history_owner" ON public."nexa_profile_status_history" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_testimonials_owner_delete" ON public."nexa_profile_testimonials" USING (((profile_id = (SELECT auth.uid())) OR (author_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_testimonials_owner_update" ON public."nexa_profile_testimonials" USING (((profile_id = (SELECT auth.uid())) OR (author_id = (SELECT auth.uid())))) WITH CHECK (((profile_id = (SELECT auth.uid())) OR (author_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_testimonials_select" ON public."nexa_profile_testimonials" USING (((is_approved AND is_visible AND nexa_can_view_profile(profile_id)) OR (profile_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_timeline_owner_write" ON public."nexa_profile_timeline" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_timeline_select" ON public."nexa_profile_timeline" USING (((is_visible AND nexa_can_view_profile(user_id)) OR (user_id = (SELECT auth.uid()))));
ALTER POLICY "nexa_support_own_insert" ON public."nexa_support_tickets" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_support_own_read" ON public."nexa_support_tickets" USING (((user_id = (SELECT auth.uid())) OR nexa_is_owner()));
ALTER POLICY "nexa_testimonial_requests_owner" ON public."nexa_testimonial_requests" USING ((profile_id = (SELECT auth.uid()))) WITH CHECK ((profile_id = (SELECT auth.uid())));
ALTER POLICY "nexa_notifications_delete" ON public."notifications" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_notifications_select" ON public."notifications" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_notifications_update" ON public."notifications" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_hides_delete" ON public."post_hides" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_hides_insert" ON public."post_hides" WITH CHECK (((user_id = (SELECT auth.uid())) AND nexa_can_view_post(post_id)));
ALTER POLICY "nexa_post_hides_select" ON public."post_hides" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_likes_delete" ON public."post_likes" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_likes_insert" ON public."post_likes" WITH CHECK (((user_id = (SELECT auth.uid())) AND nexa_can_view_post(post_id) AND nexa_can_react_to(post_id)));
ALTER POLICY "nexa_post_pins_delete" ON public."post_pins" USING (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM posts p
  WHERE ((p.id = post_pins.post_id) AND (p.author_id = (SELECT auth.uid())))))));
ALTER POLICY "nexa_post_pins_insert" ON public."post_pins" WITH CHECK (((user_id = (SELECT auth.uid())) AND (EXISTS ( SELECT 1
   FROM posts p
  WHERE ((p.id = post_pins.post_id) AND (p.author_id = (SELECT auth.uid())))))));
ALTER POLICY "nexa_post_pins_select" ON public."post_pins" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_saves_delete" ON public."post_saves" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_saves_insert" ON public."post_saves" WITH CHECK (((user_id = (SELECT auth.uid())) AND nexa_can_view_post(post_id)));
ALTER POLICY "nexa_post_saves_select" ON public."post_saves" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_post_shares_insert" ON public."post_shares" WITH CHECK (((user_id = (SELECT auth.uid())) AND nexa_can_view_post(post_id)));
ALTER POLICY "nexa_posts_delete" ON public."posts" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('posts_enabled'::text)));
ALTER POLICY "nexa_posts_insert" ON public."posts" WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_publish_post()));
ALTER POLICY "nexa_posts_update" ON public."posts" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('posts_enabled'::text))) WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('posts_enabled'::text)));
ALTER POLICY "nexa_profiles_delete" ON public."profiles" USING ((id = (SELECT auth.uid())));
ALTER POLICY "nexa_profiles_insert" ON public."profiles" WITH CHECK ((id = (SELECT auth.uid())));
ALTER POLICY "nexa_profiles_select" ON public."profiles" USING (((id = (SELECT auth.uid())) OR (account_status = 'ACTIVE'::text)));
ALTER POLICY "nexa_profiles_update" ON public."profiles" USING ((id = (SELECT auth.uid()))) WITH CHECK ((id = (SELECT auth.uid())));
ALTER POLICY "nexa_stories_delete" ON public."stories" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('stories_enabled'::text)));
ALTER POLICY "nexa_stories_insert" ON public."stories" WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('stories_enabled'::text)));
ALTER POLICY "nexa_stories_update" ON public."stories" USING (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('stories_enabled'::text))) WITH CHECK (((author_id = (SELECT auth.uid())) AND nexa_can_use_feature('stories_enabled'::text)));
ALTER POLICY "nexa_story_views_select" ON public."story_views" USING ((EXISTS ( SELECT 1
   FROM stories s
  WHERE ((s.id = story_views.story_id) AND (s.author_id = (SELECT auth.uid()))))));
ALTER POLICY "user_note_interactions_insert" ON public."user_note_interactions" WITH CHECK (((actor_id = (SELECT auth.uid())) AND (note_user_id <> (SELECT auth.uid())) AND nexa_can_view_note(note_user_id)));
ALTER POLICY "user_notes_delete_own" ON public."user_notes" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "user_notes_insert_own" ON public."user_notes" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "user_notes_select_audience" ON public."user_notes" USING (((user_id = (SELECT auth.uid())) OR nexa_can_view_note(user_id)));
ALTER POLICY "user_notes_update_own" ON public."user_notes" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "Users can insert own notification preferences" ON public."user_notification_preferences" WITH CHECK (((SELECT auth.uid()) = user_id));
ALTER POLICY "Users can read own notification preferences" ON public."user_notification_preferences" USING (((SELECT auth.uid()) = user_id));
ALTER POLICY "Users can update own notification preferences" ON public."user_notification_preferences" USING (((SELECT auth.uid()) = user_id)) WITH CHECK (((SELECT auth.uid()) = user_id));
ALTER POLICY "nexa_user_privacy_settings_delete" ON public."user_privacy_settings" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_user_privacy_settings_insert" ON public."user_privacy_settings" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_user_privacy_settings_select" ON public."user_privacy_settings" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_user_privacy_settings_update" ON public."user_privacy_settings" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_usernames_delete" ON public."usernames" USING ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_usernames_insert" ON public."usernames" WITH CHECK ((user_id = (SELECT auth.uid())));
ALTER POLICY "nexa_usernames_update" ON public."usernames" USING ((user_id = (SELECT auth.uid()))) WITH CHECK ((user_id = (SELECT auth.uid())));
