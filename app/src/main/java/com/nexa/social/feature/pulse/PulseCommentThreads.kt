package com.nexa.social.feature.pulse

import java.time.Instant
import java.time.OffsetDateTime

/** Flat, cycle-safe threads; comments whose parent is on another page remain visible. */
internal data class ThreadedPulseComment(
    val comment: PulseComment,
    val depth: Int,
    val replyTo: String?
)

internal fun threadPulseComments(
    comments: List<PulseComment>, popularFirst: Boolean = false
): List<ThreadedPulseComment> {
    val byId = comments.associateBy { it.id }
    val children = comments.groupBy { c ->
        c.parentId?.takeIf { it != c.id && byId.containsKey(it) }
    }
    val visited = mutableSetOf<String>()
    val output = mutableListOf<ThreadedPulseComment>()
    fun timestamp(value: String): Long = runCatching {
        Instant.parse(value).toEpochMilli()
    }.getOrElse {
        runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrDefault(0L)
    }
    val oldFirst = compareBy<PulseComment> { timestamp(it.createdAt) }.thenBy { it.id }
    val rootSort = if (popularFirst)
        compareByDescending<PulseComment> { it.reactionCount }.thenByDescending { timestamp(it.createdAt) }
    else compareByDescending<PulseComment> { timestamp(it.createdAt) }.thenBy { it.id }

    fun add(comment: PulseComment, depth: Int) {
        if (!visited.add(comment.id)) return
        output += ThreadedPulseComment(
            comment, depth.coerceAtMost(3),
            comment.parentId?.let { byId[it]?.displayName }
        )
        children[comment.id].orEmpty().sortedWith(oldFirst).forEach { add(it, depth + 1) }
    }
    children[null].orEmpty().sortedWith(rootSort).forEach { add(it, 0) }
    comments.filterNot { it.id in visited }.sortedWith(rootSort).forEach { add(it, 0) }
    return output
}
