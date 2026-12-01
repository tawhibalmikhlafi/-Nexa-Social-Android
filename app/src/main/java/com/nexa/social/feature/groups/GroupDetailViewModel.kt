package com.nexa.social.feature.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Group
import com.nexa.social.domain.model.GroupMember
import com.nexa.social.domain.model.GroupPost
import com.nexa.social.domain.model.GroupModerationEntry
import com.nexa.social.domain.model.GroupPostReport
import com.nexa.social.domain.model.GroupStats
import com.nexa.social.domain.model.ReactionKind
import com.nexa.social.domain.repository.GroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 20

data class GroupDetailUiState(
    val isLoading: Boolean = true,
    val group: Group? = null,
    val posts: List<GroupPost> = emptyList(),
    val members: List<GroupMember> = emptyList(),
    val stats: GroupStats? = null,
    val groupPostReports: List<GroupPostReport> = emptyList(),
    val moderationLog: List<GroupModerationEntry> = emptyList(),
    val isLoadingModerationLog: Boolean = false,
    val isLoadingReports: Boolean = false,
    val isSaving: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
    val successMessage: String? = null,
)

class GroupDetailViewModel(
    private val repo: GroupRepository,
    private val groupId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(GroupDetailUiState())
    val state: StateFlow<GroupDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() = viewModelScope.launch {
        _state.update { it.copy(isLoading = true, error = null) }
        var group: Group? = null
        when (val result = repo.getGroup(groupId)) {
            is Resource.Success -> {
                group = result.data
                _state.update { it.copy(group = result.data) }
            }
            is Resource.Failure -> _state.update { it.copy(error = "load_failed") }
            Resource.Loading -> Unit
        }
        when (val result = repo.getMembers(groupId)) {
            is Resource.Success -> _state.update { it.copy(members = result.data) }
            else -> Unit
        }
        loadPosts(reset = true)
        if (group?.canManage == true) {
            when (val result = repo.getGroupStats(groupId)) {
                is Resource.Success -> _state.update { it.copy(stats = result.data) }
                else -> Unit
            }
        }
        _state.update { it.copy(isLoading = false) }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMore || current.isLoading || current.posts.none { !it.pendingSync }) return
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch { loadPosts(reset = false) }
    }

    fun joinOrRequest(message: String?) = viewModelScope.launch {
        when (val result = repo.joinOrRequest(groupId, message)) {
            is Resource.Success -> {
                _state.update { it.copy(successMessage = result.data) }
                load()
            }
            is Resource.Failure -> _state.update { it.copy(error = "join_failed") }
            Resource.Loading -> Unit
        }
    }

    fun leave() = viewModelScope.launch {
        when (repo.leaveGroup(groupId)) {
            is Resource.Success -> load()
            else -> _state.update { it.copy(error = "leave_failed") }
        }
    }

    fun createPost(content: String, imageUris: List<String>, onAccepted: () -> Unit = {}) {
        val normalized = content.trim()
        if ((normalized.isBlank() && imageUris.isEmpty()) || _state.value.isSaving) return
        // Set the pending flag before dispatching: consecutive taps must not duplicate a post.
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val uploaded = mutableListOf<String>()
            for (uri in imageUris.take(5)) {
                when (val result = repo.uploadGroupPostImage(groupId, uri)) {
                    is Resource.Success -> uploaded.add(result.data)
                    else -> {
                        repo.deleteUploadedGroupMedia(uploaded)
                        _state.update { it.copy(isSaving = false, error = "upload_failed") }
                        return@launch
                    }
                }
            }
            when (repo.createPostWithMedia(groupId, normalized, uploaded)) {
                is Resource.Success -> {
                    _state.update {
                        it.copy(isSaving = false, successMessage = "تم قبول المنشور للنشر أو المزامنة")
                    }
                    onAccepted()
                    refreshPosts()
                }
                else -> {
                    repo.deleteUploadedGroupMedia(uploaded)
                    _state.update { it.copy(isSaving = false, error = "post_failed") }
                }
            }
        }
    }

    fun react(postId: String, kind: ReactionKind?) = viewModelScope.launch {
        val previous = _state.value.posts.firstOrNull { it.id == postId }
        if (previous != null && previous.myReaction != kind) {
            _state.update { state ->
                state.copy(
                    posts = state.posts.map { post ->
                        if (post.id != postId) {
                            post
                        } else {
                            val delta = when {
                                previous.myReaction == null && kind != null -> 1
                                previous.myReaction != null && kind == null -> -1
                                else -> 0
                            }
                            post.copy(
                                myReaction = kind,
                                reactionCount = (post.reactionCount + delta).coerceAtLeast(0),
                            )
                        }
                    }
                )
            }
        }
        when (repo.reactToPost(postId, kind)) {
            is Resource.Success -> refreshPosts()
            else -> {
                if (previous != null) {
                    _state.update { state ->
                        state.copy(
                            posts = state.posts.map { post ->
                                if (post.id == postId) previous else post
                            }
                        )
                    }
                }
                _state.update { it.copy(error = "reaction_failed") }
            }
        }
    }

    private val pendingPostActions = mutableSetOf<String>()

    fun editPost(postId: String, content: String, onResult: (Boolean) -> Unit = {}) {
        if (content.trim().isBlank() || !pendingPostActions.add("edit:$postId")) return
        viewModelScope.launch {
            val ok = repo.editPost(postId, content.trim()) is Resource.Success
            if (ok) refreshPosts()
            else _state.update { it.copy(error = "edit_failed") }
            pendingPostActions.remove("edit:$postId")
            onResult(ok)
        }
    }

    fun toggleSaved(postId: String) {
        val before = _state.value.posts.firstOrNull { it.id == postId } ?: return
        if (!pendingPostActions.add("save:$postId")) return
        viewModelScope.launch {
            val target = !before.savedByMe
            val result = repo.savePost(postId, target)
            if (result is Resource.Success) {
                _state.update { s -> s.copy(posts = s.posts.map {
                    if (it.id == postId) it.copy(savedByMe = target) else it
                }) }
            } else _state.update { it.copy(error = "save_failed") }
            pendingPostActions.remove("save:$postId")
        }
    }

    fun togglePinned(postId: String) {
        val before = _state.value.posts.firstOrNull { it.id == postId } ?: return
        if (!pendingPostActions.add("pin:$postId")) return
        viewModelScope.launch {
            val ok = repo.pinPost(postId, before.pinnedAt == null) is Resource.Success
            if (ok) refreshPosts()
            else _state.update { it.copy(error = "pin_failed") }
            pendingPostActions.remove("pin:$postId")
        }
    }

    fun deletePost(postId: String) {
        if (!pendingPostActions.add("delete:$postId")) return
        viewModelScope.launch {
            try {
                when (repo.deletePost(postId)) {
                    is Resource.Success -> refreshPosts()
                    else -> _state.update { it.copy(error = "delete_failed") }
                }
            } finally {
                pendingPostActions.remove("delete:$postId")
            }
        }
    }

    fun reportPost(postId: String, postPreview: String, reason: String, note: String) = viewModelScope.launch {
        when (repo.submitGroupPostReport(groupId, postId, postPreview, reason, note)) {
            is Resource.Success -> _state.update { it.copy(successMessage = "report_sent") }
            is Resource.Failure -> _state.update { it.copy(error = "report_failed") }
            Resource.Loading -> Unit
        }
    }

    fun loadGroupPostReports() = viewModelScope.launch {
        _state.update { it.copy(isLoadingReports = true) }
        when (val result = repo.getGroupPostReports(groupId)) {
            is Resource.Success -> _state.update { it.copy(groupPostReports = result.data, isLoadingReports = false) }
            is Resource.Failure -> _state.update { it.copy(isLoadingReports = false, error = "reports_failed") }
            Resource.Loading -> _state.update { it.copy(isLoadingReports = false) }
        }
    }

    fun reviewGroupPostReport(reportId: String) = viewModelScope.launch {
        when (repo.reviewGroupPostReport(reportId)) {
            is Resource.Success -> loadGroupPostReports()
            is Resource.Failure -> _state.update { it.copy(error = "report_review_failed") }
            Resource.Loading -> Unit
        }
    }

    fun loadModerationLog() {
        if (_state.value.isLoadingModerationLog || _state.value.group?.canManage != true) return
        _state.update { it.copy(isLoadingModerationLog = true) }
        viewModelScope.launch {
            when (val result = repo.getGroupModerationLog(groupId)) {
                is Resource.Success -> _state.update {
                    it.copy(moderationLog = result.data, isLoadingModerationLog = false)
                }
                is Resource.Failure -> _state.update {
                    it.copy(isLoadingModerationLog = false, error = "moderation_log_failed")
                }
                Resource.Loading -> _state.update { it.copy(isLoadingModerationLog = false) }
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(successMessage = null, error = null) }

    private suspend fun loadPosts(reset: Boolean) {
        val current = _state.value
        val page = if (reset || current.posts.isEmpty()) {
            repo.getGroupPosts(groupId, 0, PAGE_SIZE)
        } else {
            repo.getGroupPostsAfter(groupId, current.posts.last { !it.pendingSync }, PAGE_SIZE)
        }
        when (val result = page) {
            is Resource.Success -> _state.update { state ->
                val posts = if (reset) result.data else (state.posts + result.data).distinctBy { it.id }
                state.copy(
                    posts = posts,
                    hasMore = result.data.count { !it.pendingSync } == PAGE_SIZE,
                    isLoadingMore = false,
                )
            }
            is Resource.Failure -> _state.update {
                it.copy(isLoadingMore = false, error = if (reset) "load_failed" else "posts_failed")
            }
            Resource.Loading -> _state.update { it.copy(isLoadingMore = false) }
        }
    }

    private suspend fun refreshPosts() {
        val limit = _state.value.posts.count { !it.pendingSync }.coerceAtLeast(PAGE_SIZE)
        when (val result = repo.getGroupPosts(groupId, 0, limit)) {
            is Resource.Success -> _state.update {
                it.copy(posts = result.data, hasMore = result.data.count { post -> !post.pendingSync } == limit)
            }
            is Resource.Failure -> _state.update { it.copy(error = "posts_failed") }
            Resource.Loading -> Unit
        }
    }

    companion object {
        fun factory(groupId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GroupDetailViewModel(nexaApplication().container.groupRepository, groupId)
            }
        }
    }
}
