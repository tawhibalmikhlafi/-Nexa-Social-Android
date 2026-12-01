package com.nexa.social.feature.worlds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.WorldInvitation
import com.nexa.social.domain.repository.CommunityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

data class WorldsUiState(
    val popular: List<Community> = emptyList(),
    val newWorlds: List<Community> = emptyList(),
    val suggested: List<Community> = emptyList(),
    val isEmpty: Boolean = false,
    val totalCount: Int = 0
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class WorldsViewModel(
    private val communityRepository: CommunityRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                communityRepository.refresh()
                refreshInvitations()
                kotlinx.coroutines.delay(60_000)
            }
        }
    }

    init {
        viewModelScope.launch {
            communityRepository.worldChanges().collect { communityRepository.refresh() }
        }
    }

    private val _invitations = MutableStateFlow<List<WorldInvitation>>(emptyList())
    val invitations: StateFlow<List<WorldInvitation>> = _invitations.asStateFlow()
    private val _loadingMore = MutableStateFlow(false)
    val loadingMore: StateFlow<Boolean> = _loadingMore.asStateFlow()

    init {
        viewModelScope.launch {
            refreshInvitations()
        }
    }

    private suspend fun refreshInvitations() {
        _invitations.value = runCatching { communityRepository.worldInvitations() }.getOrDefault(emptyList())
    }

    fun answerInvitation(invitationId: String, accept: Boolean) {
        viewModelScope.launch {
            if (communityRepository.respondWorldInvitation(invitationId, accept)) {
                refreshInvitations()
                communityRepository.refresh()
            }
        }
    }

    fun loadMore() {
        if (_loadingMore.value) return
        viewModelScope.launch {
            _loadingMore.value = true
            try { communityRepository.loadMoreWorlds() }
            finally { _loadingMore.value = false }
        }
    }

    private val _category = MutableStateFlow<CommunityCategory?>(null)
    val category: StateFlow<CommunityCategory?> = _category.asStateFlow()

    private val _joinedOnly = MutableStateFlow(false)
    val joinedOnly: StateFlow<Boolean> = _joinedOnly.asStateFlow()

    private val _search = MutableStateFlow("")
    val search: StateFlow<String> = _search.asStateFlow()
    private val _serverSearch = MutableStateFlow("" to emptyList<Community>())

    init {
        viewModelScope.launch {
            _search.debounce(350L).collectLatest { q ->
                val normalized = q.trim()
                _serverSearch.value = if (normalized.length >= 2) {
                    normalized to runCatching {
                        communityRepository.searchCommunities(normalized)
                    }.getOrDefault(emptyList())
                } else "" to emptyList()
            }
        }
    }

    val uiState: StateFlow<WorldsUiState> =
        combine(
            communityRepository.observeCommunities(), _category, _search, _joinedOnly, _serverSearch
        ) { communities, category, search, joinedOnly, serverSearch ->
            val query = search.trim()
            val candidates = if (query.length >= 2 && serverSearch.first == query) {
                (serverSearch.second + communities).distinctBy { it.id }
            } else communities
            val filtered = candidates.filter { community ->
                val matchesCategory = category == null || community.category == category
                val matchesJoined = !joinedOnly || community.isJoinedLocally
                val isDiscoverable = community.privacy == com.nexa.social.domain.model.WorldPrivacy.PUBLIC_LISTED || community.createdByMe || community.isJoinedLocally
                val matchesSearch = query.isBlank() ||
                    community.name.contains(query, ignoreCase = true) ||
                    community.description.contains(query, ignoreCase = true) ||
                    community.rules.any { it.contains(query, ignoreCase = true) }
                matchesCategory && matchesJoined && matchesSearch && isDiscoverable
            }
            val popular = filtered.sortedByDescending { it.sampleMemberCount }.take(4)
            val popularIds = popular.map { it.id }.toSet()
            val newWorlds = filtered.filter { it.isNew && it.id !in popularIds }.sortedByDescending { it.createdAt }.take(4)
            val shownIds = popularIds + newWorlds.map { it.id }
            WorldsUiState(
                popular = popular,
                newWorlds = newWorlds,
                suggested = filtered.filterNot { it.id in shownIds }.sortedBy { it.name.lowercase() },
                isEmpty = filtered.isEmpty(),
                totalCount = filtered.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorldsUiState())

    fun setCategory(value: CommunityCategory?) {
        _category.value = value
    }

    fun setJoinedOnly(value: Boolean) {
        _joinedOnly.value = value
    }

    fun setSearch(value: String) {
        _search.value = value
    }

    fun toggleMembership(communityId: String) {
        viewModelScope.launch { communityRepository.toggleMembership(communityId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WorldsViewModel(nexaApplication().container.communityRepository)
            }
        }
    }
}
