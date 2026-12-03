package com.nexa.social.data.remote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseConfig
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.string
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class OwnerUserRow(
    val id: String,
    val email: String,
    val username: String,
    val displayName: String,
    val createdAt: String,
    val status: String,
    val verified: Boolean,
    val avatarUrl: String = "",
    val lastSignInAt: String = "",
    val postsCount: Long = 0,
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val restrictionExpiresAt: String = ""
)

data class OwnerSupportRow(val id: String, val userId: String, val subject: String, val message: String, val status: String, val reply: String, val createdAt: String)

data class OwnerContentRow(
    val id: String,
    val type: String,
    val body: String,
    val authorName: String,
    val createdAt: String,
    val groupName: String = ""
)

data class OwnerAdRow(
    val id: String, val title: String, val body: String, val mediaUrl: String,
    val mediaType: String, val clickUrl: String, val placement: String, val audience: String,
    val startsAt: String, val endsAt: String, val durationSeconds: Int,
    val frequencyPerSession: Int, val enabled: Boolean, val impressions: Long, val clicks: Long
)

data class OwnerReportRow(
    val id: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val note: String,
    val status: String,
    val createdAt: String,
    val reporterId: String = "",
    val reporterName: String = "",
    val reporterUsername: String = "",
    val reporterEmail: String = "",
    val targetAuthorId: String = "",
    val targetAuthorName: String = "",
    val targetAuthorUsername: String = "",
    val targetPreview: String = "",
    val reporterAvatarUrl: String = "",
    val targetAuthorAvatarUrl: String = "",
    val targetReportCount: Long = 1
)

class SupabaseOwnerAdminDataSource(
    private val config: SupabaseConfig,
    private val http: SupabaseHttp,
    private val accessToken: suspend () -> String?,
    private val currentUid: suspend () -> String?
) {
    private val base get() = config.restUrl
    var lastError: String? = null
        private set
    private fun enc(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private suspend fun rpc(name: String, body: JsonObject = JsonObject()): String? {
        val token = accessToken() ?: run { lastError = "انتهت جلسة الدخول؛ أعد تسجيل الدخول"; return null }
        val response = http.execute(
            http.authenticatedRequest("$base/rpc/$name", token)
                .post(http.jsonBody(body)).build()
        ).getOrNull()
        if (response == null) {
            lastError = "تعذر الاتصال بخدمة Supabase"
            return null
        }
        if (!response.successful) {
            lastError = "تعذر تنفيذ الطلب (HTTP ${response.code})"
            return null
        }
        lastError = null
        return response.body
    }

    suspend fun ownerOperation(operation: String, args: JsonObject = JsonObject()): com.google.gson.JsonElement? =
        consoleRpc("nexa_owner_ops", operation, args)

    suspend fun helpdeskOperation(operation: String, args: JsonObject = JsonObject()): com.google.gson.JsonElement? =
        consoleRpc("nexa_helpdesk", operation, args)

    private suspend fun consoleRpc(name: String, operation: String, args: JsonObject): com.google.gson.JsonElement? {
        val raw = rpc(name, JsonObject().apply { addProperty("op", operation); add("args", args) }) ?: return null
        return runCatching { JsonParser.parseString(raw) }.getOrElse { lastError = "تعذر قراءة استجابة الخادم"; null }
    }

    suspend fun contentPage(kind: String, query: String, offset: Int): List<JsonObject>? {
        val payload = JsonObject().apply { addProperty("p_kind", kind); addProperty("p_query", query.trim()); addProperty("p_offset", offset.coerceAtLeast(0)) }
        return rpc("nexa_owner_content_page", payload)?.let { raw -> runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }.getOrNull() }
    }

    suspend fun setContentHidden(kind: String, id: String, hidden: Boolean, reason: String): Boolean {
        val payload = JsonObject().apply { addProperty("p_kind",kind); addProperty("p_id",id); addProperty("p_hidden",hidden); addProperty("p_reason",reason) }
        return rpc("nexa_owner_content_visibility", payload)?.let { raw -> runCatching { JsonParser.parseString(raw).asBoolean }.getOrDefault(false) } == true
    }

    suspend fun worldReports(offset: Int): List<JsonObject>? = rpc("nexa_owner_world_reports", JsonObject().apply { addProperty("p_offset",offset) })?.let { raw -> runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }.getOrNull() }

    suspend fun worldReportDecision(id: String, status: String, note: String): Boolean = rpc("nexa_owner_world_report_decision", JsonObject().apply { addProperty("p_id",id); addProperty("p_status",status); addProperty("p_note",note) })?.let { raw -> runCatching { JsonParser.parseString(raw).asBoolean }.getOrDefault(false) } == true

    suspend fun ticketFiles(op: String, ticket: String, file: String? = null, name: String? = null, mime: String? = null, data: String? = null): com.google.gson.JsonElement? {
        val body = JsonObject().apply {
            addProperty("p_op", op); addProperty("p_ticket", ticket)
            file?.let { addProperty("p_file", it) }; name?.let { addProperty("p_name", it) }
            mime?.let { addProperty("p_mime", it) }; data?.let { addProperty("p_data", it) }
        }
        return rpc("nexa_ticket_files", body)?.let { runCatching { JsonParser.parseString(it) }.getOrNull() }
    }

    suspend fun sendCrashSummary(event: String, version: String, sdk: Int, category: String): Boolean =
        rpc("nexa_device_diagnostics", JsonObject().apply {
            addProperty("p_op", "submit"); addProperty("p_event", event); addProperty("p_version", version)
            addProperty("p_sdk", sdk); addProperty("p_category", category)
        })?.let { runCatching { JsonParser.parseString(it).asBoolean }.getOrDefault(false) } == true

    suspend fun crashSummary(): List<JsonObject>? =
        rpc("nexa_device_diagnostics", JsonObject().apply { addProperty("p_op", "summary") })?.let {
            runCatching { JsonParser.parseString(it).asJsonArray.map { row -> row.asJsonObject } }.getOrNull()
        }

    suspend fun currentUserId(): String? = currentUid()

    suspend fun ownerAccess(): Boolean? {
        val raw = rpc("nexa_is_owner") ?: return null
        return runCatching { JsonParser.parseString(raw).asBoolean }.getOrElse {
            lastError = "تعذر التحقق من صلاحية المالك"
            null
        }
    }

    suspend fun isOwner(): Boolean = ownerAccess() == true

    suspend fun communityDirectory(kind: String, search: String, offset: Int): List<JsonObject>? {
        val body = JsonObject().apply {
            addProperty("p_kind", kind)
            addProperty("p_search", search.trim())
            addProperty("p_offset", offset.coerceAtLeast(0))
        }
        val raw = rpc("nexa_owner_community_directory", body) ?: return null
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }.getOrElse {
            lastError = "تعذر قراءة دليل المجتمعات"
            null
        }
    }

    suspend fun dashboardStats(): JsonObject? = rpc("nexa_owner_dashboard_stats")?.let {
        runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull()
    }

    suspend fun listUsers(search: String = "", offset: Int = 0): List<OwnerUserRow> {
        val body = JsonObject().apply {
            addProperty("p_search", search.trim().ifBlank { null })
            addProperty("p_limit", 100)
            addProperty("p_offset", offset.coerceAtLeast(0))
        }
        val raw = rpc("nexa_owner_list_users_full", body) ?: return emptyList()
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.map { e ->
                val o = e.asJsonObject
                OwnerUserRow(
                    o.string("user_id").orEmpty(), o.string("email").orEmpty(),
                    o.string("username").orEmpty(), o.string("display_name").orEmpty(),
                    o.string("created_at").orEmpty(), o.string("account_status").orEmpty(),
                    o.get("is_verified")?.asBoolean ?: false,
                    o.string("avatar_url").orEmpty(), o.string("last_sign_in_at").orEmpty(),
                    o.get("posts_count")?.asLong ?: 0L, o.get("followers_count")?.asLong ?: 0L,
                    o.get("following_count")?.asLong ?: 0L, o.string("restriction_expires_at").orEmpty()
                )
            }
        }.onFailure { lastError = "تعذر قراءة قائمة المستخدمين" }.getOrDefault(emptyList())
    }

    suspend fun getUserDetails(userId: String): JsonObject? {
        val body = JsonObject().apply { addProperty("p_user_id", userId) }
        return rpc("nexa_owner_user_details", body)?.let {
            runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull()
        }
    }

    suspend fun moderateUser(userId: String, action: String, reason: String, durationHours: Int? = null): Boolean {
        val body = JsonObject().apply {
            addProperty("p_user_id", userId)
            addProperty("p_action", action)
            addProperty("p_reason", reason.trim().ifBlank { "إجراء إداري من لوحة مالك Nexa" })
            add("p_duration_hours", durationHours?.let { com.google.gson.JsonPrimitive(it) } ?: com.google.gson.JsonNull.INSTANCE)
        }
        val result = rpc("nexa_owner_moderate_user_timed", body) ?: return false
        return runCatching { JsonParser.parseString(result).asBoolean }.getOrDefault(false)
    }

    suspend fun setUserVerified(userId: String, verified: Boolean, label: String = "موثق من Nexa"): Boolean {
        if (userId.isBlank() || !isOwner()) {
            lastError = "هذه العملية متاحة لمالك Nexa فقط"
            return false
        }
        val body = JsonObject().apply {
            addProperty("p_user_id", userId)
            addProperty("p_verified", verified)
            add("p_verified_label", if (verified) com.google.gson.JsonPrimitive(label.trim().ifBlank { "موثق من Nexa" }) else com.google.gson.JsonNull.INSTANCE)
        }
        val raw = rpc("nexa_owner_set_user_verified", body) ?: return false
        return runCatching { JsonParser.parseString(raw).asBoolean }.getOrDefault(false)
    }

    suspend fun moderationHistory(userId: String): List<JsonObject> {
        val body = JsonObject().apply {
            addProperty("p_user_id", userId)
            addProperty("p_limit", 50)
        }
        val raw = rpc("nexa_owner_list_moderation_log", body) ?: return emptyList()
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }
            .getOrDefault(emptyList())
    }

    suspend fun deleteUser(userId: String): Boolean {
        val token = accessToken() ?: return false
        val body = JsonObject().apply {
            addProperty("user_id", userId)
            addProperty("confirmation", "DELETE_ACCOUNT")
        }
        val response = http.execute(
            http.authenticatedRequest("${config.url.trimEnd('/')}/functions/v1/admin-delete-user", token)
                .post(http.jsonBody(body)).build()
        ).getOrNull()
        if (response == null) {
            lastError = "تعذر الاتصال بخدمة حذف الحساب"
            return false
        }
        if (!response.successful) {
            lastError = "فشل حذف الحساب (HTTP ${response.code}): ${response.body.take(500)}"
            return false
        }
        val result = runCatching { JsonParser.parseString(response.body).asJsonObject }.getOrNull()
        if (result?.get("success")?.asBoolean != true) {
            lastError = result?.get("error")?.takeUnless { it.isJsonNull }?.asString
                ?: "لم تؤكد خدمة Supabase اكتمال حذف الحساب"
            return false
        }
        lastError = if (result.get("audit_recorded")?.asBoolean == false) {
            "حُذف الحساب ونُظفت ملفاته، لكن تعذر تحديث سجل التدقيق النهائي؛ سجل بدء الحذف محفوظ."
        } else null
        return true
    }

    suspend fun listContent(): List<OwnerContentRow> {
        val body = JsonObject().apply { addProperty("p_type", "ALL"); addProperty("p_limit", 200) }
        val raw = rpc("nexa_owner_list_content", body) ?: return emptyList()
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.map { e ->
                val o = e.asJsonObject
                OwnerContentRow(
                    o.string("id").orEmpty(),
                    o.string("content_type").orEmpty(),
                    o.string("body").orEmpty(),
                    o.string("author_name").orEmpty(),
                    o.string("created_at").orEmpty(),
                    o.string("group_name").orEmpty()
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun deleteContentBatch(items: List<OwnerContentRow>, reason: String): Boolean {
        if (items.isEmpty()) {
            lastError = "لم يتم تحديد أي محتوى للحذف"
            return false
        }
        if (items.size > 200) {
            lastError = "يمكن حذف 200 عنصر كحد أقصى في العملية الواحدة"
            return false
        }
        val payload = com.google.gson.JsonArray().apply {
            items.distinctBy { "${it.type}:${it.id}" }.forEach { item ->
                add(JsonObject().apply {
                    addProperty("id", item.id)
                    addProperty("type", item.type)
                })
            }
        }
        val body = JsonObject().apply {
            add("p_items", payload)
            addProperty("p_reason", reason.trim().ifBlank { "حذف جماعي من لوحة مالك Nexa" })
        }
        val raw = rpc("nexa_owner_delete_content_batch", body) ?: return false
        val result = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
        if (result?.get("success")?.asBoolean != true) {
            lastError = "لم تؤكد قاعدة البيانات حذف المحتوى المحدد"
            return false
        }
        val expected = payload.size()
        val deleted = result.get("deleted_count")?.asInt ?: 0
        if (deleted != expected) {
            lastError = "تأكيد قاعدة البيانات غير مكتمل: حُذف $deleted من $expected"
            return false
        }

        lastError = null
        return true
    }

    suspend fun deleteContent(type: String, contentId: String, reason: String): Boolean {
        val body = JsonObject().apply {
            addProperty("p_type", type)
            addProperty("p_content_id", contentId)
            addProperty("p_reason", reason.trim().ifBlank { "حذف إداري من لوحة مالك Nexa" })
        }
        val raw = rpc("nexa_owner_delete_content", body) ?: return false
        val result = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull() ?: return false
        if (result.get("success")?.asBoolean != true) return false

        lastError = null
        return true
    }

    suspend fun cleanupStats(): JsonObject? = rpc("nexa_owner_cleanup_stats")?.let {
        runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull()
    }

    suspend fun listReports(type: String = "ALL"): List<OwnerReportRow> {
        val body = JsonObject().apply {
            addProperty("p_type", type)
            addProperty("p_limit", 200)
        }
        val raw = rpc("nexa_owner_list_reports", body) ?: return emptyList()
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.map { e ->
                val o = e.asJsonObject
                OwnerReportRow(
                    id = o.string("id").orEmpty(),
                    targetType = o.string("target_type").orEmpty(),
                    targetId = o.string("target_id").orEmpty(),
                    reason = o.string("reason").orEmpty(),
                    note = o.string("note").orEmpty(),
                    status = o.string("status").orEmpty(),
                    createdAt = o.string("created_at").orEmpty(),
                    reporterId = o.string("reporter_id").orEmpty(),
                    reporterName = o.string("reporter_name").orEmpty(),
                    reporterUsername = o.string("reporter_username").orEmpty(),
                    reporterEmail = o.string("reporter_email").orEmpty(),
                    targetAuthorId = o.string("target_author_id").orEmpty(),
                    targetAuthorName = o.string("target_author_name").orEmpty(),
                    targetAuthorUsername = o.string("target_author_username").orEmpty(),
                    targetPreview = o.string("target_preview").orEmpty(),
                    reporterAvatarUrl = o.string("reporter_avatar_url").orEmpty(),
                    targetAuthorAvatarUrl = o.string("target_author_avatar_url").orEmpty(),
                    targetReportCount = o.get("target_report_count")?.asLong ?: 1L
                )
            }
        }.onFailure { lastError = "تعذر تحليل قائمة البلاغات: ${it.message}" }.getOrDefault(emptyList())
    }

    suspend fun updateReport(reportId: String, status: String, note: String = ""): Boolean {
        val body = JsonObject().apply {
            addProperty("p_report_id", reportId)
            addProperty("p_status", status)
            addProperty("p_note", note)
        }
        val raw = rpc("nexa_owner_update_report", body) ?: return false
        return runCatching { JsonParser.parseString(raw).asBoolean }.getOrDefault(false)
    }


    /** Public delivery endpoint: server filters active campaigns and hidden ads. */
    suspend fun profileCosmetics(id: String): JsonObject? =
        rpc("nexa_profile_cosmetics",JsonObject().apply{addProperty("p_user",id)})?.let{runCatching{JsonParser.parseString(it).asJsonObject}.getOrNull()}

    suspend fun profilePersonalFields(id:String,preview:String?=null):JsonObject? =
        rpc("nexa_profile_personal_fields",JsonObject().apply{addProperty("p_user",id);if(preview!=null)addProperty("p_preview",preview)})?.let{runCatching{JsonParser.parseString(it).asJsonObject}.getOrNull()}
    suspend fun profileFieldAudiences(settings:JsonObject):Boolean =
        rpc("nexa_profile_set_field_audiences",JsonObject().apply{add("p_settings",settings)})?.trim()=="true"

    suspend fun profileActivity(kind:String,offset:Int):List<JsonObject>? =
        rpc("nexa_profile_activity",JsonObject().apply{addProperty("p_kind",kind);addProperty("p_offset",offset)})?.let{runCatching{JsonParser.parseString(it).asJsonArray.map{row->row.asJsonObject}}.getOrNull()}
    suspend fun removeProfileActivity(kind:String,id:String):Boolean =
        rpc("nexa_profile_remove_activity",JsonObject().apply{addProperty("p_kind",kind);addProperty("p_id",id)})?.trim()=="true"
    suspend fun renameProfileAlbum(old:String,new:String):Boolean =
        rpc("nexa_profile_rename_album",JsonObject().apply{addProperty("p_old",old);addProperty("p_new",new)})?.trim()=="true"

    suspend fun profileOverview(id: String): JsonObject? =
        rpc("nexa_profile_overview", JsonObject().apply { addProperty("p_user", id) })?.let {
            runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull()
        }

    suspend fun profileStories(id: String, archive: Boolean): List<JsonObject>? =
        rpc("nexa_profile_story_list", JsonObject().apply { addProperty("p_user",id);addProperty("p_archive",archive) })?.let {
            runCatching { JsonParser.parseString(it).asJsonArray.map { row -> row.asJsonObject } }.getOrNull()
        }

    suspend fun profileHighlight(id: String, title: String?): Boolean =
        rpc("nexa_profile_story_highlight", JsonObject().apply { addProperty("p_story",id);addProperty("p_title",title) })?.trim()=="true"

    suspend fun profileArchive(): List<JsonObject>? =
        rpc("nexa_profile_archive")?.let {
            runCatching { JsonParser.parseString(it).asJsonArray.map { row -> row.asJsonObject } }.getOrNull()
        }

    suspend fun profilePostAction(id: String, action: String): Boolean =
        rpc("nexa_profile_set_post", JsonObject().apply { addProperty("p_post", id); addProperty("p_action", action) })?.trim() == "true"

    suspend fun restrictedChatIds(): Set<String>? {
        val raw = rpc("nexa_chat_restricted_ids") ?: return null
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asString }.toSet() }.getOrNull()
    }

    suspend fun setChatRestricted(peer: String, enabled: Boolean): Boolean =
        rpc("nexa_chat_set_restricted", JsonObject().apply {
            addProperty("p_peer", peer)
            addProperty("p_enabled", enabled)
        })?.trim() == "true"

    suspend fun commonChatGroups(peer: String): List<JsonObject>? {
        val raw = rpc("nexa_chat_common_groups", JsonObject().apply { addProperty("p_peer", peer) }) ?: return null
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }.getOrNull()
    }

    suspend fun inboxRooms(): List<JsonObject>? {
        val raw = rpc("nexa_inbox_rooms") ?: return null
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }.getOrNull()
    }

    suspend fun mentionCandidates(query: String): List<com.nexa.social.domain.model.User> {
        val raw = rpc("nexa_mention_candidates", JsonObject().apply {
            addProperty("q", query)
            addProperty("lim", 50)
        }) ?: return emptyList()
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.mapNotNull { SupabaseUserMapper.toUser(it.asJsonObject) }
        }.getOrDefault(emptyList())
    }

    suspend fun feedAds(): List<OwnerAdRow>? {
        val raw = rpc("nexa_feed_ads") ?: return null
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.map { element ->
                val o = element.asJsonObject
                OwnerAdRow(
                    o.string("id").orEmpty(), o.string("title").orEmpty(), o.string("body").orEmpty(),
                    o.string("media_url").orEmpty(), o.string("media_type").orEmpty(),
                    o.string("click_url").orEmpty(), o.string("placement").orEmpty(), "ALL",
                    o.string("starts_at").orEmpty(), o.string("ends_at").orEmpty(), 0,
                    o.get("frequency_per_session")?.asInt ?: 1, true, 0L, 0L
                )
            }.filter { it.id.isNotBlank() }
        }.getOrNull()
    }

    suspend fun hideFeedAd(id: String): Boolean =
        rpc("nexa_hide_feed_ad", JsonObject().apply { addProperty("p_ad_id", id) })?.trim() == "true"

    suspend fun recordFeedAd(id: String, event: String): Boolean =
        rpc("nexa_owner_record_ad_event", JsonObject().apply {
            addProperty("p_ad_id", id)
            addProperty("p_event", event)
        })?.trim() == "true"

    suspend fun listAds(): List<OwnerAdRow> {
        val raw = rpc("nexa_owner_list_ads") ?: return emptyList()
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { e ->
            val o=e.asJsonObject
            OwnerAdRow(o.string("id").orEmpty(),o.string("title").orEmpty(),o.string("body").orEmpty(),
                o.string("media_url").orEmpty(),o.string("media_type").orEmpty(),o.string("click_url").orEmpty(),
                o.string("placement").orEmpty(),o.string("audience").orEmpty(),o.string("starts_at").orEmpty(),
                o.string("ends_at").orEmpty(),o.get("duration_seconds")?.asInt ?: 15,
                o.get("frequency_per_session")?.asInt ?: 2,o.get("is_enabled")?.asBoolean ?: false,
                o.get("impressions")?.asLong ?: 0L,o.get("clicks")?.asLong ?: 0L)
        }}.onFailure { lastError="تعذر تحليل الحملات الإعلانية: ${it.message}" }.getOrDefault(emptyList())
    }

    suspend fun saveAd(
        id: String?, title: String, body: String, mediaUrl: String, mediaType: String,
        clickUrl: String, placement: String, audience: String, startsAt: String, endsAt: String,
        durationSeconds: Int, frequency: Int, enabled: Boolean
    ): Boolean {
        val payload=JsonObject().apply {
            addProperty("p_id",id)
            addProperty("p_title",title.trim()); addProperty("p_body",body.trim())
            addProperty("p_media_url",mediaUrl.trim().ifBlank { null as String? })
            addProperty("p_media_type",mediaType); addProperty("p_click_url",clickUrl.trim().ifBlank { null as String? })
            addProperty("p_placement",placement); addProperty("p_audience",audience)
            addProperty("p_starts_at",startsAt); addProperty("p_ends_at",endsAt)
            addProperty("p_duration_seconds",durationSeconds); addProperty("p_frequency_per_session",frequency)
            addProperty("p_enabled",enabled)
        }
        val raw=rpc("nexa_owner_save_ad",payload) ?: return false
        val idResult=runCatching { JsonParser.parseString(raw).asString }.getOrNull()
        if (idResult.isNullOrBlank()) { lastError="لم تُرجع قاعدة البيانات معرّف الحملة"; return false }
        return true
    }

    suspend fun listAudit(): List<JsonObject> {
        val raw=rpc("nexa_owner_list_audit",JsonObject().apply { addProperty("p_limit",200) }) ?: return emptyList()
        return runCatching { JsonParser.parseString(raw).asJsonArray.map { it.asJsonObject } }
            .onFailure { lastError="تعذر تحميل سجل العمليات: ${it.message}" }.getOrDefault(emptyList())
    }

    suspend fun listSupport(): List<OwnerSupportRow> {
        val raw=rpc("nexa_owner_list_support") ?: return emptyList()
        return runCatching {
            JsonParser.parseString(raw).asJsonArray.map { e ->
                val o=e.asJsonObject
                OwnerSupportRow(o.string("id").orEmpty(),o.string("user_id").orEmpty(),
                    o.string("subject").orEmpty(),o.string("message").orEmpty(),o.string("status").orEmpty(),
                    o.string("admin_reply").orEmpty(),o.string("created_at").orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    suspend fun replySupport(ticketId: String, reply: String, status: String = "RESOLVED"): Boolean {
        val body=JsonObject().apply {
            addProperty("p_ticket_id",ticketId); addProperty("p_reply",reply); addProperty("p_status",status)
        }
        val result = rpc("nexa_owner_reply_support", body) ?: return false
        return runCatching { JsonParser.parseString(result).asBoolean }.getOrDefault(false)
    }

    suspend fun getSettings(): JsonObject? = rpc("nexa_owner_get_settings")?.let {
        runCatching { JsonParser.parseString(it).asJsonObject }.getOrNull()
    }

    suspend fun setSetting(key: String, enabled: Boolean): Boolean {
        val body=JsonObject().apply {
            addProperty("p_key",key)
            add("p_value",com.google.gson.JsonPrimitive(enabled))
        }
        val settingResult = rpc("nexa_owner_set_setting", body) ?: return false
        val saved = runCatching { JsonParser.parseString(settingResult).asBoolean }.getOrDefault(false)
        if (saved && key == "official_badge_enabled") {
            val uid = currentUid() ?: return false
            return setUserVerified(uid, enabled, "مؤسس Nexa")
        }
        return saved
    }

    suspend fun createAnnouncement(title: String, bodyText: String): Boolean {
        val cleanTitle = title.trim()
        val cleanBody = bodyText.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 140 || cleanBody.isEmpty() || cleanBody.length > 5000) {
            lastError = "تحقق من الإعلان: العنوان من 1 إلى 140 حرفاً والنص من 1 إلى 5000 حرف."
            return false
        }
        val body = JsonObject().apply {
            addProperty("p_title", cleanTitle)
            addProperty("p_body", cleanBody)
        }
        val result = rpc("nexa_owner_create_announcement", body) ?: return false
        val id = runCatching { JsonParser.parseString(result).asString }.getOrNull()
        if (id.isNullOrBlank()) {
            lastError = "لم تُرجع قاعدة البيانات معرّف الإعلان بعد الحفظ."
            return false
        }
        lastError = null
        return true
    }

    suspend fun setAdsSettings(enabled: Boolean, placement: String, durationSeconds: Int, frequency: Int): Boolean {
        val body = JsonObject().apply {
            addProperty("p_enabled", enabled)
            addProperty("p_placement", placement)
            addProperty("p_duration_seconds", durationSeconds)
            addProperty("p_frequency_per_session", frequency)
        }
        val result = rpc("nexa_owner_set_ads_settings", body) ?: return false
        val saved = runCatching { JsonParser.parseString(result).asBoolean }.getOrDefault(false)
        if (!saved && lastError == null) lastError = "قاعدة البيانات لم تؤكد حفظ إعدادات الإعلانات."
        return saved
    }

    suspend fun createOfficialPost(text: String): Boolean {
        if (text.isBlank()) {
            lastError = "اكتب نص المنشور أولاً"
            return false
        }
        val body = JsonObject().apply { addProperty("p_text", text.trim()) }
        val result = rpc("nexa_owner_create_official_post", body) ?: return false
        return runCatching { JsonParser.parseString(result).asString.isNotBlank() }.getOrDefault(false)
    }

    suspend fun isUserVerified(userId: String): Boolean {
        val token = accessToken() ?: return false
        val response = http.execute(
            http.authenticatedRequest("$base/profiles?id=eq.${enc(userId)}&select=is_verified&limit=1", token)
                .get().build()
        ).getOrNull()?.takeIf { it.successful } ?: return false
        return runCatching {
            JsonParser.parseString(response.body).asJsonArray.first().asJsonObject
                .get("is_verified")?.asBoolean == true
        }.getOrDefault(false)
    }

    suspend fun enableFounderBadge(): Boolean {
        val uid = currentUid() ?: return false
        return setUserVerified(uid, true, "مؤسس Nexa")
    }
}
