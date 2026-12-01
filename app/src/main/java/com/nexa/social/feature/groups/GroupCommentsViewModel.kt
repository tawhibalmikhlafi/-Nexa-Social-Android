package com.nexa.social.feature.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.GroupDraft
import com.nexa.social.domain.model.GroupComment
import com.nexa.social.domain.repository.GroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GroupCommentsUiState(
    val isLoading: Boolean = true,
    val comments: List<GroupComment> = emptyList(),
    val isSaving: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val draftContent: String = "",
    val draftReplyId: String? = null,
    val draftReplyName: String? = null,
    val canManage: Boolean = false,
    val error: String? = null,
)

class GroupCommentsViewModel(
    private val repo: GroupRepository,
    private val groupId: String,
    private val postId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(GroupCommentsUiState())
    val state: StateFlow<GroupCommentsUiState> = _state.asStateFlow()

    private var draftTouched = false
    private var lastDraftWrite: kotlinx.coroutines.Job? = null
    private val pageSize = 40

    init {
        viewModelScope.launch {
            val saved = repo.getGroupDraft("comment", postId)
            if (!draftTouched) {
                _state.update {
                    it.copy(draftContent = saved?.content.orEmpty(),
                        draftReplyId = saved?.replyToId, draftReplyName = saved?.replyToName)
                }
            }
        }
        load()
        loadPermissions()
    }

    fun updateDraft(content: String, replyId: String?, replyName: String?) {
        draftTouched = true
        _state.update {
            it.copy(draftContent = content, draftReplyId = replyId, draftReplyName = replyName)
        }
        val prior = lastDraftWrite
        lastDraftWrite = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                prior?.join()
                repo.saveGroupDraft("comment", postId, GroupDraft(content = content,
                    replyToId = replyId, replyToName = replyName))
            }
        }
    }

    private fun loadPermissions() = viewModelScope.launch {
        when (val result = repo.getGroup(groupId)) {
            is Resource.Success -> _state.update {
                it.copy(canManage = result.data.canManage)
            }
            else -> Unit
        }
    }

    fun load() = viewModelScope.launch { fetchComments(reset = true) }

    fun loadMore() {
        if (_state.value.isLoading || _state.value.isLoadingMore || !_state.value.hasMore) return
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch { fetchComments(reset = false) }
    }

    private suspend fun fetchComments(reset: Boolean) {
        if (reset) _state.update { it.copy(isLoading = true, error = null) }
        val cursor = if (reset) null else _state.value.comments.lastOrNull { !it.pendingSync }
        when (val result = repo.getPostCommentsPage(postId, cursor, pageSize)) {
            is Resource.Success -> _state.update { previous ->
                val comments = if (reset) result.data else (previous.comments + result.data).distinctBy { it.id }
                previous.copy(
                    comments = comments,
                    hasMore = result.data.count { !it.pendingSync } == pageSize,
                    isLoading = false,
                    isLoadingMore = false,
                    error = null,
                )
            }
            is Resource.Failure -> _state.update {
                it.copy(isLoading = false, isLoadingMore = false,
                    error = if (reset) "load_failed" else "load_more_failed")
            }
            Resource.Loading -> Unit
        }
    }

    fun add(content: String, parentId: String?, onAccepted: () -> Unit = {}) {
        val normalized = content.trim()
        if (normalized.isBlank() || _state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            when (repo.addComment(postId, normalized, parentId)) {
                is Resource.Success -> {
                    _state.update { it.copy(isSaving = false) }
                    onAccepted()
                    load()
                }
                else -> _state.update { it.copy(isSaving = false, error = "comment_failed") }
            }
        }
    }

    fun delete(commentId: String) = viewModelScope.launch {
        when (repo.deleteComment(commentId)) {
            is Resource.Success -> load()
            else -> _state.update { it.copy(error = "delete_failed") }
        }
    }

    companion object {
        fun factory(groupId: String, postId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GroupCommentsViewModel(
                    nexaApplication().container.groupRepository,
                    groupId,
                    postId,
                )
            }
        }
    }
}
