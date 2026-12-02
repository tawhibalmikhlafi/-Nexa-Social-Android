package com.nexa.social.feature.pulse

import org.junit.Assert.assertEquals
import org.junit.Test

class PulseCommentThreadsTest {
    private fun item(id: String, day: String, parent: String? = null, likes: Int = 0) =
        PulseComment(id, "user", id, "u", "text", null, null, "2026-12-" + day + "T00:00:00Z",
            parentId = parent, reactionCount = likes)

    @Test fun latestRootsKeepRepliesNextToParent() {
        val list = listOf(item("a","01"), item("b","03"), item("reply","04","a"))
        assertEquals(listOf("b","a","reply"),threadPulseComments(list).map { it.comment.id })
        assertEquals(listOf(0,0,1),threadPulseComments(list).map { it.depth })
    }

    @Test fun popularSortAndOldestReplies() {
        val list = listOf(item("a","01",likes=8),item("b","03",likes=1),
            item("r2","05","a"),item("r1","04","a"))
        assertEquals(listOf("a","r1","r2","b"),
            threadPulseComments(list,popularFirst=true).map { it.comment.id })
    }

    @Test fun missingParentsAndCyclesDoNotHideComments() {
        val list = listOf(item("orphan","01","missing"),
            item("x","02","y"),item("y","03","x"))
        val threaded=threadPulseComments(list)
        assertEquals(3,threaded.size)
        assertEquals(3,threaded.map { it.comment.id }.toSet().size)
    }
}
