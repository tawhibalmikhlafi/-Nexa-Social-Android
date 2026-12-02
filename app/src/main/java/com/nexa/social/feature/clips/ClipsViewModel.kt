package com.nexa.social.feature.clips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.domain.model.Clip
import com.nexa.social.domain.model.ClipComment
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.ReportReason
import com.nexa.social.domain.model.ReportTargetType
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.domain.repository.SafetyRepository
import com.nexa.social.domain.repository.ClipRepository
import com.nexa.social.domain.repository.UserRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ClipsViewModel(
    private val clipRepository: ClipRepository,
    private val preferenceStorage: PreferenceStorage,
    private val userRepository: UserRepository,
    private val safetyRepository: SafetyRepository
) : ViewModel() {

    val followingIds: StateFlow<Set<String>> = userRepository.observeFollowingIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val uploadProgress: StateFlow<Int> = clipRepository.uploadProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val directClip = MutableStateFlow<Clip?>(null)
    val clips: StateFlow<List<Clip>> = combine(clipRepository.observeClips(), directClip) { feed, linked ->
        if (linked != null && feed.none { it.id == linked.id }) listOf(linked) + feed else feed
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun ensureClipLoaded(id: String, onResult: (Boolean) -> Unit = {}) = viewModelScope.launch {
        if (clips.value.any { it.id == id }) {
            onResult(true)
            return@launch
        }
        val fetched = clipRepository.fetchClipById(id)
        if (fetched != null) directClip.value = fetched
        onResult(fetched != null)
    }

    val currentUserId: StateFlow<String?> = preferenceStorage.session
        .map { session -> when (session) { is SessionState.RemoteAccount -> session.userId; is SessionState.LocalAccount -> session.userId; else -> null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isRemote: StateFlow<Boolean> = preferenceStorage.session
        .map { it is SessionState.RemoteAccount }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val videoAutoplay: StateFlow<Boolean> = preferenceStorage.videoAutoplay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val dataSaver: StateFlow<Boolean> = preferenceStorage.dataSaver
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val reduceMotion: StateFlow<Boolean> = preferenceStorage.reduceMotion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _followStates = MutableStateFlow<Map<String, String>>(emptyMap())
    val followStates: StateFlow<Map<String, String>> = _followStates.asStateFlow()

    fun refreshAuthorFollowState(authorId: String) = viewModelScope.launch {
        if (authorId.isBlank() || authorId == currentUserId.value) return@launch
        val following = userRepository.isFollowing(authorId)
        val pending = if (following) false else userRepository.hasPendingFollowRequest(authorId) == true
        _followStates.update { it + (authorId to when { following -> "following"; pending -> "requested"; else -> "follow" }) }
    }

    fun followAuthor(authorId: String, onResult: (String) -> Unit = {}) = viewModelScope.launch {
        if (authorId.isBlank() || authorId == currentUserId.value) return@launch
        val state = _followStates.value[authorId] ?: "follow"
        if (state == "following" || state == "requested") return@launch
        val success = userRepository.setFollowing(authorId, true)
        if (!success) {
            onResult("error")
            return@launch
        }
        val following = userRepository.isFollowing(authorId)
        val pending = if (following) false else userRepository.hasPendingFollowRequest(authorId) == true
        val next = when { following -> "following"; pending -> "requested"; else -> "follow" }
        _followStates.update { it + (authorId to next) }
        onResult(next)
    }

    private val _comments = MutableStateFlow<List<ClipComment>>(emptyList())
    val comments = _comments.asStateFlow()
    private var commentsClipId: String? = null
    private val _commentsLoading = MutableStateFlow(false)
    val commentsLoading = _commentsLoading.asStateFlow()
    private val _commentError = MutableStateFlow(false)
    val commentError = _commentError.asStateFlow()

    fun loadComments(clipId: String) = viewModelScope.launch {
        if (commentsClipId != clipId) {
            commentsClipId = clipId
            _comments.value = emptyList()
            _commentError.value = false
        }
        _commentsLoading.value = true
        when (val result = clipRepository.getComments(clipId)) {
            is Resource.Success -> if (commentsClipId == clipId) {
                _comments.value = result.data
                _commentError.value = false
            }
            is Resource.Failure -> if (commentsClipId == clipId) _commentError.value = true
            Resource.Loading -> Unit
        }
        if (commentsClipId == clipId) _commentsLoading.value = false
    }

    fun addComment(
        clipId: String, content: String, parentId: String? = null, onResult: (Boolean) -> Unit = {}
    ) = viewModelScope.launch {
        _commentError.value = false
        when (val result = clipRepository.addComment(clipId, content, parentId)) {
            is Resource.Success -> {
                _comments.value = (_comments.value + result.data).distinctBy { it.id }
                _commentError.value = false
                onResult(true)
                // Reconcile optimistic UI with the authoritative Supabase comment rows.
                loadComments(clipId)
            }
            is Resource.Failure -> {
                _commentError.value = true
                onResult(false)
            }
            Resource.Loading -> Unit
        }
    }

    private val reactingCommentIds = mutableSetOf<String>()

    fun reactToComment(commentId: String, emoji: String) {
        val comment = _comments.value.firstOrNull { it.id == commentId } ?: return
        if (comment.pendingSync || !reactingCommentIds.add(commentId)) return
        viewModelScope.launch {
            try {
                if (clipRepository.toggleCommentReaction(commentId, emoji, comment.myReaction)) {
                    _comments.update { rows ->
                        rows.map { item ->
                            if (item.id != commentId) item else {
                                val removing = comment.myReaction == emoji
                                item.copy(
                                    myReaction = if (removing) null else emoji,
                                    reactionCount = (item.reactionCount +
                                        when { removing -> -1; comment.myReaction == null -> 1; else -> 0 })
                                        .coerceAtLeast(0)
                                )
                            }
                        }
                    }
                    loadComments(comment.clipId)
                } else {
                    _commentError.value = true
                }
            } finally {
                reactingCommentIds.remove(commentId)
            }
        }
    }

    fun deleteComment(commentId: String) = viewModelScope.launch {
        if (clipRepository.deleteComment(commentId)) _comments.update { list -> list.filterNot { it.id == commentId } }
    }

    fun loadMore() = viewModelScope.launch { clipRepository.loadMore() }

    fun reportClip(clipId: String, reason: ReportReason, onResult: (Boolean) -> Unit) =
        viewModelScope.launch {
            val result = safetyRepository.submitReport(ReportTargetType.CLIP, clipId, reason, "")
            onResult(result is Resource.Success)
        }

    fun blockAuthor(author: UserSummary, onResult: (Boolean) -> Unit) =
        viewModelScope.launch {
            onResult(safetyRepository.block(author) is Resource.Success)
        }

    fun recordView(clipId: String) = viewModelScope.launch { clipRepository.recordView(clipId) }
    fun toggleLike(clipId: String) = viewModelScope.launch { clipRepository.toggleLike(clipId) }

    fun toggleSave(clipId: String) = viewModelScope.launch { clipRepository.toggleSave(clipId) }

    fun deleteClip(clipId: String, onResult: (Boolean) -> Unit = {}) = viewModelScope.launch { onResult(clipRepository.deleteClip(clipId)) }

    fun updateCaption(clipId: String, caption: String, onResult: (Boolean) -> Unit = {}) = viewModelScope.launch {
        onResult(clipRepository.updateCaption(clipId, caption))
    }

    /** isUploaded distinguishes confirmed Supabase publishing from a queued offline reel. */
    fun addClip(
        videoUri: String, caption: String, coverUri: String? = null,
        onResult: (reason: FailureReason?, isUploaded: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            when (val result = clipRepository.addClip(videoUri, caption, coverUri)) {
                is Resource.Success -> onResult(
                    null, !result.data.isLocal && result.data.uploadState == null
                )
                is Resource.Failure -> onResult(result.reason, false)
                Resource.Loading -> Unit
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                ClipsViewModel(container.clipRepository, container.preferenceStorage, container.userRepository, container.safetyRepository)
            }
        }
    }
}
