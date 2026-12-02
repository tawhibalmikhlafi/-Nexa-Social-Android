package com.nexa.social.feature.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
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

    init {
        load()
        loadPermissions()
    }

    private fun loadPermissions() = viewModelScope.launch {
        when (val result = repo.getGroup(groupId)) {
            is Resource.Success -> _state.update {
                it.copy(canManage = result.data.canManage)
            }
            else -> Unit
        }
    }

    fun load() = viewModelScope.launch {
        _state.update { it.copy(isLoading = true, error = null) }
        when (val result = repo.getPostCommentsPage(postId, null, COMMENTS_PAGE_SIZE)) {
            is Resource.Success -> _state.update {
                it.copy(
                    comments = result.data.distinctBy { comment -> comment.id },
                    isLoading = false,
                    hasMore = result.data.count { comment -> !comment.pendingSync } == COMMENTS_PAGE_SIZE,
                )
            }
            is Resource.Failure -> _state.update {
                it.copy(isLoading = false, error = "load_failed")
            }
            Resource.Loading -> Unit
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return
        val cursor = current.comments.lastOrNull { !it.pendingSync } ?: return
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val result = repo.getPostCommentsPage(postId, cursor, COMMENTS_PAGE_SIZE)) {
                is Resource.Success -> _state.update {
                    it.copy(
                        comments = (it.comments + result.data).distinctBy { comment -> comment.id },
                        isLoadingMore = false,
                        hasMore = result.data.count { comment -> !comment.pendingSync } == COMMENTS_PAGE_SIZE,
                    )
                }
                is Resource.Failure -> _state.update { it.copy(isLoadingMore = false, error = "load_more_failed") }
                Resource.Loading -> _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun add(content: String, parentId: String?, onAccepted: () -> Unit = {}) {
        val normalized = content.trim()
        if (normalized.isBlank() || _state.value.isSaving) return
        // Claim the send slot synchronously; a second tap cannot launch another request.
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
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

    private val reactingCommentIds = mutableSetOf<String>()

    fun react(commentId: String, emoji: String) {
        val comment = _state.value.comments.firstOrNull { it.id == commentId } ?: return
        if (comment.pendingSync || !reactingCommentIds.add(commentId)) return
        viewModelScope.launch {
            try {
                when (repo.toggleCommentReaction(commentId, emoji, comment.myReaction)) {
                    is Resource.Success -> _state.update { current ->
                        current.copy(comments = current.comments.map { item ->
                            if (item.id != commentId) item else {
                                val removing = comment.myReaction == emoji
                                item.copy(
                                    myReaction = if (removing) null else emoji,
                                    reactionCount = (item.reactionCount +
                                        when { removing -> -1; comment.myReaction == null -> 1; else -> 0 })
                                        .coerceAtLeast(0)
                                )
                            }
                        }, error = null)
                    }
                    else -> _state.update { it.copy(error = "reaction_failed") }
                }
            } finally {
                reactingCommentIds.remove(commentId)
            }
        }
    }

    private val deletingComments = mutableSetOf<String>()

    fun delete(commentId: String) {
        if (!deletingComments.add(commentId)) return
        viewModelScope.launch {
            try {
                when (repo.deleteComment(commentId)) {
                    is Resource.Success -> load()
                    else -> _state.update { it.copy(error = "delete_failed") }
                }
            } finally {
                deletingComments.remove(commentId)
            }
        }
    }

    companion object {
        private const val COMMENTS_PAGE_SIZE = 50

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
