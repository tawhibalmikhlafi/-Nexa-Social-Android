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
import com.nexa.social.domain.model.GroupModerationEvent
import com.nexa.social.domain.model.GroupDraft
import com.nexa.social.domain.model.GroupPost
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
    val isLoadingReports: Boolean = false,
    val moderationEvents: List<GroupModerationEvent> = emptyList(),
    val isLoadingModeration: Boolean = false,
    val moderationError: Boolean = false,
    val isSaving: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val postDraftText: String = "",
    val postDraftImages: List<String> = emptyList(),
    val draftLoaded: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
)

class GroupDetailViewModel(
    private val repo: GroupRepository,
    private val groupId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(GroupDetailUiState())
    val state: StateFlow<GroupDetailUiState> = _state.asStateFlow()

    private var draftTouched = false
    private var lastDraftWrite: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            val saved = repo.getGroupDraft("post", groupId)
            if (!draftTouched) {
                _state.update {
                    it.copy(postDraftText = saved?.content.orEmpty(),
                        postDraftImages = saved?.mediaUris.orEmpty().take(5), draftLoaded = true)
                }
            } else _state.update { it.copy(draftLoaded = true) }
        }
        load()
    }

    /** Save after every edit, in order, so navigation or network failure keeps the draft. */
    fun updatePostDraft(content: String, images: List<String>) {
        draftTouched = true
        val safeImages = images.distinct().take(5)
        _state.update { it.copy(postDraftText = content, postDraftImages = safeImages, draftLoaded = true) }
        val previous = lastDraftWrite
        lastDraftWrite = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                previous?.join()
                repo.saveGroupDraft("post", groupId, GroupDraft(content, safeImages))
            }
        }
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
        if (current.isLoadingMore || !current.hasMore || current.isLoading) return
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
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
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
            } finally { pendingPostActions.remove("delete:$postId") }
        }
    }

    fun reportPost(postId: String, postPreview: String, reason: String, note: String) = viewModelScope.launch {
        when (repo.submitGroupPostReport(groupId, postId, postPreview, reason, note)) {
            is Resource.Success -> _state.update { it.copy(successMessage = "report_sent") }
            is Resource.Failure -> _state.update { it.copy(error = "report_failed") }
            Resource.Loading -> Unit
        }
    }

    fun loadModerationLog() = viewModelScope.launch {
        if (_state.value.group?.canManage != true) return@launch
        _state.update { it.copy(isLoadingModeration = true, moderationError = false) }
        when (val result = repo.getModerationLog(groupId)) {
            is Resource.Success -> _state.update {
                it.copy(moderationEvents = result.data, isLoadingModeration = false)
            }
            else -> _state.update { it.copy(isLoadingModeration = false, moderationError = true) }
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

    fun clearMessage() = _state.update { it.copy(successMessage = null, error = null) }

    private suspend fun loadPosts(reset: Boolean) {
        val current = _state.value
        val cursor = if (reset) null else current.posts.lastOrNull { !it.pendingSync }
        when (val result = repo.getGroupPostsAfter(groupId, cursor, PAGE_SIZE)) {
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
        // A fresh cursor is needed after publishing, editing, deleting or pinning;
        // do not mix older pages with a reordered server feed.
        loadPosts(reset = true)
    }

    companion object {
        fun factory(groupId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GroupDetailViewModel(nexaApplication().container.groupRepository, groupId)
            }
        }
    }
}
