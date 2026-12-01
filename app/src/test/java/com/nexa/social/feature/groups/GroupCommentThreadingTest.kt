package com.nexa.social.feature.groups

import com.nexa.social.domain.model.GroupComment
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupCommentThreadingTest {
    private fun comment(id: String, parent: String? = null, time: Long = 0L) =
        GroupComment(id, "post-id", "author-id", "Author", null,
            "comment", parent, time, null)

    @Test fun ordersNestedRepliesAtCorrectDepth() {
        val input = listOf(comment("third", "second", 3), comment("first", null, 1),
            comment("second", "first", 2), comment("other", null, 4))
        val result = threadComments(input)
        assertEquals(listOf("first", "second", "third", "other"),
            result.map { it.comment.id })
        assertEquals(listOf(0, 1, 2, 0), result.map { it.depth })
    }

    @Test fun recoversOrphansAndCyclesWithoutDroppingComments() {
        val input = listOf(comment("orphan", "missing"), comment("a", "b"),
            comment("b", "a"), comment("root"))
        val result = threadComments(input)
        assertEquals(input.size, result.size)
        assertEquals(input.map { it.id }.toSet(), result.map { it.comment.id }.toSet())
    }
    @Test fun boundsDeepRepliesForCompactLayout() {
        val input = (0..9).map { index ->
            comment("id$index", if (index == 0) null else "id${index - 1}", index.toLong())
        }
        val result = threadComments(input.reversed())
        assertEquals(10, result.size)
        assertEquals(5, result.last().depth)
    }

    @Test fun cyclesAndRepeatedIdsNeverDuplicateRows() {
        val input = listOf(comment("orphan", "missing"), comment("a", "b"),
            comment("b", "a"), comment("orphan", "missing"))
        val result = threadComments(input)
        assertEquals(3, result.size)
        assertEquals(setOf("orphan", "a", "b"), result.map { it.comment.id }.toSet())
    }

}
