package com.nexa.social.feature.messages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationSearchTest {
    @Test fun findsLoadedTextIgnoringCaseAndSpacing() {
        val messages = listOf("old" to "Hello  Nexa!", "other" to "Nexa", "new" to "hello nexa")
        assertEquals(listOf("old", "new"), conversationMatchIds(messages, " HELLO NEXA "))
        assertEquals(emptyList<String>(), conversationMatchIds(messages, "   "))
    }

    @Test fun findsArabicTextIgnoringDiacriticsAndAlefVariants() {
        val messages = listOf("1" to "أَهْلًا بك!", "2" to "كيف الحال؟")
        assertEquals(listOf("1"), conversationMatchIds(messages, "اهلا"))
    }

    @Test fun matchNavigationWrapsByIdAndHandlesAnEmptyList() {
        val ids = listOf("older", "current", "latest")
        assertEquals("latest", adjacentConversationMatch(ids, "older", -1))
        assertEquals("older", adjacentConversationMatch(ids, "latest", 1))
        assertEquals("latest", adjacentConversationMatch(ids, null, 1))
        assertNull(adjacentConversationMatch(emptyList(), null, 1))
    }
}
