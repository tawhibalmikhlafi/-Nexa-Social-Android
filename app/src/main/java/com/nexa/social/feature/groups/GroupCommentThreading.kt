package com.nexa.social.feature.groups

import com.nexa.social.domain.model.GroupComment

internal data class ThreadedComment(val comment: GroupComment, val depth: Int)

/** Stable, cycle-safe depth-first view of comments, including orphan replies. */
internal fun threadComments(comments: List<GroupComment>, newestFirst: Boolean = false): List<ThreadedComment> {
    val byId = comments.associateBy { it.id }
    val children = comments
        .filter { it.parentId != null }
        .groupBy { it.parentId }
    val sorted = compareBy<GroupComment> { it.createdAt }.thenBy { it.id }
    val rootSort = if (newestFirst) compareByDescending<GroupComment> { it.createdAt }.thenBy { it.id }
        else sorted
    val seen = mutableSetOf<String>()
    val result = mutableListOf<ThreadedComment>()

    fun append(item: GroupComment, depth: Int) {
        if (!seen.add(item.id)) return
        result.add(ThreadedComment(item, depth.coerceAtMost(5)))
        children[item.id].orEmpty().sortedWith(sorted).forEach {
            append(it, (depth + 1).coerceAtMost(5))
        }
    }

    comments.filter { it.parentId == null || it.parentId !in byId }
        .sortedWith(rootSort).forEach { append(it, 0) }
    // Cycles or broken references must never make comments disappear.
    comments.sortedWith(sorted).forEach { append(it, 0) }
    return result
}
