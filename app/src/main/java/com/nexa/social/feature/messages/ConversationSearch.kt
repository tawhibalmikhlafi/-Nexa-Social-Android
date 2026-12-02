package com.nexa.social.feature.messages

import java.text.Normalizer

private val arabicMarks = Regex("[\u0610-\u061A\u0640\u064B-\u065F\u0670\u06D6-\u06ED]")
private val searchSpace = Regex("\\s+")

private fun normalizeConversationText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFC)
        .replace(arabicMarks, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace(searchSpace, " ")
        .trim()

internal fun conversationMatchIds(
    chronologicalMessages: List<Pair<String, String>>,
    query: String,
): List<String> {
    val needle = normalizeConversationText(query)
    if (needle.isEmpty()) return emptyList()
    return chronologicalMessages.mapNotNull { (id, text) ->
        id.takeIf { normalizeConversationText(text).contains(needle, ignoreCase = true) }
    }
}

internal fun adjacentConversationMatch(
    orderedIds: List<String>,
    currentId: String?,
    step: Int,
): String? {
    if (orderedIds.isEmpty()) return null
    val currentIndex = orderedIds.indexOf(currentId)
    if (currentIndex < 0) return orderedIds.last()
    return orderedIds[(currentIndex + step).mod(orderedIds.size)]
}
