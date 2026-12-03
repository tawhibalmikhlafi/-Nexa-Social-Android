package com.nexa.social.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.isAccount
import com.nexa.social.domain.repository.MessageRepository
import com.nexa.social.domain.repository.SafetyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class ConversationViewModel(
    private val conversationId: String,
    private val messageRepository: MessageRepository,
    private val safetyRepository: SafetyRepository,
    private val preferences: PreferenceStorage,
    val online: kotlinx.coroutines.flow.Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)
) : ViewModel() {

    val conversation: StateFlow<Conversation?> = messageRepository.observeConversation(conversationId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Only a local account has an identity capable of sending; guests cannot. */
    val canSend: StateFlow<Boolean> = preferences.session
        .map { it.isAccount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val accountId = preferences.session.map{when(it){is SessionState.RemoteAccount->it.userId;is SessionState.LocalAccount->it.userId;else->null}}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),null)
    val currentUserId: StateFlow<String?> = preferences.session
        .map { (it as? SessionState.RemoteAccount)?.userId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isRemote: StateFlow<Boolean> = preferences.session
        .map { it is SessionState.RemoteAccount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _failure = MutableStateFlow<FailureReason?>(null)
    val failure: StateFlow<FailureReason?> = _failure.asStateFlow()

    private val _attachmentUrls = MutableStateFlow<Map<String, String>>(emptyMap())
    val attachmentUrls: StateFlow<Map<String, String>> = _attachmentUrls.asStateFlow()

    private val _attachmentLoading = MutableStateFlow<Set<String>>(emptySet())
    val attachmentLoading = _attachmentLoading.asStateFlow()
    private val _attachmentFailed = MutableStateFlow<Set<String>>(emptySet())
    val attachmentFailed = _attachmentFailed.asStateFlow()

    suspend fun refreshMedia(id:String):String? {
        val session=preferences.session.first()
        val message=conversation.value?.messages?.firstOrNull{it.id==id&&!it.isDeleted&&!it.attachmentPath.isNullOrBlank()} ?: return null
        _attachmentLoading.update{it+id}
        _attachmentFailed.update{it-id}
        try {
            val url=messageRepository.resolveAttachmentUrl(message)
            if(preferences.session.first()!=session || conversation.value?.messages?.none{it.id==id&&!it.isDeleted&&it.attachmentPath==message.attachmentPath}!=false)return null
            _attachmentUrls.update{if(url==null)it-id else it+(id to url)}
            if(url==null)_attachmentFailed.update{it+id}
            return url
        } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(_:Exception){
            if(preferences.session.first()==session){_attachmentUrls.update{it-id};_attachmentFailed.update{it+id}}
            return null
        } finally {_attachmentLoading.update{it-id}}
    }

    fun retryMedia(id:String){viewModelScope.launch{refreshMedia(id)}}

    private var markedUnread: Set<String> = emptySet()

    private val _loadingOlder = MutableStateFlow(false)
    val loadingOlder: StateFlow<Boolean> = _loadingOlder.asStateFlow()
    private val _hasOlder = MutableStateFlow(true)
    val hasOlder: StateFlow<Boolean> = _hasOlder.asStateFlow()

    fun loadOlder() {
        if (_loadingOlder.value || !_hasOlder.value) return
        viewModelScope.launch {
            _loadingOlder.value = true
            try {
                val count = messageRepository.loadOlderMessages(conversationId)
                if (count == 0) _hasOlder.value = false
                if (count < 0) _failure.value = FailureReason.NETWORK
            } finally {
                _loadingOlder.value = false
            }
        }
    }

    init {
        viewModelScope.launch { messageRepository.markConversationRead(conversationId) }
        viewModelScope.launch {
            preferences.session.map{when(it){is SessionState.RemoteAccount->it.userId;is SessionState.LocalAccount->it.userId;else->null}}.distinctUntilChanged().collect{_attachmentUrls.value=emptyMap();_attachmentFailed.value=emptySet();markedUnread=emptySet()}
        }
        viewModelScope.launch {
            conversation.collect { conversation ->
                val unread = conversation?.messages.orEmpty()
                    .filter { !it.isRead && !it.isMine }
                val fresh = unread.map { it.id }.toSet() - markedUnread
                if (fresh.isNotEmpty()) {
                    markedUnread = markedUnread + fresh
                    messageRepository.markConversationRead(conversationId)
                }
                val active=conversation?.messages.orEmpty().filter{!it.isDeleted&&!it.attachmentPath.isNullOrBlank()}
                val ids=active.map{it.id}.toSet()
                _attachmentUrls.update{it.filterKeys{key->key in ids}}
                _attachmentFailed.update{it.intersect(ids)}
                val missing=active.filter{it.id !in _attachmentUrls.value && it.id !in _attachmentLoading.value && it.id !in _attachmentFailed.value}
                missing.forEach{refreshMedia(it.id)}
            }
        }
    }

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    fun send(text: String, attachmentUri: String? = null, replyToMessageId: String? = null, onComplete: (Boolean) -> Unit = {}) {
        if ((text.isBlank() && attachmentUri.isNullOrBlank()) || _sending.value) return
        // Set synchronously so a second rapid tap cannot enqueue the same message twice.
        _sending.value = true
        viewModelScope.launch {
            try {
                when (val result = if(replyToMessageId==null) messageRepository.sendMessage(conversationId, text, attachmentUri) else messageRepository.sendReply(conversationId,text,attachmentUri,replyToMessageId)) {
                    is Resource.Success -> {
                        _failure.value = null
                        onComplete(true)
                    }
                    is Resource.Failure -> {
                        _failure.value = result.reason
                        onComplete(false)
                    }
                    Resource.Loading -> onComplete(false)
                }
            } finally {
                _sending.value = false
            }
        }
    }

    fun edit(messageId: String, text: String, onComplete: (Boolean) -> Unit = {}) {
        if (text.isBlank() || _sending.value) return
        _sending.value = true
        viewModelScope.launch {
            try {
                val result = messageRepository.editMessage(messageId, text)
                apply(result)
                onComplete(result is Resource.Success<*>)
            } finally {
                _sending.value = false
            }
        }
    }

    fun deleteForMe(messageId: String) {
        viewModelScope.launch {
            apply(messageRepository.deleteMessageForMe(conversationId, messageId))
        }
    }

    fun deleteForEveryone(messageId: String) {
        viewModelScope.launch {
            apply(messageRepository.deleteMessageForEveryone(conversationId, messageId))
        }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        val mine = conversation.value?.messages
            ?.firstOrNull { it.id == messageId }
            ?.reactionList
            ?.firstOrNull { it.userId == currentUserId.value }
        viewModelScope.launch {
            val result = if (mine?.emoji == emoji) {
                messageRepository.unreactToMessage(messageId)
            } else {
                messageRepository.reactToMessage(messageId, emoji)
            }
            apply(result)
        }
    }

    fun toggleStar(messageId: String, starred: Boolean) {
        viewModelScope.launch {
            apply(messageRepository.setStarred(messageId, starred))
        }
    }

    private fun apply(result: Resource<Unit>) {
        when (result) {
            is Resource.Success -> _failure.value = null
            is Resource.Failure -> _failure.value = result.reason
            Resource.Loading -> Unit
        }
    }

    fun clearFailure() {
        _failure.value = null
    }

    suspend fun chatExtended(op:String,args:com.google.gson.JsonObject)=messageRepository.chatExtended(op,args)
    suspend fun scheduleOp(op:String,text:String?=null,at:String?=null,id:String?=null)=messageRepository.scheduledMessage(conversationId,op,text,at,id)
    fun deleteSelected(ids:Set<String>,forEveryone:Boolean,onComplete:(Int,Int)->Unit){
        val targets=conversation.value?.messages.orEmpty().filter{it.id in ids}
        viewModelScope.launch{
            var ok=0
            targets.forEach{m->
                val result=if(forEveryone&&m.isMine)messageRepository.deleteMessageForEveryone(conversationId,m.id) else if(!forEveryone)messageRepository.deleteMessageForMe(conversationId,m.id) else Resource.Failure(FailureReason.PERMISSION_DENIED)
                if(result is Resource.Success<*>)ok++
            };onComplete(ok,targets.size)
        }
    }
    private val _peerActivity=MutableStateFlow("idle")
    val peerActivity=_peerActivity.asStateFlow()
    suspend fun activity(state:String?){
        _peerActivity.value=messageRepository.exchangeActivity(conversationId,state)?:"idle"
    }
    fun clearActivity(){_peerActivity.value="idle";viewModelScope.launch{messageRepository.exchangeActivity(conversationId,"idle")}}
    val forwardTargets=messageRepository.observeConversations().map{list->list.filter{it.id!=conversationId&&!it.archivedLocally}}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    fun forwardText(target:String,text:String,onComplete:(Boolean)->Unit){
        if(text.isBlank()||forwardTargets.value.none{it.id==target}){onComplete(false);return}
        viewModelScope.launch{onComplete(messageRepository.sendMessage(target,text) is Resource.Success<*>)}
    }
    fun setPinned(value:Boolean){viewModelScope.launch{messageRepository.setPinned(conversationId,value)}}
    fun setMuted(value:Boolean){viewModelScope.launch{messageRepository.setMuted(conversationId,value)}}
    fun retrySync(){viewModelScope.launch{try{messageRepository.refresh()}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){_failure.value=FailureReason.NETWORK}}}
    fun retryMessage(id:String){viewModelScope.launch{if(!messageRepository.retryMessage(conversationId,id))_failure.value=FailureReason.GENERIC}}
    fun blockUser(user: com.nexa.social.domain.model.UserSummary) {
        viewModelScope.launch {
            safetyRepository.block(user)
        }
    }

    companion object {
        fun factory(conversationId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                ConversationViewModel(
                    conversationId = conversationId,
                    messageRepository = container.messageRepository,
                    safetyRepository = container.safetyRepository,
                    preferences = container.preferenceStorage,
                    online = container.isOnline
                )
            }
        }
    }
}
