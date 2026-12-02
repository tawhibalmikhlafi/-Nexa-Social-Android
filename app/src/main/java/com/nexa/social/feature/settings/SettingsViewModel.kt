package com.nexa.social.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.common.LocaleManager
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.NotificationType
import com.nexa.social.domain.model.FeedType
import com.nexa.social.domain.repository.AuthRepository
import com.nexa.social.domain.repository.NotificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel(
    private val preferenceStorage: PreferenceStorage,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val appContext: Context
) : ViewModel() {

    val language: StateFlow<String> = preferenceStorage.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocaleManager.SYSTEM)

    val notificationsEnabled: StateFlow<Boolean> = preferenceStorage.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val notificationCategories: StateFlow<Map<NotificationType, Boolean>> = preferenceStorage.notificationTypeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val feedType: StateFlow<FeedType> = preferenceStorage.feedType
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedType.LATEST)

    val videoAutoplay: StateFlow<Boolean> = preferenceStorage.videoAutoplay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val dataSaver: StateFlow<Boolean> = preferenceStorage.dataSaver
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val reduceMotion: StateFlow<Boolean> = preferenceStorage.reduceMotion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val fontScale: StateFlow<Float> = preferenceStorage.fontScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1.0f)

    val session: StateFlow<SessionState> = authRepository.session
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionState.None)

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _notificationStatus = MutableStateFlow(NotificationPreferenceStatus.Loading)
    val notificationStatus = _notificationStatus.asStateFlow()
    private val _action = MutableStateFlow<SettingsAction?>(null)
    val action = _action.asStateFlow()
    private var accountId: String? = null
    private var sessionKnown = false
    private var notificationSessionJob: Job? = null
    private var notificationMutation: Job? = null

    fun activateNotificationSettings() {
        if (notificationSessionJob != null) return
        notificationSessionJob = viewModelScope.launch {
            authRepository.session.map { (it as? SessionState.RemoteAccount)?.userId }.distinctUntilChanged()
                .collectLatest { uid ->
                    notificationMutation?.cancel()
                    accountId = uid
                    sessionKnown = true
                    loadNotificationPreferences()
                }
        }
    }

    private suspend fun loadNotificationPreferences() {
        val uid = accountId
        _notificationStatus.value = NotificationPreferenceStatus.Loading
        val success = uid == null || try {
            notificationRepository.syncPreferences()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
        if (accountId == uid) {
            _notificationStatus.value = if (success) NotificationPreferenceStatus.Ready
                else NotificationPreferenceStatus.LoadFailed
        }
    }

    fun retryNotificationSettings() {
        if (!sessionKnown || _notificationStatus.value != NotificationPreferenceStatus.LoadFailed) return
        _notificationStatus.value = NotificationPreferenceStatus.Loading
        notificationMutation = viewModelScope.launch { loadNotificationPreferences() }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = withContext(Dispatchers.IO) {
                cacheDirectories().sumOf { it.recursiveSize() }
            }
        }
    }

    fun clearCache() = perform(SettingsAction.ClearingCache, SettingsAction.CacheFailed) {
        val cleared = withContext(Dispatchers.IO) {
            cacheDirectories().fold(true) { cleared, directory ->
                val children = directory.listFiles()
                if (children == null) return@fold !directory.exists() && cleared
                children.fold(cleared) { result, file -> file.deleteRecursively() && result }
            }
        }
        refreshCacheSize()
        _action.value = if (cleared) SettingsAction.CacheCleared else SettingsAction.CacheFailed
    }

    private fun cacheDirectories(): List<File> = listOfNotNull(
        appContext.cacheDir,
        appContext.externalCacheDir
    )

    private fun File.recursiveSize(): Long =
        if (isFile) length() else listFiles()?.sumOf { it.recursiveSize() } ?: 0L

    fun setLanguage(tag: String) = perform(SettingsAction.ChangingLanguage, SettingsAction.LanguageFailed) {
        preferenceStorage.setLanguage(tag)
        LocaleManager.persist(appContext, tag)
        _action.value = SettingsAction.RecreateForLanguage
    }

    fun setNotificationsEnabled(enabled: Boolean) = updateNotificationPreferences {
        preferenceStorage.setNotificationsEnabled(enabled)
    }

    fun setNotificationCategory(type: NotificationType, enabled: Boolean) = updateNotificationPreferences {
        preferenceStorage.setNotificationTypeEnabled(type, enabled)
    }

    private fun updateNotificationPreferences(change: suspend () -> Unit) {
        val status = _notificationStatus.value
        if (status != NotificationPreferenceStatus.Ready && status != NotificationPreferenceStatus.SaveFailed) return
        val uid = accountId
        _notificationStatus.value = NotificationPreferenceStatus.Saving
        notificationMutation = viewModelScope.launch {
            val success = try {
                change()
                uid == null || (accountId == uid && notificationRepository.persistPreferences())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                false
            }
            if (accountId == uid) _notificationStatus.value = if (success) NotificationPreferenceStatus.Ready
                else NotificationPreferenceStatus.SaveFailed
        }
    }

    fun retryNotificationSave() = updateNotificationPreferences { }

    fun setFeedType(type: FeedType) {
        viewModelScope.launch { preferenceStorage.setFeedType(type) }
    }

    fun setVideoAutoplay(enabled: Boolean) {
        viewModelScope.launch { preferenceStorage.setVideoAutoplay(enabled) }
    }

    fun setDataSaver(enabled: Boolean) {
        viewModelScope.launch { preferenceStorage.setDataSaver(enabled) }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { preferenceStorage.setReduceMotion(enabled) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { preferenceStorage.setFontScale(scale) }
    }

    fun signOut() = perform(SettingsAction.SigningOut, SettingsAction.SignOutFailed) {
        authRepository.signOut()
        _action.value = SettingsAction.SignedOut
    }

    fun consumeAction() { _action.value = null }

    private fun perform(busy: SettingsAction, error: SettingsAction, work: suspend () -> Unit) {
        if (_action.value != null) return
        _action.value = busy
        viewModelScope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _action.value = error
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = nexaApplication()
                SettingsViewModel(
                    preferenceStorage = app.container.preferenceStorage,
                    authRepository = app.container.authRepository,
                    notificationRepository = app.container.notificationRepository,
                    appContext = app.applicationContext
                )
            }
        }
    }
}

enum class NotificationPreferenceStatus { Loading, LoadFailed, Ready, Saving, SaveFailed }

enum class SettingsAction {
    ChangingLanguage, RecreateForLanguage, LanguageFailed,
    SigningOut, SignedOut, SignOutFailed,
    ClearingCache, CacheCleared, CacheFailed,
}
