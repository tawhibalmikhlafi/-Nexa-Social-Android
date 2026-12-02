package com.nexa.social.feature.safety

import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.BlockedUser
import com.nexa.social.domain.model.HiddenContent
import com.nexa.social.domain.model.MutedUser
import com.nexa.social.domain.repository.SafetyRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SafetyViewModel(
    private val safetyRepository: SafetyRepository
) : ViewModel() {

    val blocked: StateFlow<List<BlockedUser>> = safetyRepository.observeBlockedUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val muted: StateFlow<List<MutedUser>> = safetyRepository.observeMutedUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hidden: StateFlow<List<HiddenContent>> = safetyRepository.observeHiddenContent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _failure = MutableStateFlow<FailureReason?>(null)
    val failure = _failure.asStateFlow()

    fun unblock(userId: String) = update { safetyRepository.unblock(userId) }
    fun unmute(userId: String) = update { safetyRepository.unmute(userId) }
    fun unhide(contentId: String) = update {
        safetyRepository.unhide(contentId)
        Resource.Success(Unit)
    }

    fun clearFailure() { _failure.value = null }

    private fun update(work: suspend () -> Resource<Unit>) {
        if (_busy.value) return
        _busy.value = true
        _failure.value = null
        viewModelScope.launch {
            try {
                _failure.value = (work() as? Resource.Failure)?.reason
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _failure.value = FailureReason.GENERIC
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SafetyViewModel(nexaApplication().container.safetyRepository)
            }
        }
    }
}
