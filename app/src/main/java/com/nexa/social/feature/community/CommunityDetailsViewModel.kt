package com.nexa.social.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.model.WorldComment
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.repository.CommunityRepository
import com.nexa.social.domain.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

class CommunityDetailsViewModel(
    private val communityId: String,
    private val communityRepository: CommunityRepository,
    userRepository: UserRepository
) : ViewModel() {

    val myId: StateFlow<String?> = userRepository.currentUser.map { it?.id }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            communityRepository.fetchWorld(communityId)
        }
        viewModelScope.launch {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                communityRepository.refresh()
                communityRepository.refreshCommunityPosts(communityId)
                communityRepository.refreshCommunityMembers(communityId)
                kotlinx.coroutines.delay(30_000)
            }
        }
    }

    init {
        viewModelScope.launch {
            communityRepository.worldChanges().collect { table ->
                communityRepository.refresh()
                if (table == "nexa_world_posts" || table == "nexa_world_post_reactions" ||
                    table == "nexa_world_post_comments") {
                    communityRepository.refreshCommunityPosts(communityId)
                }
                if (table == "nexa_world_members") {
                    communityRepository.refreshCommunityMembers(communityId)
                }
            }
        }
    }

    val community: StateFlow<Community?> = communityRepository.observeCommunity(communityId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val members: StateFlow<List<com.nexa.social.domain.model.CommunityMember>> =
        communityRepository.observeCommunityMembers(communityId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val posts: StateFlow<List<CommunityPost>> = communityRepository.observeCommunityPosts(communityId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _notice = MutableStateFlow<String?>(null)
    val notice = _notice.asStateFlow()

    fun clearNotice() { _notice.value = null }

    fun toggleMembership() {
        viewModelScope.launch {
            val world = community.value
            if (world?.privacy == WorldPrivacy.PRIVATE && !world.isJoinedLocally) {
                val success = communityRepository.requestWorldMembership(communityId)
                _notice.value = if (success) "تم إرسال طلب الانضمام" else "تعذر إرسال الطلب"
            } else {
                communityRepository.toggleMembership(communityId)
            }
        }
    }

    private val _selectedComments = MutableStateFlow<List<WorldComment>>(emptyList())
    val selectedComments = _selectedComments.asStateFlow()
    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId = _selectedPostId.asStateFlow()
    private val _commentsBusy = MutableStateFlow(false)
    val commentsBusy = _commentsBusy.asStateFlow()

    fun openComments(postId: String) {
        _selectedPostId.value = postId
        viewModelScope.launch { refreshComments(postId) }
    }
    fun closeComments() { _selectedPostId.value = null; _selectedComments.value = emptyList() }

    private suspend fun refreshComments(postId: String) {
        _commentsBusy.value = true
        try {
            _selectedComments.value = communityRepository.worldPostComments(postId)
        } finally { _commentsBusy.value = false }
    }

    fun submitComment(text: String, parentId: String? = null, onResult: (Boolean) -> Unit = {}) {
        val postId = _selectedPostId.value ?: return
        if (text.isBlank() || _commentsBusy.value) return
        viewModelScope.launch {
            _commentsBusy.value = true
            try {
                val success = communityRepository.addWorldPostComment(postId, parentId, text)
                if (success) {
                    _commentsBusy.value = false
                    refreshComments(postId)
                    communityRepository.refreshCommunityPosts(communityId)
                }
                onResult(success)
                if (!success) _notice.value = "تعذر إضافة التعليق"
            } finally { _commentsBusy.value = false }
        }
    }

    fun deleteComment(commentId: String) {
        val postId = _selectedPostId.value ?: return
        viewModelScope.launch {
            if (communityRepository.deleteWorldPostComment(commentId)) {
                refreshComments(postId)
                communityRepository.refreshCommunityPosts(communityId)
            } else _notice.value = "تعذر حذف التعليق"
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            if (communityRepository.deleteCommunityPost(postId))
                communityRepository.refreshCommunityPosts(communityId)
            else _notice.value = "تعذر حذف المنشور"
        }
    }

    fun reportPost(postId: String, reason: String) {
        viewModelScope.launch {
            val ok = communityRepository.reportWorldPost(communityId, postId, reason)
            _notice.value = if (ok) "تم إرسال البلاغ" else "تعذر إرسال البلاغ"
        }
    }

    private val _loadingMore = MutableStateFlow(false)
    val loadingMore = _loadingMore.asStateFlow()
    fun loadMorePosts() {
        if (_loadingMore.value) return
        viewModelScope.launch {
            _loadingMore.value = true
            try {
                val result = communityRepository.loadOlderWorldPosts(communityId)
                if (result < 0) _notice.value = "تعذر تحميل المنشورات القديمة"
            } finally { _loadingMore.value = false }
        }
    }

    fun setEventAttendance(eventId: String, attending: Boolean) {
        viewModelScope.launch {
            val ok = communityRepository.setWorldEventAttendance(communityId,eventId,attending)
            if (!ok) _notice.value = "تعذر تحديث الحضور"
        }
    }

    fun togglePostLike(postId: String, reaction: String? = null) {
        viewModelScope.launch { communityRepository.toggleCommunityPostLike(communityId, postId, reaction) }
    }

    private val _publishing = MutableStateFlow(false)
    val publishing = _publishing.asStateFlow()

    private val _postError = MutableStateFlow(false)
    val postError = _postError.asStateFlow()

    fun clearPostError() { _postError.value = false }

    fun createPost(text: String, imageUris: List<String>, onCreated: () -> Unit) {
        if (text.isBlank() || _publishing.value) return
        viewModelScope.launch {
            _publishing.value = true
            _postError.value = false
            runCatching { communityRepository.createCommunityPost(communityId, text, imageUris) }
                .onSuccess { onCreated() }
                .onFailure { _postError.value = true }
            _publishing.value = false
        }
    }

    companion object {
        fun factory(communityId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CommunityDetailsViewModel(
                    communityId = communityId,
                    communityRepository = nexaApplication().container.communityRepository,
                    userRepository = nexaApplication().container.userRepository
                )
            }
        }
    }
}
