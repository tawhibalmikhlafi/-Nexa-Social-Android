package com.nexa.social.feature.wellbeing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.WellbeingPlan
import com.nexa.social.domain.model.accountUserId
import com.nexa.social.domain.model.recentPublishingActivity
import com.nexa.social.domain.repository.AuthRepository
import com.nexa.social.domain.repository.PostRepository
import com.nexa.social.domain.repository.WellbeingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class WellbeingViewModel(
    private val repository: WellbeingRepository,
    authRepository: AuthRepository,
    postRepository: PostRepository
) : ViewModel() {
    val plan = repository.plan
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WellbeingPlan())

    val accountId = authRepository.session.map { it.accountUserId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val weeklyPosts = accountId.combine(plan) { id, current ->
        id?.takeIf { current.weeklyReflection }
    }.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else postRepository.observePostsByAuthor(id)
            .map { posts -> recentPublishingActivity(posts).sumOf { it.posts } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveIntention(text: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.update { it.copy(dailyIntention = text.trim()) }
            onSaved()
        }
    }

    fun setFocusMode(enabled: Boolean) = update { it.copy(focusMode = enabled) }

    fun setQuietHours(enabled: Boolean) = update { it.copy(quietHoursEnabled = enabled) }

    fun setQuietSchedule(start: Int, end: Int) =
        update { it.copy(quietStartHour = start, quietEndHour = end) }

    fun setGoal(minutes: Int) = update { it.copy(dailyGoalMinutes = minutes) }

    fun setMindfulReminders(enabled: Boolean) = update { it.copy(mindfulReminders = enabled) }

    fun setWeeklyReflection(enabled: Boolean) = update { it.copy(weeklyReflection = enabled) }

    private fun update(transform: (WellbeingPlan) -> WellbeingPlan) {
        viewModelScope.launch { repository.update(transform) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                WellbeingViewModel(container.wellbeingRepository, container.authRepository, container.postRepository)
            }
        }
    }
}
