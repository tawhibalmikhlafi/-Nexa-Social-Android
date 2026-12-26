package com.nexa.social.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.common.Resource
import kotlinx.coroutines.flow.first
import com.nexa.social.data.remote.UserNote
import com.nexa.social.data.remote.SupabaseNotesDataSource
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.repository.MessageRepository
import com.nexa.social.domain.repository.NotificationRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.FlowPreview::class)
class MessagesViewModel(
    private val messageRepository: MessageRepository,
    notificationRepository: NotificationRepository,
    private val notesDataSource: SupabaseNotesDataSource?,
    private val preferenceStorage: PreferenceStorage,
    val online: kotlinx.coroutines.flow.Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)
) : ViewModel() {

    private val _search = MutableStateFlow("")
    val search: StateFlow<String> = _search.asStateFlow()
    private val _contentMatches = MutableStateFlow("" to emptySet<String>())

    val conversations: StateFlow<List<Conversation>> =
        combine(messageRepository.observeConversations(), _search, preferenceStorage.hiddenConversationIds, _contentMatches) { list, query, hidden, matches ->
            val visible = list.filterNot { it.id in hidden }
            if (query.isBlank()) visible
            else visible.filter {
                it.participant.displayName.contains(query, ignoreCase = true) ||
                    it.participant.username.contains(query, ignoreCase = true) ||
                    (matches.first == query.trim() && it.id in matches.second)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> =
        notificationRepository.observeNotifications()
            .map { list -> list.count { !it.isRead } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _notes = MutableStateFlow<List<UserNote>>(emptyList())
    val notes: StateFlow<List<UserNote>> = _notes.asStateFlow()
    private val _myNote = MutableStateFlow("")
    val myNote: StateFlow<String> = _myNote.asStateFlow()
    private val _noteSaving = MutableStateFlow(false)
    val noteSaving: StateFlow<Boolean> = _noteSaving.asStateFlow()
    private val _noteError = MutableStateFlow<String?>(null)
    val noteError: StateFlow<String?> = _noteError.asStateFlow()
    val currentUserId: String? get() = notesDataSource?.currentUserId()
    val accountId = preferenceStorage.session.map{when(it){is com.nexa.social.domain.model.SessionState.RemoteAccount->it.userId;is com.nexa.social.domain.model.SessionState.LocalAccount->it.userId;else->null}}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5_000),null)

    init {
        viewModelScope.launch {
            _search.debounce(350).collectLatest { query ->
                val normalized = query.trim()
                if (normalized.length < 2) {
                    _contentMatches.value = "" to emptySet()
                } else {
                    val results = runCatching { messageRepository.searchConversationIds(normalized) }
                        .getOrDefault(emptySet())
                    _contentMatches.value = normalized to results
                }
            }
        }
        refreshNotes()
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                refreshNotes()
            }
        }
    }

    fun setSearch(value: String) { _search.value = value }

    val requestCount = messageRepository.observeMessageRequests().map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val unreadConversationsCount: StateFlow<Int> = messageRepository.observeConversations()
        .map { list -> list.count { !it.archivedLocally && it.unreadCount > 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()
    suspend fun chatExtended(op:String,args:com.google.gson.JsonObject)=messageRepository.chatExtended(op,args)
    fun refreshInbox() {
        if (_refreshing.value) return
        _refreshing.value = true
        viewModelScope.launch { try { messageRepository.refresh() } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(_:Exception){} finally { refreshNotes(); _refreshing.value = false } }
    }
    fun setPinned(id: String, value: Boolean) { viewModelScope.launch { messageRepository.setPinned(id,value) } }
    fun setMuted(id: String, value: Boolean) { viewModelScope.launch { messageRepository.setMuted(id,value) } }
    fun markRead(id: String) { viewModelScope.launch { messageRepository.markConversationRead(id) } }

    fun markConversationsRead(ids: Set<String>, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val results = ids.map { id -> runCatching { messageRepository.markConversationRead(id) }.isSuccess }
            onComplete(results.isNotEmpty() && results.all { it })
        }
    }

    fun archiveConversations(ids: Set<String>, archived: Boolean = true, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val results = ids.map { id -> runCatching { messageRepository.setArchived(id, archived) }.isSuccess }
            onComplete(results.isNotEmpty() && results.all { it })
        }
    }

    fun deleteConversations(ids: Set<String>, forEveryone: Boolean, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val snapshot = conversations.value
            val deleted = mutableSetOf<String>()
            for (id in ids) {
                if (snapshot.none { it.id == id }) continue
                val everyoneOk = !forEveryone || runCatching {
                    messageRepository.deleteOwnConversationMessages(id) is Resource.Success<*>
                }.getOrDefault(false)
                if (!everyoneOk) continue
                val mineOk = runCatching {
                    messageRepository.deleteConversationForMe(id) is Resource.Success<*>
                }.getOrDefault(false)
                if (mineOk) deleted += id
            }
            if (deleted.isNotEmpty()) {
                val hidden = preferenceStorage.hiddenConversationIds.first()
                preferenceStorage.setHiddenConversationIds(hidden + deleted)
            }
            val success = ids.isNotEmpty() && deleted.size == ids.size
            onComplete(success)
        }
    }

    fun refreshNotes() {
        val source = notesDataSource ?: return
        viewModelScope.launch {
            val loaded = source.loadNotes()
            _notes.value = loaded
            _myNote.value = loaded.firstOrNull { it.userId == source.currentUserId() }?.note.orEmpty()
        }
    }

    fun saveNote(value: String, visibility: String = "FOLLOWING", durationHours: Int = 24, onComplete: (Boolean) -> Unit = {}) {
        val source = notesDataSource
        if (source == null) {
            _noteError.value = "ميزة الملاحظات تحتاج اتصالاً بحسابك"
            onComplete(false)
            return
        }
        val trimmed = value.trim()
        if (trimmed.length > 60) {
            _noteError.value = "الملاحظة يجب ألا تتجاوز 60 حرفاً"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _noteSaving.value = true
            _noteError.value = null
            val ok = if (trimmed.isBlank()) source.clearNote() else source.saveNote(trimmed, visibility, durationHours)
            if (ok) {
                refreshNotes()
                _myNote.value = trimmed
            } else {
                _noteError.value = "تعذر حفظ الملاحظة. تحقق من الاتصال ثم حاول مجدداً."
            }
            _noteSaving.value = false
            onComplete(ok)
        }
    }

    fun interactWithNote(noteUserId: String, kind: String, content: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = notesDataSource?.addInteraction(noteUserId, kind, content) == true
            onComplete(ok)
        }
    }

    suspend fun getNoteInteractions(noteUserId: String) =
        notesDataSource?.loadInteractions(noteUserId).orEmpty()

    fun clearNoteError() { _noteError.value = null }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = nexaApplication()
                MessagesViewModel(
                    app.container.messageRepository,
                    app.container.notificationRepository,
                    app.container.notesDataSource,
                    app.container.preferenceStorage,
                    app.container.isOnline
                )
            }
        }
    }
}
