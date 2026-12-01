package com.nexa.social.feature.worlds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.domain.model.CommunityRole
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun WorldManagementScreen(
    worldId: String,
    onBack: () -> Unit,
    viewModel: WorldManagementViewModel = viewModel(
        key = "world-manage-$worldId", factory = WorldManagementViewModel.factory(worldId)
    )
) {
    val world by viewModel.world.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val myId by viewModel.myId.collectAsStateWithLifecycle()
    val requests by viewModel.requests.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    var eventTitle by rememberSaveable { mutableStateOf("") }
    var eventPlace by rememberSaveable { mutableStateOf("") }
    var eventDate by rememberSaveable { mutableStateOf("") }
    var banCandidate by remember { mutableStateOf<String?>(null) }
    var deleteReportCandidate by remember { mutableStateOf<Pair<String,String>?>(null) }
    val owner = world?.createdByMe == true
    val moderator = members.any { it.userId == myId && it.role == CommunityRole.MODERATOR }

    Column(Modifier.fillMaxSize()) {
        NexaTopBar(title = "إدارة العالم", onBack = onBack)
        if (world == null) {
            Text("جارٍ تحميل العالم...", modifier = Modifier.padding(NexaSpacing.lg))
            return@Column
        }
        if (!owner && !moderator) {
            Text("ليس لديك صلاحية إدارة هذا العالم", modifier = Modifier.padding(NexaSpacing.lg))
            return@Column
        }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = NexaSpacing.lg, vertical = NexaSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            item {
                Text("إدارة: ${world?.name.orEmpty()}", style = MaterialTheme.typography.titleLarge)
                notice?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }

            item {
                NexaCard {
                    Text("دعوة عضو", style = MaterialTheme.typography.titleMedium)
                    NexaTextField(value = username, onValueChange = { username = it },
                        label = "اسم المستخدم")
                    NexaPrimaryButton(
                        text = if (busy) "جارٍ الإرسال..." else "إرسال دعوة",
                        onClick = { viewModel.invite(username) },
                        enabled = !busy && username.trim().length >= 2
                    )
                }
            }

            item {
                Text("طلبات الانضمام (${requests.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (requests.isEmpty()) {
                item {
                    Text("لا توجد طلبات معلقة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(requests, key = { "request-${it.id}" }) { request ->
                NexaCard {
                    Text(request.displayName, style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.review(request.id, true) },
                            enabled = !busy) { Text("موافقة") }
                        TextButton(onClick = { viewModel.review(request.id, false) },
                            enabled = !busy) { Text("رفض") }
                    }
                }
            }

            item {
                Text("البلاغات (${reports.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (reports.isEmpty()) {
                item {
                    Text("لا توجد بلاغات معلقة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(reports, key = { "report-${it.id}" }) { report ->
                NexaCard {
                    Text(report.reason, style = MaterialTheme.typography.bodyMedium)
                    Text("بلاغ على منشور في العالم", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.dismissReport(report.id) }, enabled = !busy) {
                            Text("تجاهل")
                        }
                        report.postId?.let { postId ->
                            TextButton(onClick = { deleteReportCandidate = report.id to postId },
                                enabled = !busy) {
                                Text("حذف المنشور", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                Text("الأعضاء (${members.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(members, key = { "member-${it.userId}" }) { member ->
                NexaCard {
                    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "@${member.username} • ${when (member.role) {
                            CommunityRole.OWNER -> "المالك"
                            CommunityRole.MODERATOR -> "مشرف"
                            CommunityRole.MEMBER -> "عضو"
                        }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (member.role != CommunityRole.OWNER && member.userId != myId) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (owner) {
                                TextButton(onClick = {
                                    viewModel.setRole(member.userId,
                                        if (member.role == CommunityRole.MODERATOR) CommunityRole.MEMBER
                                        else CommunityRole.MODERATOR)
                                }, enabled = !busy) {
                                    Text(if (member.role == CommunityRole.MODERATOR) "إلغاء الإشراف" else "تعيين مشرف")
                                }
                            }
                            TextButton(onClick = { banCandidate = member.userId }, enabled = !busy) {
                                Text("إزالة / حظر", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                NexaCard {
                    Text("إضافة فعالية", style = MaterialTheme.typography.titleMedium)
                    NexaTextField(value = eventTitle, onValueChange = { eventTitle = it }, label = "عنوان الفعالية")
                    NexaTextField(value = eventPlace, onValueChange = { eventPlace = it }, label = "المكان أو رابط اللقاء")
                    NexaTextField(value = eventDate, onValueChange = { eventDate = it },
                        label = "الموعد: 2026-12-20 18:00")
                    NexaPrimaryButton(text = "إنشاء الفعالية", enabled = !busy && eventTitle.isNotBlank(),
                        onClick = { viewModel.addEvent(eventTitle,eventPlace,eventDate) })
                }
            }
        }
    }

    deleteReportCandidate?.let { (reportId, postId) ->
        AlertDialog(
            onDismissRequest = { deleteReportCandidate = null },
            title = { Text("حذف المنشور المُبلّغ عنه؟") },
            text = { Text("سيتم حذف المنشور من العالم وإغلاق البلاغ") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteReportedPost(reportId,postId)
                    deleteReportCandidate = null
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteReportCandidate = null }) { Text("إلغاء") }
            }
        )
    }

    banCandidate?.let { userId ->
        AlertDialog(
            onDismissRequest = { banCandidate = null },
            title = { Text("إدارة العضوية") },
            text = { Text("اختر إزالة العضو أو حظره من العالم") },
            confirmButton = {
                TextButton(onClick = { viewModel.remove(userId,true); banCandidate = null }) {
                    Text("حظر", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.remove(userId,false); banCandidate = null }) {
                        Text("إزالة")
                    }
                    TextButton(onClick = { banCandidate = null }) { Text("إلغاء") }
                }
            }
        )
    }
}
