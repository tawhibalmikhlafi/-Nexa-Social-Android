package com.nexa.social.data.remote

import com.google.gson.JsonObject
import com.nexa.social.core.storage.OfflineReadCache
import com.google.gson.JsonParser
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.Resource
import com.nexa.social.core.supabase.SupabaseConfig
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.long
import com.nexa.social.core.supabase.string
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.data.media.MediaStorage
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.Story
import com.nexa.social.domain.model.StoryAudienceMember
import com.nexa.social.domain.model.StoryReactionSummary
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
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

private const val POLL_MS = 8_000L

/**
 * Remote stories backed by PostgREST. The server owns expiry and visibility; this data source
 * only maps rows and writes the current user's story.
 */
class SupabaseStoryDataSource(
    private val config: SupabaseConfig,
    private val http: SupabaseHttp,
    private val accessToken: () -> String?,
    private val currentUid: () -> String?,
    private val mediaStorage: MediaStorage? = null,
    private val offlineCache: OfflineReadCache? = null
) {
    private val signedUrlCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val restUrl: String get() = config.restUrl
    private val refreshSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun notifyChanged() {
        refreshSignal.tryEmit(Unit)
    }

    fun observeStories(): Flow<List<Story>> = flow {
        val owner=currentUid()
        var previous=owner?.let{offlineCache?.read(it,"stories",Story::class.java)}.orEmpty().filterNot{it.isExpired()}
        emit(previous)
        while(currentCoroutineContext().isActive && owner!=null && currentUid()==owner) {
            val now=Instant.now().toString()
            val rows=fetchRows("stories?select=*,author:profiles!author_id(id,username,display_name,avatar_url,account_origin)&expires_at=gt.${encode(now)}&order=created_at.asc",denyAsEmpty=true)
            if(rows!=null) {
                val fresh=rows.mapNotNull{parseStory(it,owner)}.filterNot{it.isExpired()}.map{story->
                    val resolved=resolveStoredUrl(MediaBucket.STORIES,story.imageUri,owner)
                    story.copy(imageUri=resolved ?: previous.firstOrNull{it.id==story.id}?.imageUri)
                }
                if(currentUid()!=owner)break
                previous=fresh
                offlineCache?.put(owner,"stories",fresh)
                offlineCache?.prefetch(owner,fresh.flatMap{listOf(it.imageUri,it.author.avatarUri)})
                emit(fresh)
            } else {
                previous=previous.filterNot{it.isExpired()}
                emit(previous)
            }
            withTimeoutOrNull(POLL_MS){refreshSignal.first()}
        }
    }

    suspend fun createStory(author: UserSummary, imageUri: String?, text: String?): Story? {
        val token = accessToken() ?: return null
        val uid = currentUid()
        if (uid == null || uid != author.id) return null

        val storyId = Ids.newId()
        val createdAt = Instant.now()
        val body = JsonObject().apply {
            addProperty("id", storyId)
            addProperty("author_id", author.id)
            addProperty("image_uri", imageUri)
            addProperty("text", text?.trim().orEmpty())
            addProperty("created_at", createdAt.toString())
            addProperty("expires_at", createdAt.plus(24, ChronoUnit.HOURS).toString())
        }
        val response = http.execute(
            http.authenticatedRequest("$restUrl/stories", token)
                .header("Prefer", "return=minimal")
                .post(http.jsonBody(body))
                .build()
        ).getOrNull() ?: return null
        if (!response.successful) return null

        notifyChanged()
        return Story(
            id = storyId,
            author = author,
            imageUri = resolveStoredUrl(MediaBucket.STORIES, imageUri, uid) ?: imageUri,
            text = text?.trim()?.ifBlank { null },
            createdAt = createdAt.toEpochMilli(),
            expiresAt = createdAt.plus(24, ChronoUnit.HOURS).toEpochMilli(),
            viewedLocally = true,
            isMine = true,
            isLocal = false
        )
    }

    /** Only RLS-visible, unexpired stories are eligible; count is never generated on-device. */
    suspend fun getStoryReactions(storyId: String): StoryReactionSummary? {
        val token = accessToken() ?: return null
        val uid = currentUid()
        val response = http.execute(
            http.authenticatedRequest(
                "$restUrl/story_reactions?select=user_id,emoji&story_id=eq.${encode(storyId)}",
                token
            ).get().build()
        ).getOrNull() ?: return null
        if (!response.successful) return null
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray }.getOrNull() ?: return null
        val mine = rows.firstOrNull { row ->
            row.isJsonObject && row.asJsonObject.get("user_id")?.asString == uid
        }?.asJsonObject?.get("emoji")?.asString
        return StoryReactionSummary(storyId, rows.size(), mine)
    }

    suspend fun toggleStoryReaction(storyId: String, emoji: String, currentEmoji: String?): Boolean {
        val token = accessToken() ?: return false
        val uid = currentUid() ?: return false
        if (emoji.isBlank() || emoji.length > 12) return false
        val request = if (emoji == currentEmoji) {
            http.authenticatedRequest(
                "$restUrl/story_reactions?story_id=eq.${encode(storyId)}&user_id=eq.${encode(uid)}",
                token
            ).delete().build()
        } else {
            val body = JsonObject().apply {
                addProperty("story_id", storyId)
                addProperty("user_id", uid)
                addProperty("emoji", emoji)
            }
            http.authenticatedRequest("$restUrl/story_reactions", token)
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(http.jsonBody(body)).build()
        }
        return http.execute(request).getOrNull()?.successful == true
    }

    suspend fun deleteStory(storyId: String): Boolean {
        val token = accessToken() ?: return false
        val uid = currentUid() ?: return false
        val response = http.execute(
            http.authenticatedRequest(
                "$restUrl/stories?id=eq.${encode(storyId)}&author_id=eq.${encode(uid)}",
                token
            ).delete().build()
        ).getOrNull() ?: return false
        if (response.successful) notifyChanged()
        return response.successful
    }

    /** Records the current user's view in `story_views`; the RPC is idempotent. */
    suspend fun recordView(storyId: String): Boolean {
        val token = accessToken() ?: return false
        val body = JsonObject().apply {
            addProperty("target_story_id", storyId)
        }
        val response = http.execute(
            http.authenticatedRequest("$restUrl/rpc/record_story_view", token)
                .post(http.jsonBody(body))
                .build()
        ).getOrNull() ?: return false
        return response.successful
    }

    /** Owner-only list of viewers and reply interactions for a story. */
    suspend fun fetchAudience(storyId: String): Resource<List<StoryAudienceMember>> {
        val token = accessToken()
            ?: return Resource.Failure(FailureReason.NOT_AUTHENTICATED)
        val body = JsonObject().apply {
            addProperty("target_story_id", storyId)
        }
        val response = http.execute(
            http.authenticatedRequest("$restUrl/rpc/get_story_audience", token)
                .post(http.jsonBody(body))
                .build()
        ).getOrElse { error ->
            return Resource.Failure(http.transportFailure(error))
        }
        if (!response.successful) {
            return Resource.Failure(http.failureReason(response))
        }
        val rows = parseArray(response.body)
            ?: return Resource.Failure(FailureReason.GENERIC)
        return Resource.Success(rows.mapNotNull(::parseAudience))
    }

    private fun parseAudience(row: JsonObject): StoryAudienceMember? {
        val userId = row.string("user_id") ?: return null
        val username = row.string("username") ?: "user"
        val displayName = row.string("display_name") ?: username
        val user = UserSummary(
            id = userId,
            username = username,
            displayName = displayName,
            avatarUri = row.string("avatar_url"),
            accountOrigin = enumOrDefault(
                row.string("account_origin"),
                AccountOrigin.REMOTE_ACCOUNT
            )
        )
        return StoryAudienceMember(
            user = user,
            viewedAt = row.string("viewed_at")?.let(::parseMillis)?.takeIf { it > 0L },
            interactedAt = row.string("interacted_at")?.let(::parseMillis)?.takeIf { it > 0L },
            interactionText = row.string("interaction_text")?.trim()?.ifBlank { null },
            interactionCount = row.long("interaction_count")?.toInt() ?: 0
        )
    }

    private fun parseStory(row: JsonObject, uid: String?): Story? {
        val id = row.string("id") ?: return null
        val authorRow = row.getAsJsonObject("author") ?: return null
        val authorId = authorRow.string("id") ?: return null
        val username = authorRow.string("username") ?: "user"
        val displayName = authorRow.string("display_name") ?: username
        val author = UserSummary(
            id = authorId,
            username = username,
            displayName = displayName,
            avatarUri = authorRow.string("avatar_url"),
            accountOrigin = enumOrDefault(
                authorRow.string("account_origin"),
                AccountOrigin.REMOTE_ACCOUNT
            )
        )
        val createdAt = parseMillis(row.string("created_at"))
        val expiresAt = parseMillis(row.string("expires_at"))
        if (createdAt <= 0L || expiresAt <= createdAt) return null
        return Story(
            id = id,
            author = author,
            imageUri = row.string("image_uri"),
            text = row.string("text")?.takeIf { it.isNotBlank() },
            createdAt = createdAt,
            expiresAt = expiresAt,
            viewedLocally = false,
            isMine = authorId == uid,
            isLocal = false
        )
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

    private suspend fun fetchRows(path: String, denyAsEmpty:Boolean=false): List<JsonObject>? {
        if (offlineCache?.hasNetwork() == false) return null
        val token = accessToken()
        val builder = if (token != null) {
            http.authenticatedRequest("$restUrl/$path", token).get()
        } else {
            http.request("$restUrl/$path").get()
        }
        val response = http.execute(builder.build()).getOrNull() ?: return null
        if (!response.successful) return if(denyAsEmpty && response.code==403)emptyList() else null
        return parseArray(response.body)
    }

    private fun parseArray(body: String): List<JsonObject>? = runCatching {
        val element = JsonParser.parseString(body)
        if (!element.isJsonArray) return@runCatching null
        element.asJsonArray.mapNotNull {
            it.takeIf { item -> item.isJsonObject }?.asJsonObject
        }
    }.getOrNull()

    private fun parseMillis(value: String?): Long {
        if (value.isNullOrBlank()) return 0L
        return runCatching { Instant.parse(value).toEpochMilli() }
            .recoverCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
            .getOrDefault(0L)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
