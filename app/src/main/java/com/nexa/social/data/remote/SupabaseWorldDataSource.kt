package com.nexa.social.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.string
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.model.CommunityMember
import com.nexa.social.domain.model.CommunityRole
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.model.AccountOrigin
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Authenticated server worlds; failures are not interpreted as empty data. */
class SupabaseWorldDataSource(
    private val http: SupabaseHttp,
    private val token: suspend () -> String?,
    private val uid: suspend () -> String?
) {
    private val endpoint get() = "${http.config.restUrl}/nexa_worlds"

    suspend fun currentUserId(): String? = uid()

    suspend fun list(offset: Int = 0, limit: Int = 40): List<Community>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "$endpoint?select=id,owner_id,name,description,category,privacy,rules,cover_url,created_at&order=created_at.desc&limit=${limit.coerceIn(1,100)}&offset=${offset.coerceAtLeast(0)}",
            access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray }.getOrNull()
            ?: return@withContext null
        val memberships = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_members?select=world_id&user_id=eq.$userId", access
        ).get().build()).getOrNull()
        val joinedIds = if (memberships?.successful == true) runCatching {
            JsonParser.parseString(memberships.body).asJsonArray.mapNotNull { it.asJsonObject.string("world_id") }.toSet()
        }.getOrDefault(emptySet()) else emptySet()
        val statsResponse = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/rpc/nexa_world_stats?select=*", access
        ).get().build()).getOrNull()
        val counts = if (statsResponse?.successful == true) runCatching {
            JsonParser.parseString(statsResponse.body).asJsonArray.mapNotNull {
                val row = it.asJsonObject
                val id = row.string("world_id") ?: return@mapNotNull null
                id to (row.get("member_count")?.asInt ?: 1)
            }.toMap()
        }.getOrDefault(emptyMap()) else emptyMap()
        rows.mapNotNull { runCatching { mapWorld(it.asJsonObject, userId) }.getOrNull() }
            .map { it.copy(isJoinedLocally = it.createdByMe || it.id in joinedIds,
                sampleMemberCount = counts[it.id] ?: 1) }
    }


    suspend fun members(worldId: String): List<CommunityMember>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_members?select=world_id,user_id,joined_at,role&world_id=eq.$worldId&limit=100", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray.map { it.asJsonObject } }
            .getOrNull() ?: return@withContext null
        val worldResponse = http.execute(http.authenticatedRequest(
            "$endpoint?select=owner_id&id=eq.$worldId", access
        ).get().build()).getOrNull()
        val ownerId = if (worldResponse?.successful == true) runCatching {
            JsonParser.parseString(worldResponse.body).asJsonArray.first().asJsonObject.string("owner_id")
        }.getOrNull() else null
        val ids = (rows.mapNotNull { it.string("user_id") } + listOfNotNull(ownerId)).distinct()
        val profileResponse = if (ids.isNotEmpty()) http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/profiles?select=id,username,display_name,avatar_url&id=in.(${ids.joinToString(",")})", access
        ).get().build()).getOrNull() else null
        val profiles = if (profileResponse?.successful == true) runCatching {
            JsonParser.parseString(profileResponse.body).asJsonArray.map { it.asJsonObject }
                .associateBy { it.string("id") }
        }.getOrDefault(emptyMap()) else emptyMap()
        ids.map { id ->
            val row = rows.firstOrNull { it.string("user_id") == id }
            val profile = profiles[id]
            CommunityMember(
                userId = id, communityId = worldId,
                username = profile?.string("username") ?: id.take(8),
                displayName = profile?.string("display_name") ?: id.take(8),
                avatarUri = profile?.string("avatar_url"),
                role = if (id == ownerId) CommunityRole.OWNER else
                    if (row?.string("role") == "MODERATOR") CommunityRole.MODERATOR else CommunityRole.MEMBER,
                joinedAt = runCatching { Instant.parse(row?.string("joined_at")).toEpochMilli() }.getOrDefault(0L),
                isSample = false
            )
        }
    }

    suspend fun create(name: String, description: String, category: CommunityCategory, privacy: WorldPrivacy, rules: List<String>): Community? =
        withContext(Dispatchers.IO) {
            val access = token() ?: return@withContext null
            val userId = uid() ?: return@withContext null
            val payload = JsonObject().apply {
                addProperty("owner_id", userId)
                addProperty("name", name.trim())
                addProperty("description", description.trim())
                addProperty("category", category.name)
                addProperty("privacy", privacy.name)
                add("rules", JsonArray().apply { rules.forEach { add(it) } })
            }
            val request = http.authenticatedRequest(endpoint, access)
                .header("Prefer", "return=representation")
                .post(http.jsonBody(payload)).build()
            val response = http.execute(request).getOrNull() ?: return@withContext null
            if (!response.successful) return@withContext null
            val row = runCatching { JsonParser.parseString(response.body).asJsonArray.first().asJsonObject }.getOrNull()
                ?: return@withContext null
            mapWorld(row, userId)
        }

    suspend fun setMembership(worldId: String, joined: Boolean): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val url = "${http.config.restUrl}/nexa_world_members"
        val request = if (joined) {
            val json = JsonObject().apply { addProperty("world_id", worldId); addProperty("user_id", userId) }
            http.authenticatedRequest(url, access).post(http.jsonBody(json)).build()
        } else {
            http.authenticatedRequest("$url?world_id=eq.$worldId&user_id=eq.$userId", access)
                .delete().build()
        }
        http.execute(request).getOrNull()?.successful == true
    }

    suspend fun update(worldId: String, name: String, description: String, category: CommunityCategory, privacy: WorldPrivacy, rules: List<String>): Boolean =
        withContext(Dispatchers.IO) {
            val access = token() ?: return@withContext false
            val payload = JsonObject().apply {
                addProperty("name", name.trim())
                addProperty("description", description.trim())
                addProperty("category", category.name)
                addProperty("privacy", privacy.name)
                add("rules", JsonArray().apply { rules.forEach { add(it) } })
            }
            val response = http.execute(http.authenticatedRequest("$endpoint?id=eq.$worldId", access)
                .header("Prefer", "return=representation")
                .patch(http.jsonBody(payload)).build()).getOrNull()
            response?.successful == true && response.body != "[]"
        }

    suspend fun delete(worldId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val response = http.execute(http.authenticatedRequest("$endpoint?id=eq.$worldId", access)
            .header("Prefer", "return=representation").delete().build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }


    suspend fun posts(worldId: String): List<CommunityPost>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_posts?select=id,world_id,author_id,body,image_url,created_at&world_id=eq.$worldId&order=created_at.desc&limit=200",
            access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray }.getOrNull()
            ?: return@withContext null
        val postIds = rows.mapNotNull { runCatching { it.asJsonObject.string("id") }.getOrNull() }
        val reactionResponse = if (postIds.isNotEmpty()) http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_post_reactions?select=post_id,user_id,reaction&post_id=in.(${postIds.joinToString(",")})", access
        ).get().build()).getOrNull() else null
        val reactions = if (reactionResponse?.successful == true) runCatching {
            JsonParser.parseString(reactionResponse.body).asJsonArray.map { it.asJsonObject }
        }.getOrDefault(emptyList()) else emptyList()
        val authorIds = rows.mapNotNull { runCatching { it.asJsonObject.string("author_id") }.getOrNull() }.distinct()
        val profileResponse = if (authorIds.isNotEmpty()) http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/profiles?select=id,username,display_name,avatar_url&id=in.(${authorIds.joinToString(",")})", access
        ).get().build()).getOrNull() else null
        val profiles = if (profileResponse?.successful == true) runCatching {
            JsonParser.parseString(profileResponse.body).asJsonArray.map { it.asJsonObject }
                .associateBy { it.string("id") }
        }.getOrDefault(emptyMap()) else emptyMap()
        rows.mapNotNull { element ->
            runCatching {
                val row = element.asJsonObject
                val id = row.string("id") ?: error("Missing post id")
                val authorId = row.string("author_id") ?: error("Missing author id")
                val mine = reactions.firstOrNull { it.string("post_id") == id && it.string("user_id") == userId }
                CommunityPost(
                    id = id, communityId = worldId,
                    author = profiles[authorId]?.let { profile ->
                        UserSummary(authorId, profile.string("username") ?: authorId.take(8),
                            profile.string("display_name") ?: authorId.take(8), profile.string("avatar_url"), AccountOrigin.REMOTE_ACCOUNT)
                    } ?: UserSummary(authorId, authorId.take(8), authorId.take(8), null, AccountOrigin.REMOTE_ACCOUNT),
                    text = row.string("body").orEmpty(), imageUri = row.string("image_url"),
                    createdAt = runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L),
                    likeCount = reactions.count { it.string("post_id") == id },
                    commentCount = 0, likedByMe = mine != null,
                    myReaction = mine?.string("reaction"), isLocal = false
                )
            }.getOrNull()
        }
    }

    suspend fun createPost(worldId: String, text: String, imageUrl: String? = null): String? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val payload = JsonObject().apply {
            addProperty("world_id", worldId)
            addProperty("author_id", userId)
            addProperty("body", text.trim())
            if (imageUrl != null) addProperty("image_url", imageUrl)
        }
        val response = http.execute(http.authenticatedRequest("${http.config.restUrl}/nexa_world_posts", access)
            .header("Prefer", "return=representation")
            .post(http.jsonBody(payload)).build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        runCatching { JsonParser.parseString(response.body).asJsonArray.first().asJsonObject.string("id") }.getOrNull()
    }

    suspend fun deletePost(postId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_posts?id=eq.$postId", access
        ).header("Prefer", "return=representation").delete().build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun react(postId: String, reaction: String?): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val url = "${http.config.restUrl}/nexa_world_post_reactions"
        val response = if (reaction == null) {
            http.execute(http.authenticatedRequest("$url?post_id=eq.$postId&user_id=eq.$userId", access)
                .delete().build()).getOrNull()
        } else {
            val payload = JsonObject().apply {
                addProperty("post_id", postId)
                addProperty("user_id", userId)
                addProperty("reaction", reaction)
            }
            http.execute(http.authenticatedRequest("$url?on_conflict=post_id,user_id", access)
                .header("Prefer", "resolution=merge-duplicates")
                .post(http.jsonBody(payload)).build()).getOrNull()
        }
        response?.successful == true
    }

    private fun mapWorld(row: JsonObject, userId: String): Community {
        val owner = row.string("owner_id")
        val category = runCatching { CommunityCategory.valueOf(row.string("category") ?: "") }.getOrDefault(CommunityCategory.OTHER)
        val privacy = runCatching { WorldPrivacy.valueOf(row.string("privacy") ?: "") }.getOrDefault(WorldPrivacy.PUBLIC_LISTED)
        val rules = row.getAsJsonArray("rules")?.mapNotNull { runCatching { it.asString }.getOrNull() } ?: emptyList()
        return Community(
            id = row.string("id") ?: error("Missing world id"),
            name = row.string("name").orEmpty(),
            description = row.string("description").orEmpty(),
            coverColorSeed = 0xFF7047FF,
            coverUri = row.string("cover_url"),
            category = category,
            sampleMemberCount = 1,
            isJoinedLocally = owner == userId,
            isNew = runCatching { Instant.parse(row.string("created_at"))
                .isAfter(Instant.now().minusSeconds(7L * 24 * 3600)) }.getOrDefault(false),
            channels = emptyList(),
            rules = rules,
            events = emptyList(),
            creatorId = owner,
            createdByMe = owner == userId,
            privacy = privacy,
            createdAt = runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L)
        )
    }
}
