package com.nexa.social.feature.groups

import com.nexa.social.domain.model.GroupComment
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupCommentThreadsTest {
    private fun item(id: String, parent: String? = null, at: Long = 0L) = GroupComment(
        id = id,
        postId = "post-1",
        authorId = "author-1",
        authorName = "Tester",
        authorAvatarUrl = null,
        content = id,
        parentId = parent,
        createdAt = at,
        editedAt = null,
    )

    @Test
    fun deepRepliesStayNextToParentAndAreIndented() {
        val comments = listOf(
            item("reply-2", "reply-1", 30),
            item("root", null, 10),
            item("reply-1", "root", 20),
            item("reply-3", "reply-2", 40),
        )
        val result = threadComments(comments)
        assertEquals(listOf("root", "reply-1", "reply-2", "reply-3"), result.map { it.comment.id })
        assertEquals(listOf(0, 1, 2, 3), result.map { it.depth })
    }

    @Test
    fun missingParentAndCyclesNeverDropOrRepeatComments() {
        val comments = listOf(
            item("orphan", "missing", 1),
            item("a", "b", 2),
            item("b", "a", 3),
            item("self", "self", 4),
        )
        val result = threadComments(comments)
        assertEquals(4, result.size)
        assertEquals(4, result.map { it.comment.id }.toSet().size)
        assertEquals("orphan", result.first().comment.id)
    }

    @Test
    fun newestSortKeepsRepliesNestedUnderTheirOwnRoot() {
        val comments = listOf(
            item("older", at = 10),
            item("older-reply", "older", 11),
            item("newer", at = 20),
        )
        val result = threadComments(comments, newestFirst = true)
        assertEquals(listOf("newer", "older", "older-reply"), result.map { it.comment.id })
        assertEquals(listOf(0, 0, 1), result.map { it.depth })
    }

    @Test
    fun repeatedTimestampsAreSortedByIdForStableRendering() {
        val result = threadComments(listOf(item("z"), item("a"), item("m")))
        assertEquals(listOf("a", "m", "z"), result.map { it.comment.id })
    }
}
