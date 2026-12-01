package com.nexa.social.data.repository

import com.nexa.social.domain.model.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagePagingTest {
    private fun message(id: String, timestamp: Long, local: Boolean = false, text: String = id) =
        Message(
            id = id, conversationId = "chat", senderId = "sender",
            text = text, timestamp = timestamp, isRead = false,
            isMine = true, isLocal = local
        )

    @Test fun deduplicatesServerAndOptimisticVersions() {
        val sent = message("same-id", 101, text = "server")
        val pending = message("same-id", 100, local = true, text = "pending")
        val merged = mergeConversationMessagePages(emptyList(), listOf(sent), listOf(pending))
        assertEquals(1, merged.size)
        assertEquals("server", merged.single().text)
        assertFalse(merged.single().isLocal)
    }

    @Test fun freshServerPageSupersedesOlderCache() {
        val stale = message("m1", 100, text = "stale")
        val refreshed = message("m1", 100, text = "edited")
        val merged = mergeConversationMessagePages(listOf(stale), listOf(refreshed), emptyList())
        assertEquals("edited", merged.single().text)
    }

    @Test fun keepsPagesInChronologicalOrderAcrossTimestamps() {
        val older = listOf(message("c", 10), message("a", 10))
        val recent = listOf(message("new", 30), message("middle", 20))
        val merged = mergeConversationMessagePages(older, recent, emptyList())
        assertEquals(listOf("a", "c", "middle", "new"), merged.map { it.id })
    }

    @Test fun cursorNeverPointsToAnUnsentMessage() {
        val pending = message("pending", 1, local = true)
        assertEquals(null, oldestSyncedMessage(listOf(pending)))
        val a = message("a", 50)
        val b = message("b", 50)
        assertEquals("a", oldestSyncedMessage(listOf(pending, b, a))?.id)
    }

    @Test fun emptyHistoryProducesNoCursor() {
        assertTrue(mergeConversationMessagePages(emptyList(), emptyList(), emptyList()).isEmpty())
        assertEquals(null, oldestSyncedMessage(emptyList()))
    }
}
