package com.nexa.social.feature.worlds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nexa.social.core.ui.nexaApplication
import com.nexa.social.domain.model.Community
import com.nexa.social.domain.model.CommunityMember
import com.nexa.social.domain.model.CommunityRole
import com.nexa.social.domain.model.WorldJoinRequest
import com.nexa.social.domain.model.WorldReport
import com.nexa.social.domain.repository.CommunityRepository
import com.nexa.social.domain.repository.UserRepository
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** World management actions are independently authorized by Postgres RLS. */
class WorldManagementViewModel(
    private val worldId: String,
    private val worlds: CommunityRepository,
    users: UserRepository
): ViewModel() {

    val world: StateFlow<Community?> = worlds.observeCommunity(worldId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val members: StateFlow<List<CommunityMember>> = worlds.observeCommunityMembers(worldId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val myId: StateFlow<String?> = users.currentUser.map { it?.id }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _requests = MutableStateFlow<List<WorldJoinRequest>>(emptyList())
    val requests = _requests.asStateFlow()
    private val _reports = MutableStateFlow<List<WorldReport>>(emptyList())
    val reports = _reports.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _notice = MutableStateFlow<String?>(null)
    val notice = _notice.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            worlds.worldChanges().collect { table ->
                if (table in setOf(
                    "nexa_world_requests", "nexa_world_members",
                    "nexa_world_reports", "nexa_world_invitations"
                )) refresh()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            worlds.refreshCommunityMembers(worldId)
            _requests.value = worlds.worldMembershipRequests(worldId)
            _reports.value = worlds.worldReports(worldId)
        }
    }

    private fun perform(successMessage: String, operation: suspend () -> Boolean) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                val ok = runCatching { operation() }.getOrDefault(false)
                _notice.value = if (ok) successMessage else "تعذرت العملية؛ تحقق من الصلاحيات والاتصال"
                if (ok) refresh()
            } finally { _busy.value = false }
        }
    }

    fun invite(username: String) {
        if (username.trim().removePrefix("@").length < 2) return
        perform("تم إرسال الدعوة") { worlds.inviteWorldMemberByUsername(worldId, username) }
    }

    fun review(requestId: String, approve: Boolean) =
        perform(if (approve) "تم قبول العضوية" else "تم رفض الطلب") {
            worlds.reviewWorldRequest(requestId, approve)
        }

    fun setRole(userId: String, role: CommunityRole) =
        perform("تم تحديث الصلاحية") { worlds.setWorldMemberRole(worldId, userId, role) }

    fun remove(userId: String, ban: Boolean) =
        perform(if (ban) "تم حظر العضو" else "تمت إزالة العضو") {
            worlds.removeWorldMember(worldId, userId, ban)
        }

    fun dismissReport(reportId: String) =
        perform("تم إغلاق البلاغ") { worlds.dismissWorldReport(reportId) }

    fun deleteReportedPost(reportId: String, postId: String) =
        perform("تم حذف المنشور وإغلاق البلاغ") {
            worlds.deleteCommunityPost(postId) && worlds.dismissWorldReport(reportId)
        }

    fun addEvent(title: String, location: String, dateTime: String) {
        val timestamp = runCatching {
            LocalDateTime.parse(dateTime.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
        if (title.trim().length < 3 || timestamp == null || timestamp <= System.currentTimeMillis()) {
            _notice.value = "أدخل عنوانًا وتاريخًا مستقبليًا بصيغة 2026-12-20 18:00"
            return
        }
        perform("تم إنشاء الفعالية") {
            worlds.createWorldEvent(worldId, title, location, timestamp)
        }
    }

    companion object {
        fun factory(worldId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = nexaApplication().container
                WorldManagementViewModel(worldId, container.communityRepository, container.userRepository)
            }
        }
    }
}
