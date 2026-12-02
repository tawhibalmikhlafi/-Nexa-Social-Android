package com.nexa.social.data.remote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseHttp

/** Both reaction tables inherit their target comment's existing RLS read permissions. */
internal enum class ReactionTarget(val table: String) {
    CLIP("clip_comment_reactions"),
    GROUP("group_comment_reactions")
}

internal data class CommentReactionSummary(
    val count: Int = 0,
    val mine: String? = null
)

/** Authenticated PostgREST gateway. Never uses the service role key or synthetic local counts. */
internal class NexaCommentReactions(private val http: SupabaseHttp) {
    private val validUuid = Regex("^[0-9a-fA-F-]{36}$")

    suspend fun load(
        target: ReactionTarget,
        ids: List<String>,
        token: String,
        uid: String?
    ): Map<String, CommentReactionSummary> {
        val commentIds = ids.distinct().filter { validUuid.matches(it) }
        if (commentIds.isEmpty()) return emptyMap()
        val filter = commentIds.joinToString(",")
        val request = http.authenticatedRequest(
            "${http.config.restUrl}/${target.table}?select=comment_id,user_id,emoji&comment_id=in.($filter)",
            token
        ).get().build()
        val response = http.execute(request).getOrNull() ?: return emptyMap()
        if (!response.successful) return emptyMap()
        val rows = runCatching { JsonParser.parseString(response.body).asJsonArray }.getOrNull()
            ?: return emptyMap()
        val aggregate = mutableMapOf<String, CommentReactionSummary>()
        rows.forEach { item ->
            val row = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val id = row.get("comment_id")?.asString ?: return@forEach
            val userId = row.get("user_id")?.asString
            val emoji = row.get("emoji")?.asString
            val previous = aggregate[id] ?: CommentReactionSummary()
            aggregate[id] = previous.copy(
                count = previous.count + 1,
                mine = if (uid != null && userId == uid) emoji else previous.mine
            )
        }
        return aggregate
    }

    suspend fun toggle(
        target: ReactionTarget,
        commentId: String,
        emoji: String,
        currentEmoji: String?,
        token: String,
        uid: String
    ): Boolean {
        if (!validUuid.matches(commentId) || emoji.isBlank() || emoji.length > 12) return false
        val request = if (emoji == currentEmoji) {
            http.authenticatedRequest(
                "${http.config.restUrl}/${target.table}?comment_id=eq.$commentId&user_id=eq.$uid",
                token
            ).delete().build()
        } else {
            val body = JsonObject().apply {
                addProperty("comment_id", commentId)
                addProperty("user_id", uid)
                addProperty("emoji", emoji)
            }
            http.authenticatedRequest("${http.config.restUrl}/${target.table}", token)
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(http.jsonBody(body)).build()
        }
        return http.execute(request).getOrNull()?.successful == true
    }
}
