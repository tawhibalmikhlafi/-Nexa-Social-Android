package com.nexa.social.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.string
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.WorldPrivacy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Authenticated server worlds; failures are not interpreted as empty data. */
class SupabaseWorldDataSource(
    private val http: SupabaseHttp,
    private val token: suspend () -> String?,
    private val uid: suspend () -> String?
) {
    private val endpoint get() = "${http.config.restUrl}/nexa_worlds"

    suspend fun list(): List<Community>? = withContext(Dispatchers.IO) {
        val access = token() ?: return@withContext null
        val userId = uid() ?: return@withContext null
        val response = http.execute(http.authenticatedRequest(
            "$endpoint?select=id,owner_id,name,description,category,privacy,rules,cover_url,created_at&order=created_at.desc&limit=200",
            access
        ).get().build()).getOrNull() ?: return@withContext null
        if (!response.successful) return@withContext null
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray }.getOrNull()
            ?: return@withContext null
        rows.mapNotNull { runCatching { mapWorld(it.asJsonObject, userId) }.getOrNull() }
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
            sampleMemberCount = 0,
            isJoinedLocally = owner == userId,
            isNew = false,
            channels = emptyList(),
            rules = rules,
            events = emptyList(),
            creatorId = owner,
            createdByMe = owner == userId,
            privacy = privacy
        )
    }
}
