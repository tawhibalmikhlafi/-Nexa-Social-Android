package com.nexa.social.feature.settings.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.FailureReason
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.PrivacySettings
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.repository.AuthRepository
import com.nexa.social.domain.repository.PrivacyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PrivacyError {
    data class Network(val nonce: Long = System.currentTimeMillis()) : PrivacyError
    data class SessionExpired(val nonce: Long = System.currentTimeMillis()) : PrivacyError
    data class Permission(val nonce: Long = System.currentTimeMillis()) : PrivacyError
    data class Generic(val nonce: Long = System.currentTimeMillis()) : PrivacyError
}

data class PrivacyUiState(
    val isLoading: Boolean = true,
    val settings: PrivacySettings = PrivacySettings.safeDefaults(),
    val savingKeys: Set<String> = emptySet(),
    val error: PrivacyError? = null,
    val successNonce: Long? = null,
    val isRemote: Boolean = false,
    val loaded: Boolean = false,
) {
    val canEdit: Boolean get() = isRemote && loaded && !isLoading && savingKeys.isEmpty()
}

class PrivacyViewModel(
    private val repository: PrivacyRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PrivacyUiState())
    val state: StateFlow<PrivacyUiState> = _state.asStateFlow()

    private var accountId: String? = null
    private var work: Job? = null

    init {
        viewModelScope.launch {
            authRepository.session.map { (it as? SessionState.RemoteAccount)?.userId }
                .distinctUntilChanged().collectLatest { id ->
                    work?.cancel()
                    accountId = id
                    _state.value = PrivacyUiState(isRemote = id != null, isLoading = id != null)
                    if (id != null) reload(id)
                }
        }
    }

    fun retry() {
        val id = accountId ?: return
        if (_state.value.isLoading || work?.isActive == true) return
        work = viewModelScope.launch { reload(id) }
    }

    fun clearTransientMessages() = _state.update {
        it.copy(error = if (it.loaded) null else it.error, successNonce = null)
    }

    fun updateSettings(key: String, transform: (PrivacySettings) -> PrivacySettings) {
        val id = accountId ?: return
        val current = _state.value
        if (!current.canEdit) return
        val previous = current.settings
        val next = transform(previous)
        if (next == previous) return

        _state.update { it.copy(savingKeys = setOf(key), error = null, successNonce = null) }
        work = viewModelScope.launch {
            val result = try {
                repository.save(previous, next)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Resource.Failure(FailureReason.GENERIC)
            }
            if (accountId != id) return@launch
            when (result) {
                is Resource.Success -> _state.update {
                    it.copy(savingKeys = emptySet(), settings = result.data, successNonce = System.currentTimeMillis())
                }
                is Resource.Failure -> _state.update {
                    it.copy(savingKeys = emptySet(), error = result.reason.toPrivacyError())
                }
                Resource.Loading -> _state.update {
                    it.copy(savingKeys = emptySet(), error = PrivacyError.Generic())
                }
            }
        }
    }

    private suspend fun reload(id: String) {
        _state.update { it.copy(isLoading = true, loaded = false, error = null) }
        val result = try {
            repository.load()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            Resource.Failure(FailureReason.GENERIC)
        }
        if (accountId != id) return
        when (result) {
            is Resource.Success -> _state.update {
                it.copy(isLoading = false, loaded = true, settings = result.data)
            }
            is Resource.Failure -> _state.update {
                it.copy(isLoading = false, error = result.reason.toPrivacyError())
            }
            Resource.Loading -> _state.update { it.copy(isLoading = false, error = PrivacyError.Generic()) }
        }
    }

    private fun FailureReason.toPrivacyError(): PrivacyError = when (this) {
        FailureReason.NETWORK -> PrivacyError.Network()
        FailureReason.NOT_AUTHENTICATED -> PrivacyError.SessionExpired()
        FailureReason.PERMISSION_DENIED -> PrivacyError.Permission()
        else -> PrivacyError.Generic()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = nexaApplication()
                PrivacyViewModel(
                    repository = app.container.privacyRepository,
                    authRepository = app.container.authRepository,
                )
            }
        }
    }
}
