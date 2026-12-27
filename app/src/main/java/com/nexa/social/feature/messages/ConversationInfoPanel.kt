package com.nexa.social.feature.messages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.social.core.common.Resource
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.Message
import com.nexa.social.domain.model.ReportReason
import com.nexa.social.domain.model.ReportTargetType
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.nexaGradient
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConversationInfoPanel(
    conversation: Conversation,
    messages: List<Message>,
    attachmentUrls: Map<String, String>,
    shareActivity: Boolean,
    onToggleActivity: () -> Unit,
    theme: String,
    onTheme: (String) -> Unit,
    locked: Boolean,
    onToggleLock: () -> Unit,
    onSchedule: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onOpenMessage: (String) -> Unit,
    hasOlder: Boolean = false,
    loadingOlder: Boolean = false,
    onLoadOlder: () -> Unit = {},
    onOpenMedia: (String) -> Unit = onOpenMessage
) {
    val peer = conversation.participant
    val container = rememberAppContainer()
    val safety = container.safetyRepository
    val source = container.ownerAdminDataSource
    val blockedFlow = remember(safety) { safety.observeBlockedIds() }
    val blockedIds by blockedFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val blocked = peer.id in blockedIds
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var restricted by remember(peer.id) { mutableStateOf<Boolean?>(null) }
    var common by remember(peer.id) { mutableStateOf<List<com.google.gson.JsonObject>?>(null) }
    var loaded by remember(peer.id) { mutableStateOf(false) }
    var busy by remember(peer.id) { mutableStateOf(false) }
    var status by remember(peer.id) { mutableStateOf("") }
    var confirm by remember(peer.id) { mutableStateOf<String?>(null) }
    var reportReason by remember { mutableStateOf(ReportReason.HARASSMENT) }
    var note by remember { mutableStateOf("") }
    var filter by remember(conversation.id) { mutableStateOf("VISUAL") }

    val linkRegex = remember { Regex("(?:https?://|nexasocial://)[^\\s]+") }
    val categoryCounts = remember(messages) {
        val active = messages.filter { !it.isDeleted }
        mapOf(
            "VISUAL" to active.count { it.hasChatMedia() && it.chatMediaKind() in setOf(ChatMediaKind.IMAGE, ChatMediaKind.VIDEO) },
            "IMAGE" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.IMAGE },
            "VIDEO" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.VIDEO },
            "AUDIO" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.AUDIO },
            "FILES" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.FILE },
            "LINKS" to active.count { linkRegex.containsMatchIn(it.text) },
            "STAR" to active.count { it.isStarred }
        )
    }

    LaunchedEffect(peer.id, source) {
        restricted = source?.restrictedChatIds()?.contains(peer.id)
        common = source?.commonChatGroups(peer.id)
        loaded = true
    }

    val filtered = remember(messages, filter) {
        messages.filter {
            !it.isDeleted && when (filter) {
                "VISUAL" -> it.hasChatMedia() && it.chatMediaKind() in setOf(ChatMediaKind.IMAGE, ChatMediaKind.VIDEO)
                "IMAGE" -> it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.IMAGE
                "VIDEO" -> it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.VIDEO
                "AUDIO" -> it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.AUDIO
                "FILES" -> it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.FILE
                "LINKS" -> linkRegex.containsMatchIn(it.text)
                else -> it.isStarred
            }
        }.sortedByDescending { it.timestamp }
    }

    fun openProfile() {
        onDismiss()
        DeepLinkRouter.handle(android.net.Uri.parse(DeepLinkRouter.userLink(peer.id)))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header Card
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(94.dp)
                            .border(3.dp, nexaGradient(peer.id.hashCode().toLong()), CircleShape)
                            .padding(4.dp)
                    ) {
                        NexaAvatar(peer.displayName, peer.avatarUri, size = 86.dp)
                    }
                    Text(peer.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("@${peer.username}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InfoShortcut(Icons.Default.Person, "الملف", onClick = ::openProfile)
                        InfoShortcut(Icons.Default.Search, "بحث", onClick = onSearch)
                        InfoShortcut(
                            if (conversation.mutedLocally) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                            if (conversation.mutedLocally) "مكتوم" else "كتم",
                            active = conversation.mutedLocally,
                            onClick = onMute
                        )
                        InfoShortcut(
                            Icons.Default.PushPin,
                            if (conversation.pinnedLocally) "مثبتة" else "تثبيت",
                            active = conversation.pinnedLocally,
                            onClick = onPin
                        )
                    }

                    if (status.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.14f)) {
                            Text(status, color = colors.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
                }
            }

            // Customization Group Card
            item {
                InfoCardGroup("تخصيص المحادثة") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("سمة وألوان المحادثة", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CHAT_THEME_OPTIONS.forEach { (key, label) ->
                                val pal = chatPalette(key, dark = true)
                                val active = theme == key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.clickable { onTheme(key) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(pal.outgoing, pal.outgoingEnd)))
                                            .then(
                                                if (active) Modifier.border(3.dp, colors.onSurface, CircleShape)
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (active) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.outlineVariant.copy(alpha = 0.35f))
                    InfoRow(Icons.Default.Lock, if (locked) "إلغاء قفل المحادثة" else "قفل المحادثة", "حماية إضافية على هذا الجهاز", onClick = onToggleLock)
                    if (onSchedule != null) InfoRow(Icons.Default.Schedule, "الرسائل المجدولة", "إرسال رسالة في وقت لاحق", onClick = onSchedule)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("مشاركة حالة الكتابة والتسجيل", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("إظهار «يكتب الآن…» للطرف الآخر", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        Switch(checked = shareActivity, onCheckedChange = { onToggleActivity() })
                    }
                }
            }

            // Shared Media, Files & Links
            item {
                InfoCardGroup("الوسائط والملفات والروابط") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "VISUAL" to "الوسائط",
                            "IMAGE" to "الصور",
                            "VIDEO" to "الفيديو",
                            "AUDIO" to "الصوت",
                            "FILES" to "الملفات",
                            "LINKS" to "الروابط",
                            "STAR" to "المميزة"
                        ).forEach { (k, l) ->
                            val count = categoryCounts[k] ?: 0
                            FilterChip(
                                selected = filter == k,
                                onClick = { filter = k },
                                shape = RoundedCornerShape(50),
                                label = { Text(if (count > 0) "$l ($count)" else l) }
                            )
                        }
                    }
                    Text("${filtered.size} عنصر في السجل المحمّل", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    if (filtered.isEmpty()) {
                        Text(
                            if (hasOlder) "لا توجد عناصر في السجل المحمّل. يمكنك تحميل سجل أقدم." else "لا توجد عناصر في هذا القسم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else if (filter in setOf("VISUAL", "IMAGE", "VIDEO")) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filtered.chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { m ->
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.surfaceVariant)
                                                .clickable { onOpenMedia(m.id) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ChatMediaThumbnail(m, attachmentUrls[m.id], Modifier.fillMaxSize())
                                            if (m.chatMediaKind() == ChatMediaKind.VIDEO) {
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                                                ) {
                                                    Text("فيديو", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                                }
                                            }
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        Column {
                            filtered.take(20).forEach { m ->
                                val icon = when (filter) {
                                    "VIDEO" -> Icons.Default.PlayCircle
                                    "AUDIO" -> Icons.Default.Mic
                                    "LINKS" -> Icons.Default.Link
                                    "STAR" -> Icons.Default.Star
                                    else -> Icons.Default.Description
                                }
                                val fallback = when (filter) {
                                    "VIDEO" -> "فيديو"
                                    "AUDIO" -> "رسالة صوتية"
                                    "FILES" -> "ملف"
                                    else -> "رسالة"
                                }
                                InfoRow(
                                    icon = icon,
                                    title = m.attachmentName?.takeIf { it.isNotBlank() } ?: m.text.ifBlank { fallback },
                                    subtitle = TimeUtils.relativeFromNow(m.timestamp),
                                    onClick = { if (filter in setOf("AUDIO", "FILES")) onOpenMedia(m.id) else onOpenMessage(m.id) }
                                )
                            }
                        }
                    }
                    if (hasOlder) {
                        OutlinedButton(onClick = onLoadOlder, enabled = !loadingOlder, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
                            Text(if (loadingOlder) "جارٍ تحميل السجل…" else "تحميل عناصر أقدم")
                        }
                    }
                }
            }

            // Shared Groups
            item {
                InfoCardGroup("المجموعات المشتركة") {
                    when {
                        common == null -> Text(if (loaded) "تعذر تحميل المجموعات المشتركة" else "جارٍ التحميل…", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        common!!.isEmpty() -> Text("لا توجد مجموعات مشتركة بعد.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        else -> {
                            common!!.forEach { g ->
                                val isGroup = g.get("kind").asString == "GROUP"
                                InfoRow(
                                    icon = Icons.Default.Groups,
                                    title = g.get("title").asString,
                                    subtitle = if (isGroup) "مجموعة" else "دردشة جماعية",
                                    onClick = if (isGroup) ({
                                        onDismiss()
                                        DeepLinkRouter.handle(android.net.Uri.parse(DeepLinkRouter.groupLink(g.get("id").asString)))
                                    }) else null
                                )
                            }
                        }
                    }
                }
            }

            // Privacy & Safety
            item {
                InfoCardGroup("الخصوصية والأمان") {
                    InfoRow(
                        Icons.Default.VisibilityOff,
                        if (restricted == true) "إلغاء التقييد" else "تقييد الحساب",
                        if (restricted == null) "يتطلب اتصالاً للتحقق من الحالة" else "إخفاء المحادثة والتنبيهات وحالة القراءة والكتابة",
                        enabled = !busy && restricted != null,
                        onClick = { confirm = "restrict" }
                    )
                    InfoRow(
                        Icons.Default.Block,
                        if (blocked) "إلغاء الحظر" else "حظر المستخدم",
                        "منع التواصل المباشر بين الحسابين",
                        enabled = !busy,
                        danger = true,
                        onClick = { confirm = "block" }
                    )
                    InfoRow(
                        Icons.Default.Flag,
                        "إبلاغ عن المستخدم",
                        "إرسال بلاغ إلى إدارة نيكسا",
                        enabled = !busy,
                        danger = true,
                        onClick = { confirm = "report" }
                    )
                }
                Text(
                    "الوسائط من سجل الرسائل المتاح. التثبيت والكتم ومظهر المحادثة إعدادات محلية على جهازك.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
        }
    }

    confirm?.let { action ->
        val title = when (action) {
            "block" -> if (blocked) "إلغاء الحظر؟" else "حظر ${peer.displayName}؟"
            "restrict" -> if (restricted == true) "إلغاء التقييد؟" else "تقييد ${peer.displayName}؟"
            else -> "إبلاغ عن ${peer.displayName}"
        }
        AlertDialog(
            onDismissRequest = { if (!busy) confirm = null },
            title = { Text(title) },
            text = {
                if (action == "report") {
                    Column(Modifier.heightIn(max = 330.dp)) {
                        listOf(
                            ReportReason.HARASSMENT to "مضايقة",
                            ReportReason.SPAM to "رسائل مزعجة",
                            ReportReason.IMPERSONATION to "انتحال شخصية",
                            ReportReason.HATE_SPEECH to "خطاب كراهية",
                            ReportReason.OTHER to "سبب آخر"
                        ).forEach { (r, l) ->
                            Row(Modifier.fillMaxWidth().clickable { reportReason = r }, verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = reportReason == r, onClick = { reportReason = r })
                                Text(l)
                            }
                        }
                        OutlinedTextField(note, { note = it.take(1000) }, label = { Text("تفاصيل اختيارية") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Text(
                        if (action == "block") "لن يتمكن الحسابان من إرسال رسائل مباشرة أثناء الحظر."
                        else "ستظهر الدردشة في قسم المقيّدة، ولن تصل تنبيهات الرسائل الجديدة من هذا الحساب."
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val ok = when (action) {
                                    "block" -> (if (blocked) safety.unblock(peer.id) else safety.block(peer)) is Resource.Success<*>
                                    "restrict" -> source?.setChatRestricted(peer.id, restricted != true) == true
                                    else -> safety.submitReport(ReportTargetType.USER, peer.id, reportReason, note) is Resource.Success<*>
                                }
                                if (ok && action == "restrict") restricted = restricted != true
                                status = if (ok) "تم تنفيذ الإجراء" else "تعذر تنفيذ الإجراء، تحقق من الاتصال"
                                confirm = null
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { confirm = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun InfoCardGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary, modifier = Modifier.padding(horizontal = 4.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.36f)),
            border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun InfoShortcut(icon: ImageVector, title: String, active: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (active) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (active) colors.primary else colors.onSurface, modifier = Modifier.size(21.dp))
        }
        Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val tint = when {
        danger -> colors.error
        !enabled -> colors.onSurfaceVariant
        else -> colors.primary
    }
    val textColor = if (danger) colors.error else colors.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = CircleShape, color = tint.copy(alpha = 0.14f), modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = textColor, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (onClick != null) Icon(Icons.Default.ChevronLeft, null, tint = colors.onSurfaceVariant)
    }
}
