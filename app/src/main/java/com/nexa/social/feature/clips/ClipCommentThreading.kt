package com.nexa.social.feature.clips

import com.nexa.social.domain.model.ClipComment

/** Nested reel replies remain chronological inside each thread, independent of root sorting. */
internal data class ThreadedClipComment(val comment: ClipComment, val depth: Int)

internal fun threadClipComments(comments: List<ClipComment>, newestFirst: Boolean): List<ThreadedClipComment> {
    if (comments.isEmpty()) return emptyList()
    val byId = comments.associateBy { it.id }
    val children = comments.groupBy { comment ->
        comment.parentId?.takeIf { it != comment.id && it in byId }
    }
    val roots = children[null].orEmpty().let { list ->
        if (newestFirst) list.sortedWith(compareByDescending<ClipComment> { it.createdAt }.thenBy { it.id })
        else list.sortedWith(compareBy<ClipComment> { it.createdAt }.thenBy { it.id })
    }
    val result = mutableListOf<ThreadedClipComment>()
    val visited = mutableSetOf<String>()
    fun append(comment: ClipComment, depth: Int) {
        if (!visited.add(comment.id)) return
        result.add(ThreadedClipComment(comment, depth.coerceAtMost(4)))
        children[comment.id].orEmpty().sortedWith(compareBy<ClipComment> { it.createdAt }.thenBy { it.id })
            .forEach { append(it, depth + 1) }
    }
    roots.forEach { append(it, 0) }
    // Orphaned/cyclic legacy rows must never disappear or cause an infinite loop.
    comments.filterNot { it.id in visited }.sortedBy { it.createdAt }.forEach { append(it, 0) }
    return result
}
