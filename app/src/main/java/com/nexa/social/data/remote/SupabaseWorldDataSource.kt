package com.nexa.social.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.supabase.string
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.isNewWorld
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.model.CommunityMember
import com.nexa.social.domain.model.CommunityRole
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.WorldComment
import com.nexa.social.domain.model.WorldJoinRequest
import com.nexa.social.domain.model.WorldInvitation
import com.nexa.social.domain.model.WorldReport
import com.nexa.social.domain.model.CommunityEvent
import com.nexa.social.domain.model.Space
import com.nexa.social.domain.model.SpaceCategory
import com.nexa.social.domain.model.SpaceResource
import com.nexa.social.domain.model.SpaceChallenge
import com.nexa.social.domain.model.ResourceKind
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

    suspend fun list(offset: Int = 0, limit: Int = 40, search: String? = null): List<Community>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val searchFilter = search?.trim()?.take(80)?.takeIf { it.length >= 2 }?.let { input ->
            // Keep PostgREST filter metacharacters out of user input.
            val safe = input.filter { it.isLetterOrDigit() || it.isWhitespace() || it == '-' }
                .trim().takeIf { it.isNotBlank() }
            safe?.let {
                val q = java.net.URLEncoder.encode(it, "UTF-8")
                "&or=(name.ilike.*$q*,description.ilike.*$q*)"
            }
        }.orEmpty()
        val response = http.execute(http.authenticatedRequest(
            "$endpoint?select=id,owner_id,name,description,category,privacy,rules,cover_url,created_at&order=created_at.desc&limit=${limit.coerceIn(1,100)}&offset=${offset.coerceAtLeast(0)}$searchFilter",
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

    suspend fun create(name: String, description: String, category: CommunityCategory, privacy: WorldPrivacy, rules: List<String>): Resource<Community> =
        withContext(Dispatchers.IO) {
            val access = token() ?: return@withContext Resource.Failure(FailureReason.NOT_AUTHENTICATED)
            val userId = uid() ?: return@withContext Resource.Failure(FailureReason.NOT_AUTHENTICATED)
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
            val response = http.execute(request).getOrElse { return@withContext Resource.Failure(http.transportFailure(it)) }
            if (!response.successful) return@withContext Resource.Failure(http.failureReason(response))
            val row = runCatching { JsonParser.parseString(response.body).asJsonArray.first().asJsonObject }.getOrNull()
                ?: return@withContext Resource.Failure(FailureReason.GENERIC)
            Resource.Success(mapWorld(row, userId))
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
                if (privacy == WorldPrivacy.PRIVATE) add("cover_url", com.google.gson.JsonNull.INSTANCE)
                add("rules", JsonArray().apply { rules.forEach { add(it) } })
            }
            val response = http.execute(http.authenticatedRequest("$endpoint?id=eq.$worldId", access)
                .header("Prefer", "return=representation")
                .patch(http.jsonBody(payload)).build()).getOrNull()
            response?.successful == true && response.body != "[]"
        }

    suspend fun clearCover(worldId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val payload = JsonObject().apply { add("cover_url", com.google.gson.JsonNull.INSTANCE) }
        val response = http.execute(http.authenticatedRequest("$endpoint?id=eq.$worldId", access)
            .header("Prefer", "return=representation").patch(http.jsonBody(payload)).build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun updateCover(worldId: String, url: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val payload = JsonObject().apply { addProperty("cover_url", url) }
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


    suspend fun posts(worldId: String, offset: Int = 0, limit: Int = 40): List<CommunityPost>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_posts?select=id,world_id,author_id,body,image_url,created_at&world_id=eq.$worldId&order=created_at.desc,id.desc&limit=${limit.coerceIn(1,100)}&offset=${offset.coerceAtLeast(0)}",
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
        val commentResponse = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/rpc/nexa_world_post_comment_counts?select=*", access
        ).get().build()).getOrNull()
        val commentCounts = if (commentResponse?.successful == true) runCatching {
            JsonParser.parseString(commentResponse.body).asJsonArray.mapNotNull { element ->
                val id = element.asJsonObject.string("post_id") ?: return@mapNotNull null
                id to (element.asJsonObject.get("comment_count")?.asInt ?: 0)
            }.toMap()
        }.getOrDefault(emptyMap()) else emptyMap()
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
                    commentCount = commentCounts[id] ?: 0, likedByMe = mine != null,
                    myReaction = mine?.string("reaction"), isLocal = false
                )
            }.getOrNull()
        }
    }

    suspend fun createPost(
        worldId: String, text: String, imageUrl: String? = null, postId: String = Ids.newId()
    ): String? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val payload = JsonObject().apply {
            addProperty("id", postId)
            addProperty("world_id", worldId)
            addProperty("author_id", userId)
            addProperty("body", text.trim())
            if (imageUrl != null) addProperty("image_url", imageUrl)
        }
        val response = http.execute(http.authenticatedRequest("${http.config.restUrl}/nexa_world_posts", access)
            .header("Prefer", "return=representation")
            .post(http.jsonBody(payload)).build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext findPostById(postId, access)
        runCatching { JsonParser.parseString(response.body).asJsonArray.first().asJsonObject.string("id") }
            .getOrNull() ?: findPostById(postId, access)
    }

    private suspend fun findPostById(id: String, access: String): String? {
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_posts?select=id&id=eq.$id&limit=1", access
        ).get().build()).getOrNull() ?: return null
        return if (response.successful) rows(response.body).firstOrNull()?.string("id") else null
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


    private fun rows(responseBody: String): List<JsonObject> = runCatching {
        JsonParser.parseString(responseBody).asJsonArray.map { it.asJsonObject }
    }.getOrDefault(emptyList())

    /** Direct links can resolve a world even when it was outside the discovery page. */
    suspend fun getWorld(id: String): Community? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val result = http.execute(http.authenticatedRequest(
            "$endpoint?select=*&id=eq.$id&limit=1", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!result.successful) return@withContext null
        val entry = rows(result.body).firstOrNull() ?: run {
            // Private worlds expose only safe metadata until membership is approved.
            val previewResponse = http.execute(http.authenticatedRequest(
                "${http.config.restUrl}/rpc/nexa_world_preview?p_world_id=$id", access
            ).get().build()).getOrNull()
            val preview = previewResponse?.takeIf { it.successful }?.let { rows(it.body).firstOrNull() }
            return@withContext preview?.let { mapWorld(it,userId) }
        }
        val member = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_members?select=user_id&world_id=eq.$id&user_id=eq.$userId&limit=1", access
        ).get().build()).getOrNull()
        mapWorld(entry, userId).let { world ->
            world.copy(isJoinedLocally = world.createdByMe ||
                (member?.successful == true && rows(member.body).isNotEmpty()))
        }
    }

    /** Private worlds accept membership requests, not direct inserts. */
    suspend fun requestMembership(worldId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty("world_id", worldId)
            addProperty("user_id", userId)
            addProperty("status", "PENDING")
            add("reviewed_at", com.google.gson.JsonNull.INSTANCE)
        }
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_requests?on_conflict=world_id,user_id", access
        ).header("Prefer", "resolution=merge-duplicates").post(http.jsonBody(body)).build()).getOrNull()
        response?.successful == true
    }

    suspend fun membershipRequests(worldId: String): List<WorldJoinRequest>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_requests?select=id,world_id,user_id,status,created_at&world_id=eq.$worldId&status=eq.PENDING&order=created_at.desc&limit=100", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val requests = rows(response.body)
        val ids = requests.mapNotNull { it.string("user_id") }
        val profiles = if (ids.isNotEmpty()) http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/profiles?select=id,username,display_name&id=in.(${ids.joinToString(",")})", access
        ).get().build()).getOrNull()?.takeIf { it.successful }?.let { rows(it.body) }
            ?.associateBy { it.string("id") }.orEmpty() else emptyMap()
        requests.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val userId = row.string("user_id") ?: return@mapNotNull null
            val user = profiles[userId]
            WorldJoinRequest(id, worldId, userId, row.string("status").orEmpty(),
                runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L),
                user?.string("display_name") ?: user?.string("username") ?: userId.take(8))
        }
    }

    suspend fun reviewMembership(requestId: String, approve: Boolean): Boolean =
        invokeWorldRpc("nexa_world_review_request", "p_request_id", requestId, "p_approve", approve)

    suspend fun inviteUser(worldId: String, recipientId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty("world_id", worldId)
            addProperty("recipient_id", recipientId)
            addProperty("invited_by", userId)
            addProperty("status", "PENDING")
        }
        http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_invitations?on_conflict=world_id,recipient_id", access
        ).header("Prefer", "resolution=merge-duplicates").post(http.jsonBody(body)).build())
            .getOrNull()?.successful == true
    }

    suspend fun inviteByUsername(worldId: String, username: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val clean = username.trim().removePrefix("@").take(50)
        if (clean.length < 2) return@withContext false
        val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/profiles?select=id&username=eq.$encoded&limit=1", access
        ).get().build()).getOrNull()
        if (response?.successful != true) return@withContext false
        val recipientId = rows(response.body).firstOrNull()?.string("id") ?: return@withContext false
        inviteUser(worldId,recipientId)
    }

    suspend fun invitations(): List<WorldInvitation>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val uid = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_invitations?select=id,world_id,status,created_at,world:nexa_worlds(name)&recipient_id=eq.$uid&status=eq.PENDING&order=created_at.desc", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        rows(response.body).mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            WorldInvitation(id, row.string("world_id").orEmpty(),
                row.get("world")?.takeIf { it.isJsonObject }?.asJsonObject?.string("name").orEmpty(),
                row.string("status").orEmpty(),
                runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L))
        }
    }

    suspend fun respondToInvitation(id: String, accept: Boolean): Boolean =
        invokeWorldRpc("nexa_world_accept_invitation", "p_invitation_id", id, "p_accept", accept)

    private suspend fun invokeWorldRpc(
        function: String, idKey: String, id: String, decisionKey: String, approve: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty(idKey, id)
            addProperty(decisionKey, approve)
        }
        http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/rpc/$function", access
        ).post(http.jsonBody(body)).build()).getOrNull()?.successful == true
    }

    suspend fun setMemberRole(worldId: String, userId: String, role: CommunityRole): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        if (role == CommunityRole.OWNER) return@withContext false
        val body = JsonObject().apply { addProperty("role", role.name) }
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_members?world_id=eq.$worldId&user_id=eq.$userId", access
        ).header("Prefer", "return=representation").patch(http.jsonBody(body)).build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun removeMember(worldId: String, userId: String, ban: Boolean): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty("p_world_id",worldId)
            addProperty("p_user_id",userId)
            addProperty("p_ban",ban)
        }
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/rpc/nexa_world_remove_member",access
        ).post(http.jsonBody(body)).build()).getOrNull()
        response?.successful == true && response.body?.trim() == "true"
    }


    suspend fun comments(postId: String, limit: Int = 60, offset: Int = 0): List<WorldComment>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_post_comments?select=id,post_id,author_id,parent_id,body,created_at&post_id=eq.$postId&order=created_at.asc&limit=${limit.coerceIn(1,100)}&offset=${offset.coerceAtLeast(0)}", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val comments = rows(response.body)
        val authors = comments.mapNotNull { it.string("author_id") }.distinct()
        val profiles = if (authors.isNotEmpty()) {
            http.execute(http.authenticatedRequest(
                "${http.config.restUrl}/profiles?select=id,username,display_name,avatar_url&id=in.(${authors.joinToString(",")})", access
            ).get().build()).getOrNull()?.takeIf { it.successful }?.let { rows(it.body) } ?: emptyList()
        } else emptyList()
        val byId = profiles.associateBy { it.string("id") }
        comments.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val authorId = row.string("author_id") ?: return@mapNotNull null
            val profile = byId[authorId]
            val author = UserSummary(authorId, profile?.string("username") ?: authorId.take(8),
                profile?.string("display_name") ?: authorId.take(8), profile?.string("avatar_url"), AccountOrigin.REMOTE_ACCOUNT)
            WorldComment(id, postId, row.string("parent_id"), author,
                row.string("body").orEmpty(),
                runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L),
                authorId == userId)
        }
    }

    suspend fun addComment(postId: String, parentId: String?, content: String): Boolean = withContext(Dispatchers.IO) {
        if (content.trim().length !in 1..3000) return@withContext false
        val access = token() ?: return@withContext false
        val author = uid() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty("post_id", postId)
            addProperty("author_id", author)
            addProperty("body", content.trim())
            if (parentId != null) addProperty("parent_id", parentId)
        }
        http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_post_comments", access
        ).post(http.jsonBody(body)).build()).getOrNull()?.successful == true
    }

    suspend fun deleteComment(id: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_post_comments?id=eq.$id", access
        ).header("Prefer", "return=representation").delete().build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun reportPost(worldId: String, postId: String, reason: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val body = JsonObject().apply {
            addProperty("world_id", worldId)
            addProperty("post_id", postId)
            addProperty("reporter_id", userId)
            addProperty("reason", reason.trim().take(500))
        }
        http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_reports", access
        ).post(http.jsonBody(body)).build()).getOrNull()?.successful == true
    }

    suspend fun reports(worldId: String): List<WorldReport>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_reports?select=id,world_id,post_id,reporter_id,reason,created_at&world_id=eq.$worldId&order=created_at.desc&limit=100",access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        rows(response.body).mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            WorldReport(id,worldId,row.string("post_id"),row.string("reporter_id").orEmpty(),
                row.string("reason").orEmpty(),
                runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L))
        }
    }

    suspend fun dismissReport(reportId: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_reports?id=eq.$reportId",access
        ).header("Prefer","return=representation").delete().build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun events(worldId: String): List<CommunityEvent>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_events?select=id,title,starts_at,location&world_id=eq.$worldId&order=starts_at.asc&limit=100", access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val eventRows = rows(response.body)
        val eventIds = eventRows.mapNotNull { it.string("id") }
        val countsResponse = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/rpc/nexa_world_event_rsvp_counts?select=*", access
        ).get().build()).getOrNull()
        val counts = countsResponse?.takeIf { it.successful }?.let { rows(it.body) }
            ?.mapNotNull { row ->
                (row.string("event_id") ?: return@mapNotNull null) to
                    (row.get("attending_count")?.asInt ?: 0)
            }?.toMap().orEmpty()
        val userId = uid()
        val myRsvp = if (userId != null && eventIds.isNotEmpty()) {
            val rsvpResponse = http.execute(http.authenticatedRequest(
                "${http.config.restUrl}/nexa_world_event_rsvps?select=event_id&user_id=eq.$userId&event_id=in.(${eventIds.joinToString(",")})", access
            ).get().build()).getOrNull()
            rsvpResponse?.takeIf { it.successful }?.let { rows(it.body) }
                ?.mapNotNull { it.string("event_id") }?.toSet().orEmpty()
        } else emptySet()
        eventRows.mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            CommunityEvent(id,
                row.string("title").orEmpty(),
                runCatching { Instant.parse(row.string("starts_at")).toEpochMilli() }.getOrDefault(0L),
                row.string("location").orEmpty(),
                counts[id] ?: 0,
                id in myRsvp)
        }
    }

    suspend fun setEventAttendance(eventId: String, attending: Boolean): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val userId = uid() ?: return@withContext false
        val url = "${http.config.restUrl}/nexa_world_event_rsvps"
        val request = if (attending) {
            val body = JsonObject().apply {
                addProperty("event_id", eventId)
                addProperty("user_id", userId)
            }
            http.authenticatedRequest("$url?on_conflict=event_id,user_id", access)
                .header("Prefer", "resolution=ignore-duplicates")
                .post(http.jsonBody(body)).build()
        } else {
            http.authenticatedRequest("$url?event_id=eq.$eventId&user_id=eq.$userId", access)
                .delete().build()
        }
        http.execute(request).getOrNull()?.successful == true
    }

    suspend fun createEvent(worldId: String, title: String, location: String, startsAt: Long): Boolean =
        withContext(Dispatchers.IO) {
            val access = token() ?: return@withContext false
            val owner = uid() ?: return@withContext false
            val body = JsonObject().apply {
                addProperty("world_id", worldId)
                addProperty("creator_id", owner)
                addProperty("title", title.trim())
                addProperty("location", location.trim())
                addProperty("starts_at", Instant.ofEpochMilli(startsAt).toString())
            }
            http.execute(http.authenticatedRequest(
                "${http.config.restUrl}/nexa_world_events", access
            ).post(http.jsonBody(body)).build()).getOrNull()?.successful == true
        }

    suspend fun listSpaces(worldId: String): List<Space>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val result = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_spaces?select=*&world_id=eq.$worldId&order=created_at.desc&limit=100",access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!result.successful) return@withContext null
        rows(result.body).mapNotNull { row ->
            val id = row.string("id") ?: return@mapNotNull null
            val author = row.string("creator_id").orEmpty()
            val resources = row.get("resources")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { r -> runCatching {
                    val j = r.asJsonObject
                    SpaceResource(j.string("id").orEmpty(), j.string("title").orEmpty(),
                        j.string("description").orEmpty(),
                        runCatching { ResourceKind.valueOf(j.string("kind").orEmpty()) }.getOrDefault(ResourceKind.NOTE),
                        j.string("reference"))
                }.getOrNull() }.orEmpty()
            val challenges = row.get("challenges")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { r -> runCatching {
                    val j = r.asJsonObject
                    SpaceChallenge(j.string("id").orEmpty(), j.string("prompt").orEmpty())
                }.getOrNull() }.orEmpty()
            Space(id, worldId, row.string("title").orEmpty(), row.string("description").orEmpty(),
                runCatching { SpaceCategory.valueOf(row.string("category").orEmpty()) }.getOrDefault(SpaceCategory.DISCUSSION),
                author, author.take(8),
                runCatching { Instant.parse(row.string("created_at")).toEpochMilli() }.getOrDefault(0L),
                isMine = author == userId, isLocal = false,
                resources = resources, challenges = challenges)
        }
    }

    suspend fun createSpace(worldId: String, title: String, description: String, category: SpaceCategory): String? =
        withContext(Dispatchers.IO) {
            val access = token() ?: return@withContext null
            val userId = uid() ?: return@withContext null
            val body = JsonObject().apply {
                addProperty("world_id", worldId)
                addProperty("creator_id", userId)
                addProperty("title", title.trim())
                addProperty("description", description.trim())
                addProperty("category", category.name)
            }
            val response = http.execute(http.authenticatedRequest(
                "${http.config.restUrl}/nexa_world_spaces", access
            ).header("Prefer","return=representation").post(http.jsonBody(body)).build()).getOrNull()
                ?: return@withContext null
            if (!response.successful) return@withContext null
            rows(response.body).firstOrNull()?.string("id")
        }

    suspend fun updateSpace(space: Space): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val resourceJson = JsonArray().apply {
            space.resources.forEach { resource ->
                add(JsonObject().apply {
                    addProperty("id", resource.id)
                    addProperty("title", resource.title)
                    addProperty("description", resource.description)
                    addProperty("kind", resource.kind.name)
                    if (resource.reference != null) addProperty("reference", resource.reference)
                })
            }
        }
        val challengeJson = JsonArray().apply {
            space.challenges.forEach { challenge ->
                add(JsonObject().apply {
                    addProperty("id", challenge.id)
                    addProperty("prompt", challenge.prompt)
                })
            }
        }
        val body = JsonObject().apply {
            addProperty("title",space.title)
            addProperty("description",space.description)
            addProperty("category",space.category.name)
            add("resources",resourceJson)
            add("challenges",challengeJson)
        }
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_spaces?id=eq.${space.id}",access
        ).header("Prefer","return=representation").patch(http.jsonBody(body)).build()).getOrNull()
        response?.successful == true && response.body != "[]"
    }

    suspend fun deleteSpace(id: String): Boolean = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext false
        val response = http.execute(http.authenticatedRequest(
            "${http.config.restUrl}/nexa_world_spaces?id=eq.$id",access
        ).header("Prefer","return=representation").delete().build()).getOrNull()
        response?.successful == true && response.body != "[]"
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
            isNew = isNewWorld(runCatching {
                Instant.parse(row.string("created_at")).toEpochMilli()
            }.getOrDefault(0L)),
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
