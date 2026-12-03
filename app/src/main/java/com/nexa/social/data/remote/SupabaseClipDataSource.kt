package com.nexa.social.data.remote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.Resource
import com.nexa.social.core.supabase.SupabaseConfig
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.long
import com.nexa.social.core.supabase.string
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.data.media.MediaStorage
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.Clip
import com.nexa.social.domain.model.ClipComment
import com.nexa.social.domain.model.UserSummary
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import java.net.URLDecoder
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap

data class DeletedClipMedia(val videoPath: String, val coverPath: String?)

/** Supabase-backed short video feed. The device cache remains the offline read source. */
class SupabaseClipDataSource(
    private val config: SupabaseConfig,
    private val http: SupabaseHttp,
    private val accessToken: () -> String?,
    private val currentUid: () -> String?,
    private val mediaStorage: MediaStorage? = null
) {
    private val signedUrlCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val refreshSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val pageSize = ClipFeedPaging.PAGE_SIZE
    @Volatile private var requestedPages = 1
    @Volatile private var lastFetchedCount = 0
    private val restUrl get() = config.restUrl

    fun notifyChanged() { refreshSignal.tryEmit(Unit) }

    /** Fetch subsequent feed batches only when the user approaches the last loaded row. */
    fun requestNextPage() {
        if (lastFetchedCount >= requestedPages * pageSize && requestedPages < 20) {
            requestedPages += 1
            notifyChanged()
        }
    }

    fun observeClips(): Flow<List<Clip>> = flow {
        while (currentCoroutineContext().isActive) {
            val uid = currentUid()
            val token = accessToken()
            if (token != null) {
                val fetched = mutableListOf<JsonObject>()
                var cursor: ClipFeedCursor? = null
                var failed = false
                for (index in 0 until requestedPages) {
                    val page = fetchRows(ClipFeedPaging.query(cursor), token)
                    if (page == null) {
                        failed = true
                        break
                    }
                    fetched.addAll(page)
                    if (page.size < pageSize) break
                    val last = page.last()
                    val created = last.string("created_at")
                    val id = last.string("id")
                    if (created.isNullOrBlank() || id.isNullOrBlank()) break
                    cursor = ClipFeedCursor(created, id)
                }
                val rows = if (failed) null else fetched
                if (rows != null) {
                    lastFetchedCount = rows.size
                    val likes = fetchRows("clip_likes?select=clip_id&user_id=eq.${encode(uid.orEmpty())}", token)
                        ?.mapNotNull { it.string("clip_id") }?.toSet().orEmpty()
                    val saves = fetchRows("clip_saves?select=clip_id&user_id=eq.${encode(uid.orEmpty())}", token)
                        ?.mapNotNull { it.string("clip_id") }?.toSet().orEmpty()
                    emit(rows.mapNotNull { row ->
                        val clip = parseClip(row, likes, saves, uid) ?: return@mapNotNull null
                        clip.copy(
                            videoUri = resolveStoredUrl(
                                MediaBucket.CLIPS,
                                row.string("video_path") ?: clip.videoUri,
                                uid
                            ),
                            coverUrl = resolveStoredUrl(
                                MediaBucket.CLIP_COVERS,
                                row.string("cover_url") ?: clip.coverUrl,
                                uid
                            )
                        )
                    })
                }
            }
            withTimeoutOrNull(30_000L) { refreshSignal.first() }
        }
    }

    suspend fun profileClips(authorId: String, offset: Int): List<Clip>? {
        val token = accessToken() ?: return null
        val uid = currentUid()
        val rows = fetchRows("clips?select=*,author:profiles!author_id(id,username,display_name,avatar_url,account_origin)&author_id=eq."+encode(authorId)+"&order=created_at.desc,id.desc&limit=30&offset="+offset.coerceAtLeast(0), token) ?: return null
        return rows.mapNotNull { row ->
            val clip = parseClip(row, emptySet(), emptySet(), uid) ?: return@mapNotNull null
            clip.copy(coverUrl = resolveStoredUrl(MediaBucket.CLIP_COVERS, row.string("cover_url") ?: clip.coverUrl, uid))
        }
    }

    /** Resolves a shared reel even if it is older than the loaded feed pages. */
    suspend fun fetchClipById(id: String): Clip? {
        val token = accessToken() ?: return null
        val uid = currentUid()
        val row = fetchRows(
            "clips?select=*,author:profiles!author_id(id,username,display_name,avatar_url,account_origin)&id=eq.${encode(id)}&limit=1",
            token
        )?.firstOrNull() ?: return null
        val likes = fetchRows(
            "clip_likes?select=clip_id&clip_id=eq.${encode(id)}&user_id=eq.${encode(uid.orEmpty())}",
            token
        )?.mapNotNull { it.string("clip_id") }?.toSet().orEmpty()
        val saves = fetchRows(
            "clip_saves?select=clip_id&clip_id=eq.${encode(id)}&user_id=eq.${encode(uid.orEmpty())}",
            token
        )?.mapNotNull { it.string("clip_id") }?.toSet().orEmpty()
        val clip = parseClip(row, likes, saves, uid) ?: return null
        return clip.copy(
            videoUri = resolveStoredUrl(MediaBucket.CLIPS, row.string("video_path") ?: clip.videoUri, uid),
            coverUrl = resolveStoredUrl(MediaBucket.CLIP_COVERS, row.string("cover_url") ?: clip.coverUrl, uid)
        )
    }

    suspend fun createClip(author: UserSummary, videoPath: String, videoUrl: String, caption: String, clipId: String = Ids.newId(), coverUrl: String? = null): Clip? {
        val uid = currentUid() ?: return null
        val token = accessToken() ?: return null
        if (uid != author.id) return null
        val id = clipId
        val now = Instant.now()
        val body = JsonObject().apply {
            addProperty("id", id); addProperty("author_id", uid)
            addProperty("video_path", videoPath); addProperty("video_url", videoUrl)
            addProperty("caption", caption.trim()); addProperty("created_at", now.toString()); if (!coverUrl.isNullOrBlank()) addProperty("cover_url", coverUrl)
        }
        val response = http.execute(http.authenticatedRequest("$restUrl/clips", token)
            .header("Prefer", "return=minimal").post(http.jsonBody(body)).build()).getOrNull()
        if (response?.successful != true) {
            // A timed-out request may already have committed; recognize the same stable ID on retry.
            val existing = fetchRows(
                "clips?select=*,author:profiles!author_id(id,username,display_name,avatar_url,account_origin)&id=eq.${encode(id)}&author_id=eq.${encode(uid)}&limit=1",
                token
            )?.firstOrNull()
            val restoredRow = existing ?: return null
            val restored = parseClip(restoredRow, emptySet(), emptySet(), uid) ?: return null
            val resolved = restored.copy(
                videoUri = resolveStoredUrl(MediaBucket.CLIPS, restoredRow.string("video_path") ?: restored.videoUri, uid),
                coverUrl = resolveStoredUrl(MediaBucket.CLIP_COVERS, restoredRow.string("cover_url") ?: restored.coverUrl, uid)
            )
            notifyChanged()
            return resolved
        }
        notifyChanged()
        return Clip(
            id, author,
            resolveStoredUrl(MediaBucket.CLIPS, videoPath, uid) ?: videoUrl,
            caption.trim(), now.toEpochMilli(), 0, 0, false, false, false,
            coverUrl = resolveStoredUrl(MediaBucket.CLIP_COVERS, coverUrl, uid) ?: coverUrl
        )
    }

    suspend fun recordView(clipId: String): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val body = JsonObject().apply { addProperty("clip_id", clipId); addProperty("user_id", uid) }
        val request = http.authenticatedRequest("$restUrl/clip_views?on_conflict=clip_id,user_id", token)
            .header("Prefer", "resolution=ignore-duplicates,return=minimal")
            .post(http.jsonBody(body)).build()
        val response = http.execute(request).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }

    suspend fun getComments(clipId: String): List<ClipComment>? {
        val uid = currentUid() ?: return null
        val token = accessToken() ?: return null
        val path = "clip_comments?select=*,author:profiles!author_id(id,display_name,username,avatar_url)&clip_id=eq." + encode(clipId) + "&is_deleted=eq.false&order=created_at.asc"
        val rows = fetchRows(path, token) ?: return null
        val loaded = rows.mapNotNull { row ->
            val commentId = row.string("id") ?: return@mapNotNull null
            val authorId = row.string("author_id") ?: return@mapNotNull null
            // Never discard a real DB comment just because its author profile is unavailable.
            val author = row.get("author")?.takeIf { it.isJsonObject }?.asJsonObject
            val name = author?.string("display_name")?.takeIf { it.isNotBlank() }
                ?: author?.string("username")?.takeIf { it.isNotBlank() }
                ?: authorId.take(8)
            ClipComment(commentId, clipId, authorId, name, author?.string("avatar_url"),
                row.string("content").orEmpty(), parseMillis(row.string("created_at")), authorId == uid,
                parentId = row.string("parent_id"))
        }
        val summary = NexaCommentReactions(http).load(ReactionTarget.CLIP, loaded.map { it.id }, token, uid)
        return loaded.map { comment ->
            val item = summary[comment.id]
            comment.copy(reactionCount = item?.count ?: 0, myReaction = item?.mine)
        }
    }
    suspend fun addComment(
        clipId: String, content: String, commentId: String = Ids.newId(), parentId: String? = null
    ): ClipComment? {
        val uid = currentUid() ?: return null
        val token = accessToken() ?: return null
        val clean = content.trim()
        if (clean.isEmpty() || clean.length > 2000) return null
        val body = JsonObject().apply { addProperty("id", commentId); addProperty("clip_id", clipId); addProperty("author_id", uid); addProperty("content", clean); if (parentId != null) addProperty("parent_id", parentId) }
        val request = http.authenticatedRequest("$restUrl/clip_comments", token)
            .header("Prefer", "resolution=ignore-duplicates,return=minimal").post(http.jsonBody(body)).build()
        val response = http.execute(request).getOrNull() ?: return null
        if (!response.successful) return null
        notifyChanged()
        val profile = fetchRows("profiles?select=id,display_name,username,avatar_url&id=eq." + encode(uid) + "&limit=1", token)?.firstOrNull()
        val username = profile?.string("username") ?: "user"
        return ClipComment(commentId, clipId, uid, profile?.string("display_name") ?: username, profile?.string("avatar_url"), clean, System.currentTimeMillis(), true, parentId = parentId)
    }

    suspend fun toggleCommentReaction(commentId: String, emoji: String, currentEmoji: String?): Boolean {
        val token = accessToken() ?: return false
        val uid = currentUid() ?: return false
        return NexaCommentReactions(http).toggle(
            ReactionTarget.CLIP, commentId, emoji, currentEmoji, token, uid
        )
    }

    suspend fun deleteComment(commentId: String): Boolean {
        val token = accessToken() ?: return false
        val uid = currentUid() ?: return false
        val request = http.authenticatedRequest("$restUrl/clip_comments?id=eq." + encode(commentId) + "&author_id=eq." + encode(uid), token).delete().build()
        val response = http.execute(request).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }
    suspend fun toggleLike(clipId: String): Boolean = toggleRelation("clip_likes", clipId)
    suspend fun toggleSave(clipId: String): Boolean = toggleRelation("clip_saves", clipId)

    /** Applies an explicit desired state so an offline retry cannot invert a newer action. */
    suspend fun setLike(clipId: String, enabled: Boolean): Boolean =
        setRelation("clip_likes", clipId, enabled)

    suspend fun setSave(clipId: String, enabled: Boolean): Boolean =
        setRelation("clip_saves", clipId, enabled)

    private suspend fun setRelation(table: String, clipId: String, enabled: Boolean): Boolean {
        if (table != "clip_likes" && table != "clip_saves") return false
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val url = "$restUrl/$table?clip_id=eq.${encode(clipId)}&user_id=eq.${encode(uid)}"
        val request = if (enabled) {
            val body = JsonObject().apply { addProperty("clip_id", clipId); addProperty("user_id", uid) }
            http.authenticatedRequest("$restUrl/$table", token)
                .header("Prefer", "resolution=ignore-duplicates,return=minimal")
                .post(http.jsonBody(body)).build()
        } else {
            http.authenticatedRequest(url, token).delete().build()
        }
        val response = http.execute(request).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }

    private suspend fun toggleRelation(table: String, clipId: String): Boolean {
        if (table != "clip_likes" && table != "clip_saves") return false
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val exists = fetchRows("$table?select=clip_id&clip_id=eq.${encode(clipId)}&user_id=eq.${encode(uid)}", token)
            ?.isNotEmpty() == true
        val request = if (exists) {
            http.authenticatedRequest("$restUrl/$table?clip_id=eq.${encode(clipId)}&user_id=eq.${encode(uid)}", token).delete().build()
        } else {
            val body = JsonObject().apply { addProperty("clip_id", clipId); addProperty("user_id", uid) }
            http.authenticatedRequest("$restUrl/$table", token).header("Prefer", "return=minimal")
                .post(http.jsonBody(body)).build()
        }
        val response = http.execute(request).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }

    suspend fun updateCaption(clipId: String, caption: String): Boolean {
        val uid = currentUid() ?: return false
        val token = accessToken() ?: return false
        val body = JsonObject().apply { addProperty("caption", caption.trim()) }
        val request = http.authenticatedRequest("$restUrl/clips?id=eq." + encode(clipId) + "&author_id=eq." + encode(uid), token)
            .patch(http.jsonBody(body)).build()
        val response = http.execute(request).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }
    suspend fun deleteClip(clipId: String): DeletedClipMedia? {
        val uid = currentUid() ?: return null
        val token = accessToken() ?: return null
        val rows = fetchRows("clips?select=video_path&id=eq.${encode(clipId)}&author_id=eq.${encode(uid)}", token)
            ?: return null
        val row = rows.firstOrNull() ?: return null
        val path = row.string("video_path") ?: return null
        val coverPath = row.string("cover_url")?.let { cover ->
            if ("/clip-covers/" in cover) {
                URLDecoder.decode(cover.substringAfter("/clip-covers/").substringBefore("?").replace("+", "%2B"), "UTF-8")
            } else if (!cover.startsWith("http")) cover else null
        }
        val response = http.execute(http.authenticatedRequest(
            "$restUrl/clips?id=eq.${encode(clipId)}&author_id=eq.${encode(uid)}", token
        ).delete().build()).getOrNull() ?: return null
        if (!response.successful) return null
        notifyChanged()
        return DeletedClipMedia(path, coverPath)
    }

    private suspend fun resolveStoredUrl(bucket: MediaBucket, value: String?, uid: String?): String? {
        if (value.isNullOrBlank()) return value
        val markers = listOf(
            "/storage/v1/object/public/${bucket.id}/",
            "/storage/v1/object/sign/${bucket.id}/"
        )
        val marker = markers.firstOrNull { value.contains(it) }
        val encodedPath = if (marker != null) {
            value.substringAfter(marker).substringBefore('?')
        } else if (value.startsWith("http", ignoreCase = true)) {
            return value
        } else {
            value
        }
        val path = runCatching { URLDecoder.decode(encodedPath.replace("+", "%2B"), "UTF-8") }.getOrDefault(encodedPath)
        val storage = mediaStorage ?: return value
        val cacheKey = "${uid.orEmpty()}:${bucket.id}:$path"
        val now = System.currentTimeMillis()
        signedUrlCache[cacheKey]?.let { cached ->
            if (cached.first > now) return cached.second
            signedUrlCache.remove(cacheKey, cached)
        }
        return when (val result = storage.signedUrl(bucket, path, 3_600L)) {
            is Resource.Success -> result.data.also {
                signedUrlCache[cacheKey] = (System.currentTimeMillis() + 50L * 60L * 1000L) to it
                if (signedUrlCache.size > 256) {
                    signedUrlCache.entries.removeIf { entry -> entry.value.first <= System.currentTimeMillis() }
                }
            }
            is Resource.Failure -> null
            Resource.Loading -> null
        }
    }

    private suspend fun fetchRows(path: String, token: String): List<JsonObject>? {
        val response = http.execute(http.authenticatedRequest("$restUrl/$path", token).get().build()).getOrNull()
            ?: return null
        if (!response.successful) return null
        return runCatching {
            JsonParser.parseString(response.body).asJsonArray.map { it.asJsonObject }
        }.getOrNull()
    }

    private fun parseClip(row: JsonObject, likes: Set<String>, saves: Set<String>, uid: String?): Clip? {
        val id = row.string("id") ?: return null
        val authorRow = row.getAsJsonObject("author") ?: return null
        val authorId = authorRow.string("id") ?: return null
        val username = authorRow.string("username") ?: "user"
        val author = UserSummary(
            id = authorId, username = username,
            displayName = authorRow.string("display_name") ?: username,
            avatarUri = authorRow.string("avatar_url"),
            accountOrigin = runCatching { AccountOrigin.valueOf(authorRow.string("account_origin") ?: "REMOTE_ACCOUNT") }
                .getOrDefault(AccountOrigin.REMOTE_ACCOUNT)
        )
        return Clip(
            id = id, author = author, videoUri = row.string("video_url"),
            caption = row.string("caption").orEmpty(),
            createdAt = parseMillis(row.string("created_at")),
            likeCount = row.long("like_count")?.toInt() ?: 0,
            commentCount = row.long("comment_count")?.toInt() ?: 0,
            likedByMe = id in likes, savedByMe = id in saves, isLocal = false,
            viewCount = row.long("view_count") ?: 0L,
            coverUrl = row.string("cover_url")
        )
    }

    private fun parseMillis(value: String?): Long =
        runCatching { Instant.parse(value).toEpochMilli() }
            .recoverCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
            .getOrDefault(0L)

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
