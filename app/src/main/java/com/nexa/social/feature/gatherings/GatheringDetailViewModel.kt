package com.nexa.social.feature.gatherings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Gathering
import com.nexa.social.domain.model.accountUserId
import com.nexa.social.domain.repository.AuthRepository
import com.nexa.social.domain.repository.GatheringRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GatheringDetailViewModel(
    private val gatheringId: String,
    private val repository: GatheringRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val gathering: StateFlow<Gathering?> = repository.observeGathering(gatheringId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userId: StateFlow<String?> = authRepository.session
        .map { it.accountUserId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _failure = MutableStateFlow<FailureReason?>(null)
    val failure: StateFlow<FailureReason?> = _failure.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun toggleAttendance() = perform {
        val result = repository.toggleAttendance(gatheringId)
        if (result is Resource.Failure) _failure.value = result.reason
    }

    fun delete(onDeleted: () -> Unit) = perform {
        if (repository.deleteGathering(gatheringId)) onDeleted()
        else _failure.value = FailureReason.GENERIC
    }

    private fun perform(action: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        _failure.value = null
        viewModelScope.launch {
            try {
                action()
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        fun factory(gatheringId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                GatheringDetailViewModel(
                    gatheringId = gatheringId,
                    repository = container.gatheringRepository,
                    authRepository = container.authRepository
                )
            }
        }
    }
}
