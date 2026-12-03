package com.nexa.social.data.local

import com.nexa.social.core.storage.JsonFileStore
import com.nexa.social.data.sample.SampleData
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.Message
import com.nexa.social.domain.model.UserSummary

/** Persists conversations. Seeded once from local sample conversations. */
class MessageLocalDataSource(private val store: JsonFileStore) {

    private companion object {
        const val FILE = "conversations.json"
        const val OUTBOX_FILE = "message_outbox.json"
        const val ACTION_OUTBOX_FILE = "message_action_outbox.json"
        const val CONVERSATION_OUTBOX_FILE = "conversation_outbox.json"
        const val REMOTE_INBOX_CACHE_FILE = "remote_inbox_cache.json"
        const val REMOTE_MESSAGE_CACHE_FILE = "remote_message_cache.json"
    }

    fun seedIfEmpty() {
        if (!store.exists(FILE)) {
            store.writeList(FILE, SampleData.conversations)
        }
    }

    fun readConversations(): List<Conversation> {
        seedIfEmpty()
        return store.readList(FILE)
    }

    fun writeConversations(conversations: List<Conversation>) = store.writeList(FILE, conversations)

    fun readOutbox(): List<PendingMessage> = store.readList(OUTBOX_FILE)

    fun writeOutbox(messages: List<PendingMessage>) = store.writeList(OUTBOX_FILE, messages)

    fun readActionOutbox(): List<PendingMessageAction> = store.readList(ACTION_OUTBOX_FILE)

    fun writeActionOutbox(actions: List<PendingMessageAction>) = store.writeList(ACTION_OUTBOX_FILE, actions)
    fun readConversationOutbox(): List<PendingConversation> = store.readList(CONVERSATION_OUTBOX_FILE)
    fun writeConversationOutbox(items: List<PendingConversation>) = store.writeList(CONVERSATION_OUTBOX_FILE, items)

    /** Only metadata is cached; data from different signed-in accounts is never mixed. */
    @Synchronized
    fun readRemoteInbox(userId: String): List<Conversation> =
        store.readList<StoredRemoteInbox>(REMOTE_INBOX_CACHE_FILE)
            .firstOrNull { it.userId == userId }?.conversations.orEmpty()

    @Synchronized
    fun writeRemoteInbox(userId: String, conversations: List<Conversation>) {
        val previous = store.readList<StoredRemoteInbox>(REMOTE_INBOX_CACHE_FILE)
            .filterNot { it.userId == userId }
        val metadataOnly = conversations.map { it.copy(messages = emptyList()) }
        store.writeList(
            REMOTE_INBOX_CACHE_FILE,
            (previous + StoredRemoteInbox(userId, metadataOnly)).takeLast(3)
        )
    }

    /** Recent message bodies are kept only in app-private account-scoped storage. */
    @Synchronized
    fun readRemoteMessages(userId: String, conversationId: String): List<Message> =
        store.readList<StoredRemoteMessagePage>(REMOTE_MESSAGE_CACHE_FILE)
            .firstOrNull { it.userId == userId && it.conversationId == conversationId }
            ?.messages.orEmpty()

    @Synchronized
    fun writeRemoteMessages(userId: String, conversationId: String, messages: List<Message>) {
        val previous = store.readList<StoredRemoteMessagePage>(REMOTE_MESSAGE_CACHE_FILE)
            .filterNot { it.userId == userId && it.conversationId == conversationId }
        store.writeList(
            REMOTE_MESSAGE_CACHE_FILE,
            (previous + StoredRemoteMessagePage(userId, conversationId, messages.takeLast(50))).takeLast(30)
        )
    }

    @Synchronized
    fun removeCachedRemoteMessage(userId: String, conversationId: String, messageId: String) {
        val cache = store.readList<StoredRemoteMessagePage>(REMOTE_MESSAGE_CACHE_FILE)
        store.writeList(
            REMOTE_MESSAGE_CACHE_FILE,
            cache.map { entry ->
                if (entry.userId == userId && entry.conversationId == conversationId) {
                    entry.copy(messages = entry.messages.filterNot { it.id == messageId })
                } else entry
            }
        )
    }

    @Synchronized
    fun clearCachedRemoteConversation(userId: String, conversationId: String) {
        val cache = store.readList<StoredRemoteMessagePage>(REMOTE_MESSAGE_CACHE_FILE)
        store.writeList(
            REMOTE_MESSAGE_CACHE_FILE,
            cache.filterNot { it.userId == userId && it.conversationId == conversationId }
        )
    }
}


/** Durable text-message operation waiting for a Supabase connection. */
data class PendingMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val text: String,
    val createdAt: Long,
    val attachmentPath: String? = null,
    val localAttachmentUri: String? = null,
    val attachmentMime: String? = null,
    val attachmentName: String? = null,
    val replyToStoryId: String? = null,
    val replyToMessageId: String? = null,
    val uploadFailed: Boolean = false
)

/** Pending participant pair, created locally and replayed with the same conversation ID. */
data class PendingConversation(
    val id: String,
    val userId: String,
    val participant: UserSummary,
    val createdAt: Long
)

/** Durable, idempotent message mutation waiting for Supabase. */
data class PendingMessageAction(
    val id: String,
    val userId: String,
    val conversationId: String,
    val messageId: String,
    val action: String,
    val value: String?,
    val createdAt: Long
)

/** On-device cache entries are scoped by the owning Supabase account. */
private data class StoredRemoteInbox(val userId: String, val conversations: List<Conversation>)
private data class StoredRemoteMessagePage(
    val userId: String,
    val conversationId: String,
    val messages: List<Message>
)
