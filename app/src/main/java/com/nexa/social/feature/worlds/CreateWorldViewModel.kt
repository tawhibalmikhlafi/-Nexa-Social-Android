package com.nexa.social.feature.worlds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.domain.repository.CommunityRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CreateWorldViewModel(
    private val communityId: String?,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    val isEditing: Boolean = communityId != null

    private val _isLoading = MutableStateFlow(communityId != null)
    val isLoading = _isLoading.asStateFlow()

    init {
        if (communityId != null) {
            viewModelScope.launch {
                try {
                    runCatching { communityRepository.fetchWorld(communityId) }
                } finally {
                    _isLoading.value = false
                }
            }
        }
    }

    val existing: StateFlow<Community?> = if (communityId == null) {
        kotlinx.coroutines.flow.flowOf(null).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    } else {
        communityRepository.observeCommunity(communityId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

    fun canEdit(community: Community?): Boolean = community?.createdByMe == true

    fun submit(
        name: String,
        description: String,
        category: CommunityCategory,
        privacy: WorldPrivacy,
        rules: List<String>,
        coverUri: String?,
        removeCover: Boolean,
        onResult: (FailureReason?, String?, Boolean) -> Unit
    ) {
        if (WorldFormValidation.nameError(name) != null ||
            WorldFormValidation.descriptionError(description) != null ||
            rules.size > WorldFormValidation.MAX_RULES ||
            rules.any { it.length > WorldFormValidation.RULE_MAX }) {
            onResult(FailureReason.REQUIRED, null, false)
            return
        }
        viewModelScope.launch {
            try {
                if (communityId == null) {
                    when (val result = communityRepository.createCommunity(
                        name.trim(), description.trim(), category, privacy, rules
                    )) {
                        is Resource.Success -> {
                            val coverFailed = privacy != WorldPrivacy.PRIVATE &&
                                coverUri != null &&
                                !communityRepository.updateWorldCover(result.data.id, coverUri)
                            onResult(null, result.data.id, coverFailed)
                        }
                        is Resource.Failure -> onResult(result.reason, null, false)
                        Resource.Loading -> Unit
                    }
                } else {
                    val updated = communityRepository.updateCommunity(
                        communityId, name.trim(), description.trim(), category, privacy, rules
                    )
                    if (updated != null) {
                        val coverFailed = if (privacy == WorldPrivacy.PRIVATE) false
                            else when {
                                coverUri != null ->
                                    !communityRepository.updateWorldCover(updated.id, coverUri)
                                removeCover -> !communityRepository.removeWorldCover(updated.id)
                                else -> false
                            }
                        onResult(null, updated.id, coverFailed)
                    } else onResult(FailureReason.GENERIC, null, false)
                }
            } catch (_: Exception) {
                onResult(FailureReason.GENERIC, null, false)
            }
        }
    }

    fun delete(onResult: (Boolean) -> Unit) {
        val id = communityId ?: return
        viewModelScope.launch {
            val success = runCatching { communityRepository.deleteCommunity(id) }.getOrDefault(false)
            onResult(success)
        }
    }

    companion object {
        fun factory(communityId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CreateWorldViewModel(communityId, nexaApplication().container.communityRepository)
            }
        }
    }
}
