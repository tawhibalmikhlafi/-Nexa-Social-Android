package com.nexa.social.data.repository

import com.nexa.social.domain.model.Message

/**
 * Prefer the fresh server page over older cache and optimistic outbox rows.
 * Key by server/client message ID, preserving order for equal timestamps.
 */
internal fun mergeConversationMessagePages(
    older: List<Message>,
    recent: List<Message>,
    optimistic: List<Message>
): List<Message> =
    (recent + older + optimistic)
        .distinctBy { it.id }
        .sortedWith(compareBy<Message> { it.timestamp }.thenBy { it.id })

internal fun oldestSyncedMessage(messages: List<Message>): Message? =
    messages.filterNot { it.isLocal }
        .minWithOrNull(compareBy<Message> { it.timestamp }.thenBy { it.id })
