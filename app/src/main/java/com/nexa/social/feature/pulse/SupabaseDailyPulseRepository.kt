package com.nexa.social.feature.pulse

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseConfig
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.string
import com.nexa.social.core.common.Resource
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.data.media.MediaStorage
import android.net.Uri
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant

data class DailyPulsePrompt(
    val id: String,
    val title: String,
    val description: String,
    val startsAt: String,
    val endsAt: String
)

data class DailyPulseEntry(
    val id: String,
    val userId: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String?,
    val body: String,
    val imageUrl: String?,
    val videoUrl: String?,
    val worldId: String?,
    val worldName: String?,
    val createdAt: String,
    val reactions: Int,
    val likedByMe: Boolean,
    val commentCount: Int = 0
) : java.io.Serializable

data class DailyPulseFeed(
    val prompt: DailyPulsePrompt?,
    val entries: List<DailyPulseEntry>,
    val myEntryId: String?,
    val hasMoreEntries: Boolean = false
)

data class PulseFriend(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?
)

data class PulseFriendChallenge(
    val id: String,
    val challengerId: String,
    val challengedUserId: String,
    val challengerName: String,
    val challengedName: String,
    val message: String,
    val status: String,
    val createdAt: String,
    val isIncoming: Boolean
)

data class PulseComment(
    val id: String,
    val userId: String,
    val displayName: String,
    val username: String,
    val body: String,
    val imageUrl: String?,
    val videoUrl: String?,
    val createdAt: String,
    val parentId: String? = null,
    val reactionCount: Int = 0,
    val myReaction: String? = null,
    val isMine: Boolean = false,
    val avatarUrl: String? = null
)

data class PulseCommentsPage(val comments: List<PulseComment>, val hasMore: Boolean)

data class PulseBadge(
    val id: String,
    val earnedAt: String? = null
) {
    val isEarned: Boolean get() = !earnedAt.isNullOrBlank()
    val title: String get() = pulseBadgeTitle(id)
    val description: String get() = pulseBadgeDescription(id)

    companion object {
        val catalog = listOf(
            PulseBadge("pulse_first_entry"),
            PulseBadge("pulse_five_entries"),
            PulseBadge("pulse_first_comment"),
            PulseBadge("pulse_ten_comments"),
            PulseBadge("pulse_ten_likes")
        )
    }
}

/** Daily challenge data is always read/written through Supabase; no local demo fallback. */
class SupabaseDailyPulseRepository(
    private val config: SupabaseConfig,
    private val http: SupabaseHttp,
    private val accessToken: suspend () -> String?,
    private val currentUid: suspend () -> String?,
    private val mediaStorage: MediaStorage?
) {
    private val rest get() = config.restUrl

    suspend fun loadArchive(pageOffset: Int = 0, pageSize: Int = 40): List<DailyPulsePrompt>? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val now = enc(Instant.now().toString())
        getRows(
            "pulse_prompts?select=id,title,description,starts_at,ends_at&is_published=eq.true&ends_at=lte.$now&order=ends_at.desc,id.desc&limit=${pageSize.coerceIn(1, 100)}&offset=${pageOffset.coerceAtLeast(0)}",
            token
        )?.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            DailyPulsePrompt(id, row.string("title").orEmpty(), row.string("description").orEmpty(),
                row.string("starts_at").orEmpty(), row.string("ends_at").orEmpty())
        }
    }

    suspend fun load(pageOffset: Int = 0, pageSize: Int = 40, archivedPromptId: String? = null): DailyPulseFeed? = withContext(Dispatchers.IO) {
        val size = pageSize.coerceIn(1, 100)
        val offset = pageOffset.coerceAtLeast(0)
        val token = accessToken() ?: return@withContext null
        val uid = currentUid() ?: return@withContext null
        val now = URLEncoder.encode(Instant.now().toString(), StandardCharsets.UTF_8.name())
        val promptFilter = if (archivedPromptId == null)
            "starts_at=lte.$now&ends_at=gt.$now"
        else "id=eq.${enc(archivedPromptId)}&ends_at=lte.$now"
        val prompts = getRows(
            "pulse_prompts?select=id,title,description,starts_at,ends_at&is_published=eq.true&$promptFilter&order=starts_at.desc&limit=1",
            token
        ) ?: return@withContext null
        val promptRow = prompts.firstOrNull() ?: return@withContext DailyPulseFeed(null, emptyList(), null)
        val prompt = DailyPulsePrompt(
            id = promptRow.string("id") ?: return@withContext null,
            title = promptRow.string("title").orEmpty(),
            description = promptRow.string("description").orEmpty(),
            startsAt = promptRow.string("starts_at").orEmpty(),
            endsAt = promptRow.string("ends_at").orEmpty()
        )
        val ownEntryId = getRows(
            "pulse_entries?select=id&prompt_id=eq.${enc(prompt.id)}&user_id=eq.${enc(uid)}&limit=1", token
        )?.firstOrNull()?.string("id")

        // Prefer server-aggregated RPC to avoid PostgREST's 1,000-row reaction cap and include comment counts.
        val aggregatedRows = loadDailyFeedPageRpc(prompt.id, size, offset, token)
        if (aggregatedRows != null) {
            val mapped = aggregatedRows.mapNotNull { row ->
                val id = row.string("id") ?: return@mapNotNull null
                val authorId = row.string("user_id") ?: return@mapNotNull null
                val username = row.string("username") ?: "user"
                DailyPulseEntry(
                    id = id,
                    userId = authorId,
                    displayName = row.string("display_name") ?: username,
                    username = username,
                    avatarUrl = row.string("avatar_url"),
                    body = row.string("body").orEmpty(),
                    imageUrl = row.string("image_path")?.let { publicImageUrl(it) },
                    videoUrl = row.string("video_path")?.let { publicVideoUrl(it) },
                    worldId = row.string("world_id"),
                    worldName = row.string("world_name"),
                    createdAt = row.string("created_at").orEmpty(),
                    reactions = runCatching { row.get("reaction_count")?.asInt ?: 0 }.getOrDefault(0),
                    likedByMe = runCatching { row.get("liked_by_me")?.asBoolean == true }.getOrDefault(false),
                    commentCount = runCatching { row.get("comment_count")?.asInt ?: 0 }.getOrDefault(0)
                )
            }
            return@withContext DailyPulseFeed(
                prompt = prompt,
                entries = mapped,
                myEntryId = ownEntryId ?: mapped.firstOrNull { it.userId == uid }?.id,
                hasMoreEntries = aggregatedRows.size >= size
            )
        }

        val entries = getRows(
            "pulse_entries?select=id,user_id,body,image_path,video_path,world_id,world_name,created_at&prompt_id=eq.${enc(prompt.id)}&order=created_at.desc,id.desc&limit=$size&offset=$offset",
            token
        ) ?: return@withContext null
        if (entries.isEmpty()) return@withContext DailyPulseFeed(prompt, emptyList(), ownEntryId)

        val userIds = entries.mapNotNull { it.string("user_id") }.distinct()
        val entryIds = entries.mapNotNull { it.string("id") }
        val (profiles, reactions) = coroutineScope {
            val profilesDeferred = async {
                getRows(
                    "profiles?select=id,username,display_name,avatar_url&id=in.(${userIds.joinToString(",") { enc(it) }})",
                    token
                )
            }
            val reactionsDeferred = async {
                getRows(
                    "pulse_reactions?select=entry_id,user_id&entry_id=in.(${entryIds.joinToString(",") { enc(it) }})",
                    token
                )
            }
            profilesDeferred.await() to reactionsDeferred.await()
        }
        val safeProfiles = profiles ?: return@withContext null
        val safeReactions = reactions ?: return@withContext null
        val profileById = safeProfiles.associateBy { it.string("id").orEmpty() }
        val reactionGroups = safeReactions.groupBy { it.string("entry_id").orEmpty() }
        val mapped = entries.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val authorId = row.string("user_id") ?: return@mapNotNull null
            val profile = profileById[authorId]
            val username = profile?.string("username") ?: "user"
            val rowReactions = reactionGroups[id].orEmpty()
            DailyPulseEntry(
                id = id,
                userId = authorId,
                displayName = profile?.string("display_name") ?: username,
                username = username,
                avatarUrl = profile?.string("avatar_url"),
                body = row.string("body").orEmpty(),
                imageUrl = row.string("image_path")?.let { publicImageUrl(it) },
                videoUrl = row.string("video_path")?.let { publicVideoUrl(it) },
                worldId = row.string("world_id"),
                worldName = row.string("world_name"),
                createdAt = row.string("created_at").orEmpty(),
                reactions = rowReactions.size,
                likedByMe = rowReactions.any { it.string("user_id") == uid }
            )
        }
        DailyPulseFeed(prompt, mapped, ownEntryId ?: mapped.firstOrNull { it.userId == uid }?.id,
            hasMoreEntries = entries.size >= size)
    }

    private suspend fun loadDailyFeedPageRpc(
        promptId: String,
        limit: Int,
        offset: Int,
        token: String
    ): List<JsonObject>? {
        val payload = JsonObject().apply {
            addProperty("p_prompt_id", promptId)
            addProperty("p_limit", limit)
            addProperty("p_offset", offset)
        }
        val response = http.execute(
            http.authenticatedRequest("$rest/rpc/pulse_daily_feed_page", token)
                .post(http.jsonBody(payload)).build()
        ).getOrNull() ?: return null
        if (!response.successful) return null
        return runCatching {
            JsonParser.parseString(response.body).asJsonArray.mapNotNull { item ->
                item.takeIf { it.isJsonObject }?.asJsonObject
            }
        }.getOrNull()
    }

    suspend fun publish(
        promptId: String,
        bodyText: String,
        imageUri: String? = null,
        videoUri: String? = null,
        worldId: String? = null,
        worldName: String? = null,
        onUploadProgress: (Float) -> Unit = {}
    ): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val clean = bodyText.trim()
        if (!PulseInputRules.validEntry(clean, imageUri, videoUri)) return false
        var imagePath: String? = null
        var videoPath: String? = null
        val storage = if (!imageUri.isNullOrBlank() || !videoUri.isNullOrBlank()) mediaStorage ?: return false else null
        if (!imageUri.isNullOrBlank()) {
            val extension = when (Uri.parse(imageUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                "png" -> "png"
                "webp" -> "webp"
                else -> "jpg"
            }
            val path = "$uid/${UUID.randomUUID()}.$extension"
            when (storage?.uploadImage(imageUri, MediaBucket.PULSE, path, onUploadProgress)) {
                is Resource.Success -> imagePath = path
                else -> return false
            }
        }
        if (!videoUri.isNullOrBlank()) {
            val mime = runCatching { Uri.parse(videoUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase() }.getOrNull()
            val extension = when (mime) { "mov" -> "mov"; "webm" -> "webm"; "3gp" -> "3gp"; else -> "mp4" }
            val path = "$uid/${UUID.randomUUID()}.$extension"
            when (storage?.uploadVideoToBucket(videoUri, MediaBucket.PULSE_VIDEO, path, 50L * 1024L * 1024L, onUploadProgress)) {
                is Resource.Success -> videoPath = path
                else -> return false
            }
        }
        val body = JsonObject().apply {
            addProperty("prompt_id", promptId)
            addProperty("user_id", uid)
            addProperty("body", clean)
            if (imagePath != null) addProperty("image_path", imagePath)
            if (videoPath != null) addProperty("video_path", videoPath)
            if (!worldId.isNullOrBlank() && !worldName.isNullOrBlank()) {
                addProperty("world_id", worldId)
                addProperty("world_name", worldName.take(100))
            }
        }
        val response = http.execute(
            http.authenticatedRequest("$rest/pulse_entries", token)
                .header("Prefer", "return=minimal")
                .post(http.jsonBody(body)).build()
        ).getOrNull()
        if (response?.successful == true) return true
        imagePath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE, it) }
        videoPath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE_VIDEO, it) }
        return false
    }

    private fun publicImageUrl(path: String): String =
        config.normalizedUrl + "/storage/v1/object/public/nexa-pulse/" +
            path.split('/').joinToString("/") { Uri.encode(it) }

    private fun publicVideoUrl(path: String): String =
        config.normalizedUrl + "/storage/v1/object/public/nexa-pulse-video/" +
            path.split('/').joinToString("/") { Uri.encode(it) }

    suspend fun loadComments(
        entryId: String, pageOffset: Int = 0, pageSize: Int = 40
    ): PulseCommentsPage? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val uid = currentUid()
        val size = pageSize.coerceIn(1, 100)
        val offset = pageOffset.coerceAtLeast(0)
        val rows = getRows(
            "pulse_comments?select=id,user_id,body,image_path,video_path,created_at,parent_id&entry_id=eq.${enc(entryId)}&order=created_at.desc,id.desc&limit=$size&offset=$offset",
            token
        ) ?: return@withContext null
        if (rows.isEmpty()) return@withContext PulseCommentsPage(emptyList(), false)
        val ids = rows.mapNotNull { it.string("user_id") }.distinct()
        val profiles = getRows(
            "profiles?select=id,username,display_name,avatar_url&id=in.(${ids.joinToString(",") { enc(it) }})",
            token
        ).orEmpty()
        val byId = profiles.associateBy { it.string("id").orEmpty() }
        val reactionById = getCommentReactionSummaries(
            rows.mapNotNull { it.string("id") }, token
        )
        PulseCommentsPage(rows.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val userId = row.string("user_id") ?: return@mapNotNull null
            val profile = byId[userId]
            val username = profile?.string("username") ?: "user"
            val summary = reactionById[id]
            PulseComment(
                id = id,
                userId = userId,
                displayName = profile?.string("display_name") ?: username,
                username = username,
                body = row.string("body").orEmpty(),
                imageUrl = row.string("image_path")?.let { publicImageUrl(it) },
                videoUrl = row.string("video_path")?.let { publicVideoUrl(it) },
                createdAt = row.string("created_at").orEmpty(),
                parentId = row.string("parent_id"),
                reactionCount = summary?.first ?: 0,
                myReaction = summary?.second,
                isMine = uid == userId,
                avatarUrl = profile?.string("avatar_url")
            )
        }, hasMore = rows.size >= size)
    }

    private suspend fun getCommentReactionSummaries(
        commentIds: List<String>, token: String
    ): Map<String, Pair<Int, String?>> {
        if (commentIds.isEmpty()) return emptyMap()
        val payload = JsonObject().apply {
            add("p_comment_ids", JsonArray().apply { commentIds.forEach { add(it) } })
        }
        val response = http.execute(
            http.authenticatedRequest("$rest/rpc/pulse_comment_reaction_summaries", token)
                .post(http.jsonBody(payload)).build()
        ).getOrNull() ?: return emptyMap()
        if (!response.successful) return emptyMap()
        val rows = runCatching {
            JsonParser.parseString(response.body).asJsonArray
        }.getOrNull() ?: return emptyMap()
        return rows.mapNotNull { item ->
            val row = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = row.string("comment_id") ?: return@mapNotNull null
            id to (runCatching {
                row.get("reaction_count")?.asInt ?: 0
            }.getOrDefault(0) to row.string("my_reaction"))
        }.toMap()
    }

    suspend fun toggleCommentReaction(
        commentId: String, emoji: String, currentEmoji: String?
    ): Boolean = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext false
        val token = accessToken() ?: return@withContext false
        if (emoji.isBlank() || emoji.length > 12) return@withContext false
        val request = if (emoji == currentEmoji) {
            http.authenticatedRequest(
                "$rest/pulse_comment_reactions?comment_id=eq.${enc(commentId)}&user_id=eq.${enc(uid)}",
                token
            ).delete().build()
        } else {
            val payload = JsonObject().apply {
                addProperty("comment_id", commentId)
                addProperty("user_id", uid)
                addProperty("emoji", emoji)
            }
            http.authenticatedRequest("$rest/pulse_comment_reactions", token)
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(http.jsonBody(payload)).build()
        }
        http.execute(request).getOrNull()?.successful == true
    }

    suspend fun deleteComment(commentId: String): Boolean = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext false
        val token = accessToken() ?: return@withContext false
        val row = getRows(
            "pulse_comments?select=image_path,video_path&id=eq.${enc(commentId)}&user_id=eq.${enc(uid)}&limit=1",
            token
        )?.firstOrNull() ?: return@withContext false
        val response = http.execute(
            http.authenticatedRequest(
                "$rest/pulse_comments?id=eq.${enc(commentId)}&user_id=eq.${enc(uid)}", token
            ).header("Prefer", "return=representation").delete().build()
        ).getOrNull() ?: return@withContext false
        val deleted = response.successful && runCatching {
            JsonParser.parseString(response.body).asJsonArray.size() > 0
        }.getOrDefault(false)
        if (deleted) {
            row.string("image_path")?.let { mediaStorage?.deleteObject(MediaBucket.PULSE, it) }
            row.string("video_path")?.let { mediaStorage?.deleteObject(MediaBucket.PULSE_VIDEO, it) }
        }
        deleted
    }

    suspend fun addComment(
        entryId: String,
        bodyText: String,
        imageUri: String? = null,
        videoUri: String? = null,
        parentId: String? = null,
        onUploadProgress: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext false
        val token = accessToken() ?: return@withContext false
        val clean = bodyText.trim()
        if (!PulseInputRules.validComment(clean, imageUri, videoUri)) return@withContext false
        val storage = if (!imageUri.isNullOrBlank() || !videoUri.isNullOrBlank()) mediaStorage ?: return@withContext false else null
        var imagePath: String? = null
        var videoPath: String? = null
        if (!imageUri.isNullOrBlank()) {
            val extension = when (Uri.parse(imageUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                "png" -> "png"
                "webp" -> "webp"
                else -> "jpg"
            }
            val path = "$uid/comments/${UUID.randomUUID()}.$extension"
            when (storage?.uploadImage(imageUri, MediaBucket.PULSE, path, onUploadProgress)) {
                is Resource.Success -> imagePath = path
                else -> return@withContext false
            }
        }
        if (!videoUri.isNullOrBlank()) {
            val extension = when (Uri.parse(videoUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                "mov" -> "mov"
                "webm" -> "webm"
                "3gp" -> "3gp"
                else -> "mp4"
            }
            val path = "$uid/comments/${UUID.randomUUID()}.$extension"
            when (storage?.uploadVideoToBucket(videoUri, MediaBucket.PULSE_VIDEO, path, 50L * 1024L * 1024L, onUploadProgress)) {
                is Resource.Success -> videoPath = path
                else -> return@withContext false
            }
        }
        val body = JsonObject().apply {
            addProperty("entry_id", entryId)
            addProperty("user_id", uid)
            addProperty("body", clean)
            if (parentId != null) addProperty("parent_id", parentId)
            if (imagePath != null) addProperty("image_path", imagePath)
            if (videoPath != null) addProperty("video_path", videoPath)
        }
        val response = http.execute(
            http.authenticatedRequest("$rest/pulse_comments", token)
                .header("Prefer", "return=minimal")
                .post(http.jsonBody(body)).build()
        ).getOrNull()
        if (response?.successful == true) return@withContext true
        imagePath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE, it) }
        videoPath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE_VIDEO, it) }
        false
    }

    suspend fun loadMyBadges(): List<PulseBadge>? = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext null
        val token = accessToken() ?: return@withContext null
        val rows = getRows(
            "pulse_user_badges?select=badge_id,earned_at&user_id=eq.${enc(uid)}&order=earned_at.desc",
            token
        ) ?: return@withContext null
        rows.mapNotNull { row ->
            val id = row.string("badge_id") ?: return@mapNotNull null
            PulseBadge(id, row.string("earned_at").orEmpty())
        }
    }

    suspend fun setReaction(entryId: String, enabled: Boolean): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val url = "$rest/pulse_reactions?entry_id=eq.${enc(entryId)}&user_id=eq.${enc(uid)}"
        val request = if (enabled) {
            val body = JsonObject().apply {
                addProperty("entry_id", entryId)
                addProperty("user_id", uid)
            }
            http.authenticatedRequest("$rest/pulse_reactions", token)
                .header("Prefer", "resolution=ignore-duplicates,return=minimal")
                .post(http.jsonBody(body)).build()
        } else {
            http.authenticatedRequest(url, token).delete().build()
        }
        return http.execute(request).getOrNull()?.successful == true
    }

    suspend fun deleteEntry(entryId: String): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val mediaRow = getRows(
            "pulse_entries?select=image_path,video_path&id=eq.${enc(entryId)}&user_id=eq.${enc(uid)}&limit=1", token
        )?.firstOrNull()
        val imagePath = mediaRow?.string("image_path")
        val videoPath = mediaRow?.string("video_path")
        val commentMedia = getRows(
            "pulse_comments?select=image_path,video_path&entry_id=eq.${enc(entryId)}&user_id=eq.${enc(uid)}", token
        ).orEmpty()
        val request = http.authenticatedRequest(
            "$rest/pulse_entries?id=eq.${enc(entryId)}&user_id=eq.${enc(uid)}", token
        ).delete().build()
        val ok = http.execute(request).getOrNull()?.successful == true
        if (ok) {
            imagePath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE, it) }
            videoPath?.let { mediaStorage?.deleteObject(MediaBucket.PULSE_VIDEO, it) }
            commentMedia.forEach { row ->
                row.string("image_path")?.let { mediaStorage?.deleteObject(MediaBucket.PULSE, it) }
                row.string("video_path")?.let { mediaStorage?.deleteObject(MediaBucket.PULSE_VIDEO, it) }
            }
        }
        return ok
    }

    suspend fun loadMutualFriends(): List<PulseFriend>? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val response = http.execute(
            http.authenticatedRequest("$rest/rpc/pulse_get_mutual_friends", token)
                .post(http.jsonBody(JsonObject())).build()
        ).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val profiles = runCatching {
            JsonParser.parseString(response.body).asJsonArray.map { it.asJsonObject }
        }.getOrNull() ?: return@withContext null
        profiles.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val username = row.string("username") ?: "user"
            PulseFriend(id, username, row.string("display_name") ?: username, row.string("avatar_url"))
        }
    }

    suspend fun loadFriendChallenges(promptId: String): List<PulseFriendChallenge>? = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext null
        val token = accessToken() ?: return@withContext null
        val rows = getRows(
            "pulse_friend_challenges?select=id,challenger_id,challenged_user_id,message,status,created_at&prompt_id=eq.${enc(promptId)}&or=(challenger_id.eq.${enc(uid)},challenged_user_id.eq.${enc(uid)})&order=created_at.desc&limit=100",
            token
        ) ?: return@withContext null
        if (rows.isEmpty()) return@withContext emptyList()
        val ids = rows.flatMap { listOfNotNull(it.string("challenger_id"), it.string("challenged_user_id")) }.distinct()
        val profiles = getRows(
            "profiles?select=id,username,display_name&id=in.(${ids.joinToString(",") { enc(it) }})",
            token
        ) ?: return@withContext null
        val names = profiles.associate { row ->
            val id = row.string("id").orEmpty()
            id to (row.string("display_name") ?: row.string("username") ?: "مستخدم")
        }
        rows.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val sender = row.string("challenger_id") ?: return@mapNotNull null
            val receiver = row.string("challenged_user_id") ?: return@mapNotNull null
            PulseFriendChallenge(
                id, sender, receiver, names[sender] ?: "مستخدم", names[receiver] ?: "مستخدم",
                row.string("message").orEmpty(), row.string("status").orEmpty(), row.string("created_at").orEmpty(),
                receiver == uid
            )
        }
    }

    suspend fun sendFriendChallenge(promptId: String, friendId: String, message: String): Boolean {
        val token = accessToken() ?: return false
        val body = JsonObject().apply {
            addProperty("p_prompt", promptId)
            addProperty("p_friend", friendId)
            addProperty("p_message", message.trim().take(240))
        }
        val response = http.execute(
            http.authenticatedRequest("$rest/rpc/pulse_send_friend_challenge", token)
                .post(http.jsonBody(body)).build()
        ).getOrNull() ?: return false
        if (!response.successful) return false
        return runCatching { JsonParser.parseString(response.body).asString in setOf("SENT", "ALREADY_PENDING") }.getOrDefault(false)
    }

    suspend fun respondToFriendChallenge(challengeId: String, accepted: Boolean): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val body = JsonObject().apply {
            addProperty("status", if (accepted) "accepted" else "declined")
            addProperty("responded_at", Instant.now().toString())
        }
        val response = http.execute(
            http.authenticatedRequest(
                "$rest/pulse_friend_challenges?id=eq.${enc(challengeId)}&challenged_user_id=eq.${enc(uid)}&status=eq.pending", token
            ).header("Prefer", "return=representation")
                .patch(http.jsonBody(body)).build()
        ).getOrNull() ?: return false
        if (!response.successful) return false
        return runCatching { JsonParser.parseString(response.body).asJsonArray.size() > 0 }.getOrDefault(false)
    }


    suspend fun leagueUid(): String? = currentUid()

    suspend fun leagueRows(resource: String, id: String? = null, period: String = "week", offset: Int = 0, kinds: Set<String> = emptySet()): List<JsonObject>? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val page = offset.coerceAtLeast(0)
        val safeKinds = kinds.filter { it in setOf("custom","live","duel","team","world","weekly","monthly","lightning","charity","talent","creative","collab","country","opinion","private","cup","cup_qualifier") }
        val kindFilter = if (safeKinds.isEmpty()) "" else "&kind=in.(${safeKinds.joinToString(",")})"
        val query = when (resource) {
            "events" -> "pulse_league_events?select=*&ends_at=lte.${enc(Instant.now().toString())}$kindFilter&order=ends_at.desc,id.desc&limit=40&offset=$page"
            "active" -> "pulse_league_events?select=*&ends_at=gt.${enc(Instant.now().toString())}$kindFilter&order=ends_at.asc,id.asc&limit=40&offset=$page"
            "event" -> "pulse_league_events?id=eq.${enc(id.orEmpty())}&limit=1"
            "entries" -> "pulse_league_scores?event_id=eq.${enc(id.orEmpty())}&order=votes.desc,id.asc&limit=40&offset=$page"
            "members" -> "pulse_league_members?event_id=eq.${enc(id.orEmpty())}&user_id=eq.${enc(currentUid().orEmpty())}&limit=1"
            "mine" -> "pulse_league_scores?event_id=eq.${enc(id.orEmpty())}&user_id=eq.${enc(currentUid().orEmpty())}&limit=1"
            "votes" -> "pulse_league_votes?event_id=eq.${enc(id.orEmpty())}&limit=1"
            "groups" -> "pulse_league_group_scores?event_id=eq.${enc(id.orEmpty())}&order=votes.desc,group_id.asc&limit=40&offset=$page"
            "board" -> "pulse_league_board?period=eq.${enc(period.takeIf { it in setOf("day","week","month","all") } ?: "week")}&order=xp.desc,user_id.asc&limit=40&offset=$page"
            "rewards" -> "pulse_league_rewards?select=reward,claimed_at"
            "worlds" -> "nexa_world_members?select=world_id,nexa_worlds!inner(name,privacy)&nexa_worlds.privacy=eq.PUBLIC_LISTED&user_id=eq.${enc(currentUid().orEmpty())}&limit=100"
            "final_result" -> "pulse_event_final_results?event_id=eq.${enc(id.orEmpty())}&limit=1"
            "duels" -> "pulse_league_duel_results?order=ends_at.desc&limit=40&offset=$page"
            else -> return@withContext null
        }
        getRows(query, token)
    }

    suspend fun challengeCatalog(status:String,query:String,kinds:Set<String>,mine:Boolean,offset:Int):List<JsonObject>? =
        pulseModuleRpc("pulse_challenge_catalog",JsonObject().apply{
            addProperty("p_status",status);addProperty("p_query",query.take(100))
            add("p_kinds",com.google.gson.JsonArray().apply{kinds.forEach{add(it)}})
            addProperty("p_mine",mine);addProperty("p_offset",offset)
        })?.let{runCatching{it.asJsonArray.map{row->row.asJsonObject}}.getOrNull()}

    suspend fun challengeRank(id:String):JsonObject? =
        pulseModuleRpc("pulse_my_challenge_rank",JsonObject().apply{addProperty("p_event",id)})?.let{runCatching{it.asJsonObject}.getOrNull()}

    suspend fun leagueProgress(): JsonObject? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest("$rest/rpc/pulse_league_progress", token)
            .post(http.jsonBody(JsonObject())).build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        runCatching { JsonParser.parseString(response.body).asJsonObject }.getOrNull()
    }

    suspend fun leagueWrite(action: String, eventId: String = "", value: String = "", extra: String = "", kind: String = "custom", hours: Long = 24, minutes: Long? = null): Boolean = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext false
        val body = JsonObject()
        val target = when(action) {
            "create" -> {
                body.addProperty("kind", kind)
                body.addProperty("title", value.trim())
                body.addProperty("description", extra.trim())
                body.addProperty("ends_at", Instant.now().plusSeconds(minutes?.coerceIn(5, 30)?.times(60) ?: (hours.coerceIn(1, 168) * 3600 - 60)).toString())
                "pulse_league_events"
            }
            "join" -> {
                body.addProperty("event_id", eventId)
                if (kind == "team") body.addProperty("team", value)
                if (kind == "world") body.addProperty("world_id", value)
                "pulse_league_members"
            }
            "entry" -> {
                body.addProperty("event_id", eventId)
                body.addProperty("body", value.trim())
                "pulse_league_entries"
            }
            "vote" -> {
                body.addProperty("event_id", eventId)
                body.addProperty("entry_id", value)
                "pulse_league_votes"
            }
            "reward" -> { body.addProperty("reward", value); "pulse_league_rewards" }
            "unvote" -> {
                val uid = currentUid() ?: return@withContext false
                return@withContext http.execute(http.authenticatedRequest("$rest/pulse_league_votes?event_id=eq.${enc(eventId)}&user_id=eq.${enc(uid)}", token).delete().build()).getOrNull()?.successful == true
            }
            else -> return@withContext false
        }
        http.execute(http.authenticatedRequest("$rest/$target", token).header("Prefer", "return=minimal")
            .post(http.jsonBody(body)).build()).getOrNull()?.successful == true
    }



    fun leagueAudioUrl(path: String): String =
        config.normalizedUrl + "/storage/v1/object/public/" + MediaBucket.PULSE_AUDIO.id + "/" +
            path.split('/').joinToString("/") { Uri.encode(it) }

    fun leagueMediaUrl(path: String, video: Boolean): String =
        if (video) publicVideoUrl(path) else publicImageUrl(path)

    suspend fun leaguePublishMedia(eventId: String, text: String, imageUri: String?, videoUri: String?, audioUri:String?, progress: (Float)->Unit): Boolean = withContext(Dispatchers.IO) {
        if (!PulseInputRules.validEntry(text, imageUri, videoUri, audioUri)) return@withContext false
        val uid = currentUid() ?: return@withContext false
        val token = accessToken() ?: return@withContext false
        val storage = if (imageUri != null || videoUri != null || audioUri != null) mediaStorage ?: return@withContext false else null
        var imagePath: String? = null
        var videoPath: String? = null
        var audioPath:String?=null
        if (imageUri != null) {
            val ext = when (Uri.parse(imageUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                "png" -> "png"
                "webp" -> "webp"
                else -> "jpg"
            }
            val path = "$uid/${UUID.randomUUID()}.$ext"
            if (storage?.uploadImage(imageUri,MediaBucket.PULSE,path,progress) !is Resource.Success) return@withContext false
            imagePath=path
        }
        if (videoUri != null) {
            val extension=Uri.parse(videoUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase().let{if(it in setOf("mp4","mov","webm","3gp"))it else "mp4"}
            val path="$uid/${UUID.randomUUID()}.$extension"
            if(storage?.uploadVideoToBucket(videoUri,MediaBucket.PULSE_VIDEO,path,50L*1024*1024,progress) !is Resource.Success) return@withContext false
            videoPath=path
        }
        if(audioUri!=null){
            val extension=Uri.parse(audioUri).lastPathSegment?.substringAfterLast('.', "")?.lowercase().let{if(it in setOf("mp3","m4a","aac","ogg","wav","webm","flac","3gp"))it else "m4a"}
            val path="$uid/${UUID.randomUUID()}.$extension"
            if(storage?.uploadPulseAudio(audioUri,path,progress) !is Resource.Success)return@withContext false
            audioPath=path
        }
        val payload=JsonObject().apply{
            addProperty("event_id",eventId);addProperty("body",text.trim())
            imagePath?.let{addProperty("image_path",it)}
            videoPath?.let{addProperty("video_path",it)}
            audioPath?.let{addProperty("audio_path",it)}
        }
        val ok=http.execute(http.authenticatedRequest("$rest/pulse_league_entries",token).header("Prefer","return=minimal").post(http.jsonBody(payload)).build()).getOrNull()?.successful==true
        if(!ok){imagePath?.let{storage?.deleteObject(MediaBucket.PULSE,it)};videoPath?.let{storage?.deleteObject(MediaBucket.PULSE_VIDEO,it)};audioPath?.let{storage?.deleteObject(MediaBucket.PULSE_AUDIO,it)}}
        ok
    }

    suspend fun cityQuizRows(board:Boolean):List<JsonObject>?=withContext(Dispatchers.IO){
        val rows=cityRpc(if(board)"pulse_quiz_board" else "pulse_quiz_questions",JsonObject()) ?: return@withContext null
        runCatching{rows.asJsonArray.map{it.asJsonObject}}.getOrNull()
    }

    suspend fun cityQuizAnswer(question:Int,choice:Int):Boolean?=withContext(Dispatchers.IO){
        val args=JsonObject().apply{addProperty("p_question",question);addProperty("p_choice",choice)}
        val result=cityRpc("pulse_quiz_answer",args) ?: return@withContext null
        runCatching{result.asJsonObject.get("correct").asBoolean}.getOrNull()
    }


    suspend fun citySocialRows(kind:String, id:String=""):List<JsonObject>?=withContext(Dispatchers.IO){
        val token=accessToken() ?: return@withContext null
        when(kind){
            "polls"->getRows("pulse_polls?order=created_at.desc&limit=50",token)
            "poll_mine"->getRows("pulse_poll_votes?poll_id=eq.${enc(id)}&limit=1",token)
            "poll_results","anon"->{
                val args=JsonObject().apply{if(kind=="poll_results")addProperty("p_poll",id)}
                val result=cityRpc(if(kind=="anon")"pulse_anon_list" else "pulse_poll_results",args)
                runCatching{result?.asJsonArray?.map{it.asJsonObject}}.getOrNull()
            }
            else->null
        }
    }

    suspend fun citySocialWrite(action:String,id:String="",text:String="",options:List<String> = emptyList(),choice:Int=0):Boolean=withContext(Dispatchers.IO){
        val token=accessToken() ?: return@withContext false
        val body=JsonObject()
        when(action){
            "poll_create"->{
                body.addProperty("question",text.trim())
                body.add("options",JsonArray().apply{options.forEach{add(it.trim())}})
                body.addProperty("ends_at",Instant.now().plusSeconds(86400).toString())
                http.execute(http.authenticatedRequest("$rest/pulse_polls",token).header("Prefer","return=minimal").post(http.jsonBody(body)).build()).getOrNull()?.successful==true
            }
            "poll_vote"->{
                body.addProperty("poll_id",id);body.addProperty("choice",choice)
                http.execute(http.authenticatedRequest("$rest/pulse_poll_votes",token).header("Prefer","return=minimal").post(http.jsonBody(body)).build()).getOrNull()?.successful==true
            }
            "poll_remove"->http.execute(http.authenticatedRequest("$rest/pulse_poll_votes?poll_id=eq.${enc(id)}",token).delete().build()).getOrNull()?.successful==true
            "anon_publish","anon_report","anon_remove"->{
                if(action=="anon_publish")body.addProperty("p_body",text)
                else {body.addProperty("p_post",id);if(action=="anon_report")body.addProperty("p_reason",text)}
                val result=cityRpc("pulse_"+action,body)
                runCatching{result?.asBoolean==true}.getOrDefault(false)
            }
            else->false
        }
    }


    suspend fun pulseModuleRows(resource:String,id:String=""):List<JsonObject>?=withContext(Dispatchers.IO){
        val token=accessToken()?:return@withContext null
        val uid=currentUid()?:return@withContext null
        val query=when(resource){
            "live_events"->"pulse_league_events?kind=eq.live&ends_at=gt.${enc(Instant.now().toString())}&order=starts_at.asc&limit=40"
            "live_streams"->"pulse_live_streams?limit=100"
            "live_stream"->"pulse_live_streams?event_id=eq.${enc(id)}&limit=1"
            "kingdoms"->"pulse_kingdoms?order=created_at.desc&limit=100"
            "kingdom_members"->"pulse_kingdom_roster?kingdom_id=eq.${enc(id)}&order=joined_at.asc&limit=100"
            "kingdom_mine"->"pulse_kingdom_members?user_id=eq.${enc(uid)}&limit=100"
            "kingdom_invites"->"pulse_kingdom_invites?user_id=eq.${enc(uid)}&limit=100"
            "academy"->"pulse_academy_lessons?order=track.asc,level.asc&limit=100"
            "academy_progress"->"pulse_academy_progress?limit=100"
            "appeals"->"pulse_appeals?user_id=eq.${enc(uid)}&order=created_at.desc&limit=100"
            "notices"->"pulse_notices?order=created_at.desc&limit=100"
            "preferences"->"pulse_notice_preferences?user_id=eq.${enc(uid)}&limit=1"
            "flags"->"pulse_feature_flags"
            "projects"->"pulse_projects?order=created_at.desc&limit=50"
            "parts"->"pulse_project_feed?project_id=eq.${enc(id)}&order=created_at.asc&limit=100"
            else->return@withContext null
        }
        getRows(query,token)
    }
    suspend fun pulseModuleRpc(name:String,args:JsonObject=JsonObject()):com.google.gson.JsonElement?=withContext(Dispatchers.IO){
        if(name !in setOf("pulse_kingdom_action","pulse_academy_answer","pulse_owner_data","pulse_owner_action","nexa_is_owner","pulse_set_live_stream","pulse_challenge_catalog","pulse_my_challenge_rank","pulse_my_event_award","pulse_owner_schedule_event","pulse_owner_upcoming_events"))return@withContext null
        cityRpc(name,args)
    }
    suspend fun pulseModuleWrite(action:String,id:String="",value:String="",extra:String=""):Boolean=withContext(Dispatchers.IO){
        val token=accessToken()?:return@withContext false
        val uid=currentUid()?:return@withContext false
        val body=JsonObject()
        val request=when(action){
            "appeal"->{body.addProperty("event_id",id);body.addProperty("reason",value);http.authenticatedRequest("$rest/pulse_appeals",token).post(http.jsonBody(body))}
            "notice_read"->{body.addProperty("read_at",Instant.now().toString());http.authenticatedRequest("$rest/pulse_notices?id=eq.${enc(id)}&user_id=eq.${enc(uid)}",token).patch(http.jsonBody(body))}
            "preference"->{
                if(id !in setOf("reminders","invites","gifts","results"))return@withContext false
                body.addProperty("user_id",uid);body.addProperty(id,value=="true")
                http.authenticatedRequest("$rest/pulse_notice_preferences?on_conflict=user_id",token).header("Prefer","resolution=merge-duplicates,return=minimal").post(http.jsonBody(body))
            }
            "project"->{body.addProperty("title",value);body.addProperty("description",extra);http.authenticatedRequest("$rest/pulse_projects",token).post(http.jsonBody(body))}
            "part"->{body.addProperty("project_id",id);body.addProperty("body",value);http.authenticatedRequest("$rest/pulse_project_parts",token).post(http.jsonBody(body))}
            "close"->{body.addProperty("closed",true);http.authenticatedRequest("$rest/pulse_projects?id=eq.${enc(id)}&owner_id=eq.${enc(uid)}",token).patch(http.jsonBody(body))}
            else->return@withContext false
        }.build()
        http.execute(request).getOrNull()?.successful==true
    }

    suspend fun cityRows(resource: String): List<JsonObject>? = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext null
        val uid = currentUid() ?: return@withContext null
        val query = when(resource) {
            "competition_awards" -> return@withContext cityRpc("pulse_my_competition_awards",JsonObject())?.let{runCatching{it.asJsonArray.map{row->row.asJsonObject}}.getOrNull()}
            "calendar_saves" -> "pulse_calendar_saves?select=event_id&user_id=eq.${enc(uid)}&limit=1000"
            "mission_claims" -> "pulse_mission_claims?order=claimed_at.desc&limit=100"
            "passport" -> "pulse_league_members?select=event_id,joined_at,pulse_league_events(title,kind,starts_at,ends_at)&user_id=eq.${enc(uid)}&order=joined_at.desc&limit=100"
            "daily_history" -> "pulse_entries?select=id,created_at,pulse_prompts(title)&user_id=eq.${enc(uid)}&order=created_at.desc&limit=100"
            "museum" -> "pulse_user_badges?select=badge_id,earned_at&user_id=eq.${enc(uid)}&order=earned_at.desc&limit=100"
            "mission_today" -> "pulse_entries?select=id&user_id=eq.${enc(uid)}&created_at=gte.${enc(java.time.LocalDate.now(java.time.ZoneOffset.UTC).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toString())}&limit=1"
            "mission_week" -> "pulse_league_entries?select=id&user_id=eq.${enc(uid)}&created_at=gte.${enc(java.time.LocalDate.now(java.time.ZoneOffset.UTC).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toString())}&limit=3"
            "cup_seasons" -> "pulse_cup_seasons?order=season.desc&limit=12"
            "cup_bracket" -> "pulse_cup_bracket?order=round.asc,slot.asc&limit=100"
            "cup_byes" -> "pulse_cup_byes?order=round.asc&limit=100"
            "world_league" -> "pulse_world_league_table?order=points.desc,votes.desc,group_id.asc&limit=100"
            "catalog" -> "pulse_shop_catalog?order=category.asc,price.asc"
            "orders" -> "pulse_shop_orders?order=created_at.desc&limit=100"
            "equipped" -> "pulse_shop_equipped?user_id=eq.${enc(uid)}&limit=1"
            "country" -> "pulse_country_choice?user_id=eq.${enc(uid)}&limit=1"
            "radar" -> "pulse_league_events?ends_at=gt.${enc(Instant.now().toString())}&order=ends_at.asc&limit=40"
            "countries" -> return@withContext cityRpc("pulse_country_summary", JsonObject())?.let { element ->
                runCatching { element.asJsonArray.map { it.asJsonObject } }.getOrNull()
            }
            else -> return@withContext null
        }
        getRows(query, token)
    }

    private suspend fun cityRpc(name: String, body: JsonObject): com.google.gson.JsonElement? {
        val token = accessToken() ?: return null
        val result = http.execute(http.authenticatedRequest("$rest/rpc/$name", token)
            .post(http.jsonBody(body)).build()).getOrNull() ?: return null
        if (!result.successful) return null
        return runCatching { JsonParser.parseString(result.body) }.getOrNull()
    }

    suspend fun cityWallet(): JsonObject? = withContext(Dispatchers.IO) {
        runCatching { cityRpc("pulse_shop_wallet", JsonObject())?.asJsonObject }.getOrNull()
    }

    suspend fun cityAction(action: String, value: String, extra: String = ""): Boolean = withContext(Dispatchers.IO) {
        val token = accessToken() ?: return@withContext false
        val uid = currentUid() ?: return@withContext false
        val body = JsonObject()
        when(action) {
            "mission_claim" -> {
                body.addProperty("p_mission",value)
                runCatching{cityRpc("pulse_claim_mission",body)?.asBoolean==true}.getOrDefault(false)
            }
            "calendar_save" -> {
                body.addProperty("event_id",value)
                http.execute(http.authenticatedRequest("$rest/pulse_calendar_saves",token).header("Prefer","return=minimal").post(http.jsonBody(body)).build()).getOrNull()?.successful==true
            }
            "calendar_remove" -> http.execute(http.authenticatedRequest("$rest/pulse_calendar_saves?event_id=eq.${enc(value)}",token).delete().build()).getOrNull()?.successful==true
            "buy", "gift", "equip" -> {
                body.addProperty("p_item", value)
                if (action == "gift") body.addProperty("p_recipient", extra)
                val result = cityRpc(if (action == "equip") "pulse_shop_equip" else "pulse_shop_buy", body)
                runCatching { result?.asBoolean == true }.getOrDefault(false)
            }
            "country" -> {
                body.addProperty("user_id", uid)
                body.addProperty("country", value)
                http.execute(http.authenticatedRequest("$rest/pulse_country_choice?on_conflict=user_id", token)
                    .header("Prefer", "resolution=merge-duplicates,return=minimal").post(http.jsonBody(body)).build()).getOrNull()?.successful == true
            }
            "country_clear" -> http.execute(http.authenticatedRequest("$rest/pulse_country_choice?user_id=eq.${enc(uid)}", token).delete().build()).getOrNull()?.successful == true
            "invite" -> {
                body.addProperty("event_id", value)
                body.addProperty("recipient_id", extra)
                http.execute(http.authenticatedRequest("$rest/pulse_private_invites", token).header("Prefer","return=minimal").post(http.jsonBody(body)).build()).getOrNull()?.successful == true
            }
            else -> false
        }
    }

    private suspend fun getRows(path: String, token: String): List<JsonObject>? {
        val response = http.execute(
            http.authenticatedRequest("$rest/$path", token).get().build()
        ).getOrNull() ?: return null
        if (!response.successful) return null
        return runCatching {
            JsonParser.parseString(response.body).asJsonArray.map { it.asJsonObject }
        }.getOrNull()
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
