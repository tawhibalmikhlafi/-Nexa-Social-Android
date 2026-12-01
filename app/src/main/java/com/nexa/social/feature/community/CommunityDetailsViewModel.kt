package com.nexa.social.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityPost
import com.nexa.social.domain.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

class CommunityDetailsViewModel(
    private val communityId: String,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    init {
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
                if (table == "nexa_world_posts" || table == "nexa_world_post_reactions") {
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

    fun toggleMembership() {
        viewModelScope.launch { communityRepository.toggleMembership(communityId) }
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
                    communityRepository = nexaApplication().container.communityRepository
                )
            }
        }
    }
}
