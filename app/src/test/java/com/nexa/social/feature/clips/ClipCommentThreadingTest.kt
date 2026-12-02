package com.nexa.social.feature.clips

import com.nexa.social.domain.model.ClipComment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipCommentThreadingTest {
    private fun comment(id: String, time: Long, parent: String? = null) =
        ClipComment(
            id = id, clipId = "clip", authorId = "user",
            authorName = "Author", authorAvatarUrl = null,
            content = id, createdAt = time, isAuthor = false,
            parentId = parent
        )

    @Test fun newestRootsKeepRepliesInThread() {
        val comments = listOf(
            comment("one", 10),
            comment("reply-one", 11, "one"),
            comment("two", 20),
            comment("reply-two", 21, "two"),
            comment("deep", 22, "reply-two")
        )
        val threaded = threadClipComments(comments, newestFirst = true)
        assertEquals(listOf("two", "reply-two", "deep", "one", "reply-one"),
            threaded.map { it.comment.id })
        assertEquals(listOf(0, 1, 2, 0, 1), threaded.map { it.depth })
    }

    @Test fun oldestOrderAndOrphanRemainsVisible() {
        val threaded = threadClipComments(
            listOf(comment("orphan", 4, "deleted-parent"), comment("first", 5),
                comment("child", 6, "first")), newestFirst = false
        )
        assertEquals(listOf("orphan", "first", "child"), threaded.map { it.comment.id })
    }

    @Test fun malformedCycleNeverDuplicatesOrHangs() {
        val threaded = threadClipComments(
            listOf(comment("left", 1, "right"), comment("right", 2, "left")),
            newestFirst = true
        )
        assertEquals(2, threaded.size)
        assertEquals(2, threaded.map { it.comment.id }.toSet().size)
        assertTrue(threaded.all { it.depth <= 4 })
    }
}
