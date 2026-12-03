package com.nexa.social.data.repository

import android.content.Context
import android.net.Uri
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Ids
import com.nexa.social.core.common.Resource
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.sync.NexaOfflineSyncWorker
import com.nexa.social.data.local.MessageLocalDataSource
import com.nexa.social.data.local.PendingMessage
import com.nexa.social.data.local.PendingMessageAction
import com.nexa.social.data.local.PendingConversation
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.data.media.MediaStorage
import com.nexa.social.data.media.StoredMedia
import com.nexa.social.data.remote.SupabaseMessageDataSource
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.Message
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.repository.MessageRepository
import com.nexa.social.domain.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Message delivery is server-backed for Supabase accounts: messages are written to the
 * `messages` table and every participant polls the conversation while the screen is open.
 * Local accounts keep the device-only behaviour.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MessageRepositoryImpl(
    private val prefs: PreferenceStorage,
    private val local: MessageLocalDataSource,
    private val userRepository: UserRepository,
    private val mediaStorage: MediaStorage? = null,
    private val appContext: Context? = null,
    private val remote: SupabaseMessageDataSource? = null
) : MessageRepository {

    private val _conversations = MutableStateFlow(local.readConversations())

    private val pendingMessages = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    private val olderMessagePages = MutableStateFlow<Map<String, List<Message>>>(emptyMap())
    private val hiddenMessageIds = MutableStateFlow<Set<String>>(emptySet())
    private val outboxLock = kotlinx.coroutines.sync.Mutex()
    private val actionOutboxLock = kotlinx.coroutines.sync.Mutex()
    private val outbox = MutableStateFlow(local.readOutbox())
    private val actionOutbox = MutableStateFlow(local.readActionOutbox())
    private val conversationOutboxLock = kotlinx.coroutines.sync.Mutex()
    private val conversationOutbox = MutableStateFlow(local.readConversationOutbox())
    private var lastRemoteUid: String? = null
    init {
        val restored = outbox.value
        if (restored.isNotEmpty()) {
            pendingMessages.value = restored.groupBy { it.conversationId }.mapValues { (_, items) ->
                items.map { item ->
                    Message(
                        id = item.id, conversationId = item.conversationId, senderId = item.senderId,
                        text = item.text, timestamp = item.createdAt, isRead = true,
                        isMine = true, isLocal = true,
                        attachmentPath = item.attachmentPath ?: item.localAttachmentUri,
                        attachmentMime = item.attachmentMime,
                        attachmentName = item.attachmentName, replyToMessageId = item.replyToMessageId, replyToStoryId = item.replyToStoryId, deliveryFailed = item.uploadFailed
                    )
                }
            }
        }
    }


    private fun isRemote(session: SessionState): Boolean =
        session is SessionState.RemoteAccount && remote != null

    override fun observeConversations(): Flow<List<Conversation>> =
        prefs.session.flatMapLatest { session ->
            if (isRemote(session) && remote != null) {
                val remoteUid = (session as SessionState.RemoteAccount).userId
                if (lastRemoteUid != remoteUid) {
                    lastRemoteUid = remoteUid
                    olderMessagePages.value = emptyMap()
                    hiddenMessageIds.value = actionOutbox.value
                        .filter { it.userId == remoteUid && it.action in setOf("delete_me", "delete_all") }
                        .map { it.messageId }.toSet()
                    pendingMessages.value = outbox.value
                        .filter { it.senderId == remoteUid }
                        .groupBy { it.conversationId }
                        .mapValues { (_, items) ->
                            items.map { item ->
                                Message(
                                    id = item.id, conversationId = item.conversationId,
                                    senderId = item.senderId, text = item.text,
                                    timestamp = item.createdAt, isRead = true,
                                    isMine = true, isLocal = true,
                                    attachmentPath = item.attachmentPath ?: item.localAttachmentUri,
                                    attachmentMime = item.attachmentMime,
                                    attachmentName = item.attachmentName, replyToMessageId = item.replyToMessageId, replyToStoryId = item.replyToStoryId, deliveryFailed = item.uploadFailed
                                )
                            }
                        }
                }
                combine(
                    remote.observeConversations(remoteUid)
                        .distinctUntilChanged()
                        .onEach { latest ->
                            withContext(Dispatchers.IO) { local.writeRemoteInbox(remoteUid, latest) }
                        }
                        .onStart {
                            emit(withContext(Dispatchers.IO) { local.readRemoteInbox(remoteUid) })
                        },
                    pendingMessages,
                    prefs.pinnedConversationIds,
                    prefs.mutedConversationIds,
                    prefs.archivedConversationIds
                ) { list, pending, pinned, muted, archived ->
                    val mergedList = list.map { conversation ->
                        val extras = pending[conversation.id].orEmpty()
                        val known = conversation.messages.mapTo(HashSet()) { it.id }
                        val merged = conversation.messages + extras.filterNot { it.id in known }
                        val last = merged.maxByOrNull { it.timestamp }
                        conversation.copy(
                            messages = merged,
                            lastMessagePreview = last?.let { message ->
                                message.text.ifBlank { message.attachmentName.orEmpty() }
                            } ?: conversation.lastMessagePreview,
                            lastTimestamp = maxOf(conversation.lastTimestamp, last?.timestamp ?: 0L),
                            // The inbox holds pending outgoing messages only. Preserve the
                            // authoritative unread count calculated by Postgres for all history.
                            unreadCount = conversation.unreadCount,
                            pinnedLocally = conversation.id in pinned,
                            mutedLocally = conversation.id in muted,
                            archivedLocally = conversation.id in archived
                        )
                    }.toMutableList()
                    mergedList.sortedWith(
                        compareByDescending<Conversation> { it.pinnedLocally }
                            .thenByDescending { it.lastTimestamp }
                    )
                }.combine(conversationOutbox) { conversations, queuedConversations ->
                    val merged = conversations.toMutableList()
                    queuedConversations.filter { it.userId == remoteUid }.forEach { queued ->
                        if (merged.none { it.id == queued.id }) {
                            val messages = pendingMessages.value[queued.id].orEmpty()
                            val last = messages.maxByOrNull { it.timestamp }
                            merged += Conversation(
                                id = queued.id,
                                participant = queued.participant,
                                lastMessagePreview = last?.text.orEmpty(),
                                lastTimestamp = last?.timestamp ?: queued.createdAt,
                                unreadCount = 0,
                                messages = messages,
                                isLocalSample = false,
                                pinnedLocally = false,
                                mutedLocally = false,
                                archivedLocally = false
                            )
                        }
                    }
                    merged.sortedWith(compareByDescending<Conversation> { it.pinnedLocally }.thenByDescending { it.lastTimestamp })
                }
            } else {
                _conversations.asStateFlow().map { list ->
                    list.sortedWith(
                        compareByDescending<Conversation> { it.pinnedLocally }
                            .thenByDescending { it.lastTimestamp }
                    )
                }
            }
        }

    override fun observeConversation(id: String): Flow<Conversation?> =
        prefs.session.flatMapLatest { session ->
            if (session is SessionState.RemoteAccount && remote != null) {
                combine(
                    observeConversations(),
                    remote.observeMessages(session.userId, id)
                        .distinctUntilChanged()
                        .onEach { latest ->
                            val visible = latest.filterNot { it.id in hiddenMessageIds.value }
                            withContext(Dispatchers.IO) { local.writeRemoteMessages(session.userId, id, visible) }
                        }
                        .onStart {
                            emit(withContext(Dispatchers.IO) { local.readRemoteMessages(session.userId, id) })
                        },
                    olderMessagePages,
                    hiddenMessageIds
                ) { inbox, recent, history, hidden ->
                    inbox.firstOrNull { it.id == id }?.let { conversation ->
                        // Keep unsent messages visible; deduplicate across history, recent page and outbox.
                        val merged = mergeConversationMessagePages(history[id].orEmpty(), recent, conversation.messages)
                            .filterNot { it.id in hidden }
                        conversation.copy(messages = merged)
                    }
                }
            } else {
                observeConversations().map { list -> list.firstOrNull { it.id == id } }
            }
        }

    override suspend fun searchConversationIds(query: String): Set<String> {
        val session = prefs.session.first()
        return if (session is SessionState.RemoteAccount && remote != null) {
            remote.findConversationIdsContaining(query)
        } else {
            _conversations.value.filter { conversation ->
                conversation.messages.any { it.text.contains(query, ignoreCase = true) }
            }.map { it.id }.toSet()
        }
    }

    /** Returns the number of older messages loaded, or -1 for a network failure. */
    override suspend fun loadOlderMessages(conversationId: String): Int {
        val session = prefs.session.first() as? SessionState.RemoteAccount ?: return 0
        val store = remote ?: return 0
        val onDisk = withContext(Dispatchers.IO) {
            local.readRemoteMessages(session.userId, conversationId)
        }
        val loaded = olderMessagePages.value[conversationId].orEmpty() +
            store.cachedMessages(session.userId, conversationId) + onDisk
        val oldest = oldestSyncedMessage(loaded) ?: return 0
        val page = store.loadMessagesBefore(session.userId, conversationId, oldest) ?: return -1
        olderMessagePages.update { current ->
            val merged = mergeConversationMessagePages(current[conversationId].orEmpty(), page, emptyList())
            current + (conversationId to merged)
        }
        return page.size
    }

    override suspend fun sendMessage(
        conversationId: String,
        text: String,
        attachmentUri: String?
    ): Resource<Message> = sendInternal(conversationId,text,attachmentUri,null)

    override suspend fun sendReply(conversationId:String,text:String,attachmentUri:String?,replyToMessageId:String):Resource<Message> =
        sendInternal(conversationId,text,attachmentUri,replyToMessageId)

    private suspend fun sendInternal(conversationId:String,text:String,attachmentUri:String?,replyToMessageId:String?):Resource<Message> {
        if (text.isBlank() && attachmentUri.isNullOrBlank()) {
            return Resource.Failure(FailureReason.REQUIRED)
        }
        val session = prefs.session.first()
        val senderId = when (session) {
            is SessionState.LocalAccount -> session.userId
            is SessionState.RemoteAccount -> session.userId
            else -> return Resource.Failure(FailureReason.REQUIRES_ACCOUNT)
        }
        val clientMessageId = Ids.newId()
        val storedAttachment = if (!attachmentUri.isNullOrBlank()) {
            when (session) {
                is SessionState.RemoteAccount -> {
                    if(mediaStorage==null||remote==null)return Resource.Failure(FailureReason.NOT_CONFIGURED)
                    val backup = copyLocalAttachment(attachmentUri) ?: return Resource.Failure(FailureReason.UNSUPPORTED_FILE)
                    if(!isSupportedChatAttachment(backup.mimeType,backup.sizeBytes)){
                        deleteLocalAttachment(backup.path)
                        return Resource.Failure(if(backup.sizeBytes>25L*1024L*1024L)FailureReason.FILE_TOO_LARGE else FailureReason.UNSUPPORTED_FILE)
                    }
                    val item=PendingMessage(clientMessageId,conversationId,senderId,text.trim(),System.currentTimeMillis(),localAttachmentUri=backup.path,attachmentMime=backup.mimeType,attachmentName=backup.displayName,replyToMessageId=replyToMessageId)
                    // Persist before network work. The WorkManager worker owns the upload and the same client ID.
                    val optimistic=Message(clientMessageId,conversationId,senderId,text.trim(),item.createdAt,true,true,true,backup.path,backup.mimeType,backup.displayName,replyToMessageId=replyToMessageId)
                    withContext(kotlinx.coroutines.NonCancellable){
                        enqueue(item)
                        pendingMessages.update{current->current+(conversationId to (current[conversationId].orEmpty().filterNot{it.id==optimistic.id}+optimistic).takeLast(50))}
                    }
                    return Resource.Success(optimistic)
                }
                else -> copyLocalAttachment(attachmentUri) ?: return Resource.Failure(FailureReason.UNSUPPORTED_FILE)
            }
        } else null
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val sent = remoteStore.sendMessage(
                conversationId = conversationId,
                senderId = senderId,
                text = text,
                attachmentPath = storedAttachment?.path,
                attachmentMime = storedAttachment?.mimeType,
                attachmentName = storedAttachment?.displayName,
                messageId = clientMessageId,
                replyToMessageId = replyToMessageId
            )
            if (sent == null) {
                val item = PendingMessage(clientMessageId, conversationId, senderId, text.trim(), System.currentTimeMillis(), attachmentPath = storedAttachment?.path, attachmentMime = storedAttachment?.mimeType, attachmentName = storedAttachment?.displayName, replyToMessageId = replyToMessageId)
                enqueue(item)
                val optimistic = Message(clientMessageId, conversationId, senderId, text.trim(), item.createdAt, true, true, true, storedAttachment?.path, storedAttachment?.mimeType, storedAttachment?.displayName, replyToMessageId = replyToMessageId)
                pendingMessages.update { current -> current + (conversationId to (current[conversationId].orEmpty() + optimistic).takeLast(50)) }
                return Resource.Success(optimistic)
            }
            pendingMessages.update { pending ->
                val current = pending[conversationId].orEmpty()
                pending + (conversationId to (current.filterNot { it.id == sent.id } + sent).takeLast(50))
            }
            remoteStore.refresh()
            return Resource.Success(sent)
        }
        val message = Message(
            id = Ids.newId(),
            conversationId = conversationId,
            senderId = senderId,
            text = text.trim(),
            timestamp = System.currentTimeMillis(),
            isRead = true,
            isMine = true,
            isLocal = true,
            attachmentPath = storedAttachment?.path,
            attachmentMime = storedAttachment?.mimeType,
            attachmentName = storedAttachment?.displayName,
            replyToMessageId = replyToMessageId
        )
        _conversations.value = _conversations.value.map { conversation ->
            if (conversation.id != conversationId) conversation
            else conversation.copy(
                messages = conversation.messages + message,
                lastMessagePreview = message.text.ifBlank {
                    message.attachmentName.orEmpty()
                },
                lastTimestamp = message.timestamp
            )
        }
        persist()
        return Resource.Success(message)
    }

    override suspend fun retryMessage(conversationId:String,id:String):Boolean {
        val session=prefs.session.first() as? SessionState.RemoteAccount?:return false
        outboxLock.lock()
        try{
            val item=outbox.value.firstOrNull{it.id==id&&it.conversationId==conversationId&&it.senderId==session.userId}?:return false
            val next=outbox.value.map{if(it.id==item.id)it.copy(uploadFailed=false)else it}
            withContext(Dispatchers.IO){local.writeOutbox(next)}
            outbox.value=next
            pendingMessages.update{current->current.mapValues{(_,list)->list.map{m->if(m.id==id)m.copy(deliveryFailed=false)else m}}}
            scheduleOfflineSync()
            return true
        }finally{outboxLock.unlock()}
    }
    override suspend fun scheduledMessage(conversationId:String,op:String,text:String?,at:String?,id:String?):com.google.gson.JsonElement? {
        if(prefs.session.first() !is SessionState.RemoteAccount)return null
        return remote?.scheduledMessage(conversationId,op,text,at,id)
    }
    override suspend fun chatExtended(op:String,args:com.google.gson.JsonObject):com.google.gson.JsonElement? {
        if(prefs.session.first() !is SessionState.RemoteAccount)return null
        return remote?.chatExtended(op,args)
    }
    override suspend fun exchangeActivity(conversationId:String,state:String?):String? {
        val session=prefs.session.first()
        if(session !is SessionState.RemoteAccount)return null
        return remote?.exchangeActivity(conversationId,state)
    }
    override suspend fun resolveAttachmentUrl(message: Message): String? {
        val path = message.attachmentPath ?: return null
        if (path.contains("://")) return path
        val storage = mediaStorage ?: return null
        return when (val result = storage.signedUrl(MediaBucket.MESSAGES, path)) {
            is Resource.Success -> result.data
            is Resource.Failure -> null
            Resource.Loading -> null
        }
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String): Boolean {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            return runCatching { remoteStore.deleteMessage(messageId) }.getOrDefault(false)
        }
        val conversation = _conversations.value.firstOrNull { it.id == conversationId } ?: return false
        val message = conversation.messages.firstOrNull { it.id == messageId } ?: return false
        if (!message.isMine) return false
        message.attachmentPath?.let { path ->
            if (path.contains("://")) {
                deleteLocalAttachment(path)
            } else {
                mediaStorage?.deleteObject(MediaBucket.MESSAGES, path)
            }
        }
        val remaining = conversation.messages.filterNot { it.id == messageId }
        val last = remaining.maxByOrNull { it.timestamp }
        _conversations.value = _conversations.value.map {
            if (it.id != conversationId) it
            else it.copy(
                messages = remaining,
                lastMessagePreview = last?.text ?: "",
                lastTimestamp = last?.timestamp ?: it.lastTimestamp
            )
        }
        persist()
        return true
    }

    override suspend fun deleteConversationForMe(conversationId: String): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            val deleted = runCatching {
                remoteStore.deleteConversationForMe(conversationId, uid)
            }.getOrDefault(false)
            if (deleted) {
                withContext(Dispatchers.IO) { local.clearCachedRemoteConversation(uid, conversationId) }
                remoteStore.refresh()
            }
            return if (deleted) Resource.Success(Unit) else Resource.Failure(FailureReason.NETWORK)
        }
        val existed = _conversations.value.any { it.id == conversationId }
        if (!existed) return Resource.Failure(FailureReason.GENERIC)
        _conversations.value = _conversations.value.filterNot { it.id == conversationId }
        persist()
        return Resource.Success(Unit)
    }

    override suspend fun deleteOwnConversationMessages(conversationId: String): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (session is SessionState.RemoteAccount && remoteStore != null) {
            val ok = runCatching { remoteStore.deleteOwnConversationMessages(conversationId) }.getOrDefault(false)
            if (ok) {
                withContext(Dispatchers.IO) {
                    local.clearCachedRemoteConversation(session.userId, conversationId)
                }
                remoteStore.refresh()
            }
            return if (ok) Resource.Success(Unit) else Resource.Failure(FailureReason.NETWORK)
        }
        val conversation = _conversations.value.firstOrNull { it.id == conversationId }
            ?: return Resource.Failure(FailureReason.GENERIC)
        _conversations.value = _conversations.value.map {
            if (it.id != conversationId) it
            else it.copy(messages = conversation.messages.filterNot { message -> message.isMine })
        }
        persist()
        return Resource.Success(Unit)
    }

    override suspend fun editMessage(messageId: String, text: String): Resource<Unit> {
        if (text.isBlank()) return Resource.Failure(FailureReason.REQUIRED)
        val session = prefs.session.first()
        val remoteStore = remote
        if (session is SessionState.RemoteAccount && remoteStore != null) {
            val updated = runCatching { remoteStore.editMessage(messageId, text) }.getOrDefault(false)
            if (!updated) {
                enqueueAction(session.userId, messageId, "edit", text.trim())
                return Resource.Success(Unit)
            }
            removeQueuedAction(session.userId, messageId, "edit")
            pendingMessages.update { pending ->
                pending.mapValues { (_, list) ->
                    list.map { if (it.id == messageId) it.copy(text = text.trim()) else it }
                }
            }
            return Resource.Success(Unit)
        }
        var found = false
        _conversations.value = _conversations.value.map { conversation ->
            val message = conversation.messages.firstOrNull { it.id == messageId }
            if (message == null || !message.isMine) return@map conversation
            found = true
            conversation.copy(
                messages = conversation.messages.map {
                    if (it.id == messageId) {
                        it.copy(text = text.trim(), editedAt = System.currentTimeMillis())
                    } else {
                        it
                    }
                }
            )
        }
        if (!found) return Resource.Failure(FailureReason.PERMISSION_DENIED)
        persist()
        return Resource.Success(Unit)
    }

    override suspend fun deleteMessageForMe(
        conversationId: String,
        messageId: String
    ): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            if (cancelQueuedMessage(uid, messageId)) return Resource.Success(Unit)
            hiddenMessageIds.update { it + messageId }
            withContext(Dispatchers.IO) {
                local.removeCachedRemoteMessage(uid, conversationId, messageId)
            }
            val deleted = runCatching { remoteStore.deleteForMe(messageId, uid) }
                .getOrDefault(false)
            if (!deleted) {
                enqueueAction(uid, messageId, "delete_me", null)
                return Resource.Success(Unit)
            }
            removeQueuedAction(uid, messageId, "delete_me")
            pendingMessages.update { pending ->
                pending.mapValues { (_, list) -> list.filterNot { it.id == messageId } }
            }
            return Resource.Success(Unit)
        }
        removeLocalMessage(conversationId, messageId) ?: return Resource.Failure(FailureReason.GENERIC)
        return Resource.Success(Unit)
    }

    override suspend fun deleteMessageForEveryone(
        conversationId: String,
        messageId: String
    ): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            if (cancelQueuedMessage(uid, messageId)) return Resource.Success(Unit)
            hiddenMessageIds.update { it + messageId }
            withContext(Dispatchers.IO) {
                local.removeCachedRemoteMessage(uid, conversationId, messageId)
            }
            val deleted = runCatching { remoteStore.deleteForEveryone(messageId) }
                .getOrDefault(false)
            if (!deleted) {
                enqueueAction((session as SessionState.RemoteAccount).userId, messageId, "delete_all", null)
                return Resource.Success(Unit)
            }
            removeQueuedAction((session as SessionState.RemoteAccount).userId, messageId, "delete_all")
            pendingMessages.update { pending ->
                pending.mapValues { (_, list) -> list.filterNot { it.id == messageId } }
            }
            return Resource.Success(Unit)
        }
        removeLocalMessage(conversationId, messageId, requireMine = true)
            ?: return Resource.Failure(FailureReason.PERMISSION_DENIED)
        return Resource.Success(Unit)
    }

    override suspend fun reactToMessage(messageId: String, emoji: String): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            val reacted = runCatching { remoteStore.reactToMessage(messageId, uid, emoji) }
                .getOrDefault(false)
            if (!reacted) enqueueAction(uid, messageId, "react", emoji) else removeQueuedAction(uid, messageId, "react")
            return Resource.Success(Unit)
        }
        return Resource.Failure(FailureReason.NOT_CONFIGURED)
    }

    override suspend fun unreactToMessage(messageId: String): Resource<Unit> {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            val removed = runCatching { remoteStore.unreactToMessage(messageId, uid) }
                .getOrDefault(false)
            if (!removed) enqueueAction(uid, messageId, "unreact", null) else removeQueuedAction(uid, messageId, "unreact")
            return Resource.Success(Unit)
        }
        return Resource.Failure(FailureReason.NOT_CONFIGURED)
    }

    override suspend fun sendStoryReply(
        recipientId: String,
        storyId: String,
        storyPreview: String,
        text: String
    ): Resource<Unit> {
        if (text.isBlank()) return Resource.Failure(FailureReason.REQUIRED)
        val sessionState = prefs.session.first()
        val body = buildString {
            if (storyPreview.isNotBlank()) { append("↩ "); append(storyPreview.trim().take(80)); append('\n') }
            append(text.trim().take(3900))
        }
        if (sessionState !is SessionState.RemoteAccount) {
            if (sessionState !is SessionState.LocalAccount) return Resource.Failure(FailureReason.REQUIRES_ACCOUNT)
            val conversation = _conversations.value.firstOrNull { it.participant.id == recipientId }
                ?: startConversation(recipientId)
                ?: return Resource.Failure(FailureReason.GENERIC)
            return when (sendMessage(conversation.id, body)) {
                is Resource.Success -> Resource.Success(Unit)
                is Resource.Failure -> Resource.Failure(FailureReason.NETWORK)
                Resource.Loading -> Resource.Loading
            }
        }
        val session = sessionState
        val conversation = startConversation(recipientId)
            ?: return Resource.Failure(FailureReason.GENERIC)
        val id = Ids.newId()
        val sent = remote?.sendMessage(
            conversationId = conversation.id, senderId = session.userId, text = body,
            attachmentPath = null, attachmentMime = null, attachmentName = null,
            replyToStoryId = storyId, messageId = id
        )
        if (sent == null) {
            val queued = PendingMessage(
                id, conversation.id, session.userId, body, System.currentTimeMillis(),
                replyToStoryId = storyId
            )
            enqueue(queued)
            val optimistic = Message(
                id, conversation.id, session.userId, body, queued.createdAt, true, true, true,
                replyToStoryId = storyId
            )
            pendingMessages.update { current ->
                current + (conversation.id to (current[conversation.id].orEmpty() + optimistic).takeLast(50))
            }
        } else {
            pendingMessages.update { current ->
                current + (conversation.id to (current[conversation.id].orEmpty() + sent).takeLast(50))
            }
        }
        return Resource.Success(Unit)
    }

    private fun scheduleOfflineSync() {
        appContext?.let { NexaOfflineSyncWorker.schedule(it) }
    }

    private suspend fun removeLocalMessage(
        conversationId: String,
        messageId: String,
        requireMine: Boolean = false
    ): Message? {
        val conversation = _conversations.value.firstOrNull { it.id == conversationId }
            ?: return null
        val message = conversation.messages.firstOrNull { it.id == messageId } ?: return null
        if (requireMine && !message.isMine) return null
        message.attachmentPath?.let { path ->
            if (path.contains("://")) {
                deleteLocalAttachment(path)
            } else {
                mediaStorage?.deleteObject(MediaBucket.MESSAGES, path)
            }
        }
        val remaining = conversation.messages.filterNot { it.id == messageId }
        val last = remaining.maxByOrNull { it.timestamp }
        _conversations.value = _conversations.value.map {
            if (it.id != conversationId) it
            else it.copy(
                messages = remaining,
                lastMessagePreview = last?.text ?: "",
                lastTimestamp = last?.timestamp ?: it.lastTimestamp
            )
        }
        persist()
        return message
    }

    override suspend fun setPinned(id: String, pinned: Boolean) {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            prefs.setPinnedConversationIds(toggle(prefs.pinnedConversationIds.first(), id, pinned))
            return
        }
        updateConversation(id) { it.copy(pinnedLocally = pinned) }
    }

    override suspend fun setMuted(id: String, muted: Boolean) {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            prefs.setMutedConversationIds(toggle(prefs.mutedConversationIds.first(), id, muted))
            return
        }
        updateConversation(id) { it.copy(mutedLocally = muted) }
    }

    override suspend fun setArchived(id: String, archived: Boolean) {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            prefs.setArchivedConversationIds(
                toggle(prefs.archivedConversationIds.first(), id, archived)
            )
            return
        }
        updateConversation(id) { it.copy(archivedLocally = archived) }
    }

    private fun toggle(ids: Set<String>, id: String, enabled: Boolean): Set<String> =
        if (enabled) ids + id else ids - id

    private suspend fun updateConversation(id: String, transform: (Conversation) -> Conversation) {
        _conversations.value = _conversations.value.map { if (it.id == id) transform(it) else it }
        persist()
    }

    override suspend fun markConversationRead(id: String) {
        val session = prefs.session.first()
        val remoteStore = remote
        if (isRemote(session) && remoteStore != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            if (!remoteStore.markRead(id, uid)) enqueueConversationAction(uid, id)
            return
        }
        _conversations.value = _conversations.value.map { conversation ->
            if (conversation.id != id) conversation
            else conversation.copy(
                unreadCount = 0,
                messages = conversation.messages.map { it.copy(isRead = true) }
            )
        }
        persist()
    }

    override suspend fun startConversation(participantId: String): Conversation? {
        val session = prefs.session.first()
        val user = userRepository.getUser(participantId) ?: return null
        val participant = UserSummary.from(user)
        if (isRemote(session) && remote != null) {
            val uid = (session as SessionState.RemoteAccount).userId
            val queued = conversationOutbox.value.firstOrNull { it.userId == uid && it.participant.id == participantId }
            val localId = queued?.id ?: Ids.newId()
            val conversationId = remote.startConversation(uid, participantId, localId)
            val id = conversationId ?: localId
            if (conversationId == null && queued == null) enqueueConversation(PendingConversation(id, uid, participant, System.currentTimeMillis()))
            else if (conversationId != null) removeQueuedConversation(localId)
            return Conversation(
                id = id, participant = participant, lastMessagePreview = "",
                lastTimestamp = System.currentTimeMillis(), unreadCount = 0,
                messages = emptyList(), isLocalSample = false
            )
        }
        val conversation = Conversation(
            id = Ids.newId(), participant = participant, lastMessagePreview = "",
            lastTimestamp = System.currentTimeMillis(), unreadCount = 0,
            messages = emptyList(), isLocalSample = false
        )
        _conversations.value = listOf(conversation) + _conversations.value
        persist()
        return conversation
    }

    private suspend fun enqueueConversation(item: PendingConversation) {
        conversationOutboxLock.lock()
        try {
            val next = conversationOutbox.value.filterNot { it.userId == item.userId && it.participant.id == item.participant.id } + item
            conversationOutbox.value = next
            withContext(Dispatchers.IO) { local.writeConversationOutbox(next) }
            scheduleOfflineSync()
        } finally { conversationOutboxLock.unlock() }
    }

    private suspend fun removeQueuedConversation(id: String) {
        conversationOutboxLock.lock()
        try {
            val next = conversationOutbox.value.filterNot { it.id == id }
            conversationOutbox.value = next
            withContext(Dispatchers.IO) { local.writeConversationOutbox(next) }
        } finally { conversationOutboxLock.unlock() }
    }


    private val acceptedRequestIds = MutableStateFlow<Set<String>>(emptySet())

    override suspend fun setStarred(messageId: String, starred: Boolean): Resource<Unit> {
        val session = prefs.session.first()
        if (session is SessionState.RemoteAccount && remote != null) {
            val action = if (starred) "star" else "unstar"
            val success = remote.setStarred(messageId, session.userId, starred)
            if (success) removeQueuedAction(session.userId, messageId, action)
            else enqueueAction(session.userId, messageId, action, null)
            remote.refresh()
            return Resource.Success(Unit)
        }
        var found = false
        _conversations.value = _conversations.value.map { conversation ->
            if (conversation.messages.none { it.id == messageId }) return@map conversation
            found = true
            conversation.copy(messages = conversation.messages.map { if (it.id == messageId) it.copy(isStarred = starred) else it })
        }
        if (!found) return Resource.Failure(FailureReason.GENERIC)
        persist()
        return Resource.Success(Unit)
    }

    override fun observeStarredMessages(): Flow<List<Message>> =
        prefs.session.flatMapLatest { session ->
            if (session is SessionState.RemoteAccount && remote != null) {
                remote.observeStarredMessages(session.userId).onStart { emit(emptyList()) }
            } else {
                observeConversations().map { list ->
                    list.flatMap { it.messages }.filter { it.isStarred }.sortedByDescending { it.timestamp }
                }
            }
        }

    override fun observeMessageRequests(): Flow<List<Conversation>> =
        combine(observeConversations(), acceptedRequestIds, actionOutbox) { conversations, resolved, actions ->
            val locallyResolved = resolved + actions.filter {
                it.action == "accept_request" || it.action == "reject_request"
            }.map { it.conversationId }
            conversations.filter { it.id !in locallyResolved && it.unreadCount > 0 }
        }

    override suspend fun acceptMessageRequest(conversationId: String): Resource<Unit> {
        val session = prefs.session.first()
        if (session is SessionState.RemoteAccount && remote != null) {
            acceptedRequestIds.update { it + conversationId }
            if (remote.setMessageRequestStatus(conversationId, session.userId, "accepted")) {
                removeQueuedConversationAction(session.userId, conversationId, "accept_request")
            } else {
                enqueueConversationAction(session.userId, conversationId, "accept_request")
            }
            return Resource.Success(Unit)
        }
        acceptedRequestIds.update { it + conversationId }
        return Resource.Success(Unit)
    }

    override suspend fun rejectMessageRequest(conversationId: String): Resource<Unit> {
        val session = prefs.session.first()
        acceptedRequestIds.update { it + conversationId }
        if (session is SessionState.RemoteAccount && remote != null) {
            if (remote.setMessageRequestStatus(conversationId, session.userId, "rejected")) {
                removeQueuedConversationAction(session.userId, conversationId, "reject_request")
            } else {
                enqueueConversationAction(session.userId, conversationId, "reject_request")
            }
        }
        return Resource.Success(Unit)
    }

    override suspend fun refresh() {
        val session = prefs.session.first()
        if (session is SessionState.RemoteAccount && remote != null) {
            remote.getResolvedMessageRequestIds(session.userId)?.let { acceptedRequestIds.value = it }
        }
        try { drainOutbox() } finally { remote?.refresh() }
    }

    /** Cancel an unsent message under the same lock as the retry worker. */
    private suspend fun cancelQueuedMessage(userId: String, messageId: String): Boolean {
        var localAttachment: String? = null
        outboxLock.lock()
        try {
            val queued = outbox.value.firstOrNull { it.id == messageId && it.senderId == userId }
                ?: return false
            localAttachment = queued.localAttachmentUri
            val remaining = outbox.value.filterNot { it.id == messageId }
            outbox.value = remaining
            withContext(Dispatchers.IO) { local.writeOutbox(remaining) }
        } finally {
            outboxLock.unlock()
        }
        localAttachment?.let { deleteLocalAttachment(it) }
        pendingMessages.update { current ->
            current.mapValues { (_, list) -> list.filterNot { it.id == messageId } }
        }
        return true
    }

    private suspend fun enqueue(item: PendingMessage) {
        outboxLock.lock()
        try {
            val next = outbox.value.filterNot { it.id == item.id } + item
            withContext(Dispatchers.IO) { local.writeOutbox(next) }
            outbox.value = next
            scheduleOfflineSync()
        } finally {
            outboxLock.unlock()
        }
    }

    private suspend fun drainOutbox() {
        val store = remote ?: return
        val session = prefs.session.first() as? SessionState.RemoteAccount ?: return
        for (item in conversationOutbox.value.filter { it.userId == session.userId }) {
            val created = store.startConversation(session.userId, item.participant.id, item.id)
            if (created == null) break
            removeQueuedConversation(item.id)
        }
        drainMessageActions(store, session.userId)
        // Serialize the entire send with cancellation. A cancelled item must never be sent later.
        for (snapshot in outbox.value.filter { it.senderId == session.userId && !it.uploadFailed }) {
            outboxLock.lock()
            try {
                var queued = outbox.value.firstOrNull { it.id == snapshot.id && it.senderId == session.userId }
                    ?: continue
                val localAttachmentUri = queued.localAttachmentUri
                if (localAttachmentUri != null) {
                    val storage = mediaStorage ?: continue
                    val uploaded = storage.uploadAttachment(localAttachmentUri, "${session.userId}/${queued.id}")
                    if(uploaded !is Resource.Success){
                        if(uploaded is Resource.Failure && uploaded.reason in setOf(FailureReason.FILE_TOO_LARGE,FailureReason.UNSUPPORTED_FILE,FailureReason.PERMISSION_DENIED,FailureReason.NOT_CONFIGURED,FailureReason.OPERATION_NOT_ALLOWED)){
                            val failed=outbox.value.map{if(it.id==queued.id)it.copy(uploadFailed=true)else it}
                            withContext(Dispatchers.IO){local.writeOutbox(failed)}
                            outbox.value=failed
                            pendingMessages.update{current->current.mapValues{(_,list)->list.map{m->if(m.id==queued.id)m.copy(deliveryFailed=true)else m}}}
                        }
                        continue
                    }
                    queued = queued.copy(
                        attachmentPath = uploaded.data.path,
                        localAttachmentUri = null,
                        attachmentMime = uploaded.data.mimeType,
                        attachmentName = uploaded.data.displayName
                    )
                    val staged = outbox.value.map { if (it.id == queued.id) queued else it }
                    outbox.value = staged
                    withContext(Dispatchers.IO) { local.writeOutbox(staged) }
                    deleteLocalAttachment(localAttachmentUri)
                }
                val sent = runCatching {
                    store.sendMessage(
                        conversationId = queued.conversationId, senderId = queued.senderId,
                        text = queued.text, attachmentPath = queued.attachmentPath, attachmentMime = queued.attachmentMime,
                        attachmentName = queued.attachmentName, replyToStoryId = queued.replyToStoryId, replyToMessageId = queued.replyToMessageId,
                        messageId = queued.id
                    )
                }.getOrNull() ?: continue
                val remaining = outbox.value.filterNot { it.id == queued.id }
                outbox.value = remaining
                withContext(Dispatchers.IO) { local.writeOutbox(remaining) }
                pendingMessages.update { current ->
                    val list = current[queued.conversationId].orEmpty()
                    current + (queued.conversationId to (list.filterNot { it.id == queued.id } + sent).takeLast(50))
                }
            } finally {
                outboxLock.unlock()
            }
        }

        if (conversationOutbox.value.any { it.userId == session.userId } ||
            actionOutbox.value.any { it.userId == session.userId } ||
            outbox.value.any { it.senderId == session.userId && !it.uploadFailed }) {
            throw IOException("Message outbox still has pending items")
        }
    }

    private suspend fun enqueueConversationAction(userId: String, conversationId: String, action: String = "read") {
        actionOutboxLock.lock()
        try {
            val next = actionOutbox.value.filterNot { it.userId == userId && it.conversationId == conversationId && it.action == action } +
                PendingMessageAction(Ids.newId(), userId, conversationId, "", action, null, System.currentTimeMillis())
            actionOutbox.value = next
            withContext(Dispatchers.IO) { local.writeActionOutbox(next) }
            scheduleOfflineSync()
        } finally { actionOutboxLock.unlock() }
    }
    private suspend fun removeQueuedConversationAction(userId: String, conversationId: String, action: String) {
        actionOutboxLock.lock()
        try {
            val next = actionOutbox.value.filterNot { it.userId == userId && it.conversationId == conversationId && it.action == action }
            actionOutbox.value = next
            withContext(Dispatchers.IO) { local.writeActionOutbox(next) }
        } finally { actionOutboxLock.unlock() }
    }

    private suspend fun enqueueAction(userId: String, messageId: String, action: String, value: String?) {
        actionOutboxLock.lock()
        try {
            val next = actionOutbox.value.filterNot { it.userId == userId && it.messageId == messageId && (it.action == action || action == "delete_all" || ((action in setOf("react", "unreact") && it.action in setOf("react", "unreact")) || (action in setOf("star", "unstar") && it.action in setOf("star", "unstar")) )) } +
                PendingMessageAction(Ids.newId(), userId, "", messageId, action, value, System.currentTimeMillis())
            actionOutbox.value = next
            withContext(Dispatchers.IO) { local.writeActionOutbox(next) }
            scheduleOfflineSync()
        } finally { actionOutboxLock.unlock() }
    }

    private suspend fun removeQueuedAction(userId: String, messageId: String, action: String) {
        actionOutboxLock.lock()
        try {
            val next = actionOutbox.value.filterNot { it.userId == userId && it.messageId == messageId && (it.action == action || ((action in setOf("react", "unreact") && it.action in setOf("react", "unreact")) || (action in setOf("star", "unstar") && it.action in setOf("star", "unstar"))) || action == "delete_all") }
            actionOutbox.value = next
            withContext(Dispatchers.IO) { local.writeActionOutbox(next) }
        } finally { actionOutboxLock.unlock() }
    }
    private suspend fun drainMessageActions(store: SupabaseMessageDataSource, userId: String) {
        for (item in actionOutbox.value.filter { it.userId == userId }) {
            val success = when (item.action) {
                "edit" -> store.editMessage(item.messageId, item.value.orEmpty())
                "delete_me" -> store.deleteForMe(item.messageId, userId)
                "delete_all" -> store.deleteForEveryone(item.messageId)
                "react" -> store.reactToMessage(item.messageId, userId, item.value.orEmpty())
                "unreact" -> store.unreactToMessage(item.messageId, userId)
                "star" -> store.setStarred(item.messageId, userId, true)
                "unstar" -> store.setStarred(item.messageId, userId, false)
                "read" -> store.markRead(item.conversationId, userId)
                "accept_request" -> store.setMessageRequestStatus(item.conversationId, userId, "accepted")
                "reject_request" -> store.setMessageRequestStatus(item.conversationId, userId, "rejected")
                else -> true
            }
            if (!success) break
            if (item.action == "accept_request" || item.action == "reject_request") acceptedRequestIds.update { it + item.conversationId }
            actionOutboxLock.lock()
            try {
                val next = actionOutbox.value.filterNot { it.id == item.id }
                actionOutbox.value = next
                withContext(Dispatchers.IO) { local.writeActionOutbox(next) }
            } finally { actionOutboxLock.unlock() }
        }
    }
    /**
     * Always copy into private app storage before a send. In particular, never delete or
     * mutate the caller's original file:// URI; offline retries own only our copied bytes.
     */
    private suspend fun copyLocalAttachment(localUri: String): StoredMedia? {
        val context = appContext ?: return null
        val uri = Uri.parse(localUri)
        return withContext(Dispatchers.IO) {
            val directory = File(context.filesDir, "message_attachments")
            if (!directory.exists() && !directory.mkdirs()) return@withContext null
            val sourceMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                ?.takeUnless { it.isBlank() || it == "application/octet-stream" }
            val providerName = runCatching {
                context.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                }
            }.getOrNull()
            val displayName = providerName?.ifBlank { null }
                ?: uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
                ?: "attachment"
            // Preserve an extension even for content:// providers whose URI is just a UUID.
            // Storage MIME sniffing cannot identify every video/audio container by its header.
            val rawExtension = displayName.substringAfterLast('.', "")
                .lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,8}")) }.orEmpty()
            val extension = rawExtension.ifBlank {
                when (sourceMime?.lowercase()) {
                    "audio/mp4", "audio/x-m4a" -> "m4a"
                    "audio/mpeg" -> "mp3"
                    "audio/ogg" -> "ogg"
                    "video/mp4" -> "mp4"
                    "video/quicktime" -> "mov"
                    "video/webm" -> "webm"
                    "image/jpeg" -> "jpg"
                    "image/png" -> "png"
                    "image/gif" -> "gif"
                    "image/webp" -> "webp"
                    "application/pdf" -> "pdf"
                    else -> ""
                }
            }
            val suffix = if (extension.isBlank()) "" else ".$extension"
            val target = File(directory, Ids.newId() + suffix)
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext null
                input.use { source ->
                    target.outputStream().use { sink ->
                        val buffer=ByteArray(8192);var total=0L
                        while(true){val count=source.read(buffer);if(count<0)break;total+=count;if(total>25L*1024L*1024L)throw IOException("attachment too large");sink.write(buffer,0,count)}
                    }
                }
                if (target.length() == 0L) {
                    target.delete()
                    return@withContext null
                }
                val contentType = sourceMime ?: when (extension) {
                        "m4a", "mp4a" -> "audio/mp4"
                        "mp3" -> "audio/mpeg"
                        "aac" -> "audio/aac"
                        "wav" -> "audio/wav"
                        "ogg", "opus" -> "audio/ogg"
                        "mp4", "m4v" -> "video/mp4"
                        "mov" -> "video/quicktime"
                        "jpg", "jpeg" -> "image/jpeg"
                        "png" -> "image/png"
                        "gif" -> "image/gif"
                        "webp" -> "image/webp"
                        "pdf" -> "application/pdf"
                        else -> ""
                    }
                StoredMedia(
                    path = Uri.fromFile(target).toString(),
                    publicUrl = null,
                    mimeType = contentType,
                    displayName = displayName,
                    sizeBytes = target.length()
                )
            } catch (e: Exception) {
                target.delete()
                null
            }
        }
    }

    private suspend fun deleteLocalAttachment(path: String) {
        runCatching {
            withContext(Dispatchers.IO) {
                val uri = Uri.parse(path)
                val context = appContext
                if (uri.scheme == "file" && context != null) {
                    val candidate = File(uri.path.orEmpty())
                    if (isOwnedMessageAttachment(candidate, context.filesDir, context.cacheDir)) {
                        candidate.delete()
                    }
                }
            }
        }
    }

    private suspend fun persist() {
        val snapshot = _conversations.value
        withContext(Dispatchers.IO) { local.writeConversations(snapshot) }
    }
}
