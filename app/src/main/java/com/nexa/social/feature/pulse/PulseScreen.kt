package com.nexa.social.feature.pulse

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaEngagementHeader
import com.nexa.social.ui.components.NexaEngagementColors
import com.nexa.social.ui.components.NexaEngagementSortChips
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.SectionHeader
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun PulseScreen(
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenWorld: (String) -> Unit,
    viewModel: PulseViewModel = viewModel(factory = PulseViewModel.Factory)
) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val daily by viewModel.dailyState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val availableWorlds by viewModel.availableWorlds.collectAsStateWithLifecycle()
    var entryText by rememberSaveable { mutableStateOf("") }
    var selectedEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEntryCache by rememberSaveable { mutableStateOf<DailyPulseEntry?>(null) }
    val selectedEntry = daily.entries.firstOrNull { it.id == selectedEntryId }
        ?: selectedEntryCache?.takeIf { it.id == selectedEntryId }
    val saveableStateHolder = rememberSaveableStateHolder()
    var confirmingEntryDeletion by rememberSaveable { mutableStateOf(false) }
    var popularFirst by rememberSaveable { mutableStateOf(false) }
    var showFriendChallengeDialog by rememberSaveable { mutableStateOf(false) }
    var friendChallengeMessage by rememberSaveable { mutableStateOf("") }
    var showWorldPicker by rememberSaveable { mutableStateOf(false) }
    var selectedWorldId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWorldName by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var selectedImageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedVideoUri by rememberSaveable { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { selectedImageUri = uri.toString(); selectedVideoUri = null }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { selectedVideoUri = uri.toString(); selectedImageUri = null }
    }

    val prompt = daily.prompt

    LaunchedEffect(Unit) {
        while (true) {
            delay(120_000)
            viewModel.refreshDailyIfIdle()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(
            title = stringResource(R.string.pulse_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = { viewModel.refreshDaily() }, enabled = !daily.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = "تحديث نبض")
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            item {
                NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg), emphasized = true, padding = 18) {
                    NexaEngagementHeader(
                        title = "⚡ نبض اليوم",
                        detail = "تحدٍّ جديد كل يوم · شارك بصورة أو فيديو أو كتابة",
                        count = if (daily.loading) null else daily.entries.size
                    )
                    when {
                        daily.loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("جارٍ تحميل تحدي اليوم…", color = MaterialTheme.colorScheme.onSurface)
                        }
                        prompt == null -> Column {
                            Text(
                                daily.message ?: "لا يوجد تحدٍ منشور الآن. سيظهر عندما يُنشر التحدي القادم.",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(onClick = { viewModel.refreshDaily() }) { Text("إعادة المحاولة") }
                        }
                        else -> {
                            val activePrompt = requireNotNull(prompt)
                            Text(activePrompt.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                            if (activePrompt.description.isNotBlank()) {
                                Text(activePrompt.description, color = MaterialTheme.colorScheme.onSurface)
                            }
                            val remaining = runCatching { Duration.between(Instant.now(), Instant.parse(activePrompt.endsAt)).toMinutes().coerceAtLeast(0) }.getOrNull()
                            Text(
                                remaining?.let { "ينتهي التحدي بعد ${it / 60} ساعة و${it % 60} دقيقة" } ?: "تحدٍ يومي من مجتمع Nexa",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = {
                                val shareText = "⚡ نبض Nexa اليوم: ${activePrompt.title}\n${activePrompt.description}\nشاركنا إجابتك داخل تطبيق Nexa Social."
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, shareText)
                                }, "مشاركة تحدّي نبض"))
                            }) { Text("↗ مشاركة تحدي اليوم") }
                            Text(
                                if (daily.myEntryId != null) "شاركت في تحدي اليوم — يمكنك استكشاف مشاركات المجتمع."
                                else "شارك بإجابة واحدة، واجعل نبض Nexa يبدأ منك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (daily.myEntryId == null) {
                                OutlinedTextField(
                                    value = entryText,
                                    onValueChange = { if (it.length <= 1000) entryText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("اكتب مشاركتك") },
                                    minLines = 2,
                                    maxLines = 4
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { imagePicker.launch("image/*") },
                                        enabled = !daily.submitting,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (selectedImageUri == null) "▧ صورة" else "تغيير الصورة") }
                                    Button(
                                        onClick = { videoPicker.launch("video/*") },
                                        enabled = !daily.submitting,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (selectedVideoUri == null) "▶ فيديو" else "تغيير الفيديو") }
                                }
                                Text(
                                    "صورة حتى 5MB أو فيديو حتى 50MB",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (selectedImageUri != null || selectedVideoUri != null) {
                                    TextButton(
                                        onClick = { selectedImageUri = null; selectedVideoUri = null },
                                        enabled = !daily.submitting
                                    ) { Text("✕ إزالة المرفق", color = MaterialTheme.colorScheme.error) }
                                }
                                TextButton(
                                    onClick = { showWorldPicker = true },
                                    enabled = !daily.submitting,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(selectedWorldName?.let { "العالم: $it" } ?: "إضافة المشاركة إلى عالم (اختياري)")
                                }
                                selectedImageUri?.let { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "الصورة المرفقة",
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    )
                                    Text("تم اختيار صورة للمشاركة", color = MaterialTheme.colorScheme.primary)
                                }
                                selectedVideoUri?.let { uri ->
                                    Text("معاينة الفيديو", color = MaterialTheme.colorScheme.primary)
                                    PulseVideoPreview(uri.toString())
                                }
                                Text(
                                    entryText.length.toString() + "/1000",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Button(
                                    onClick = {
                                        viewModel.publish(
                                            entryText, selectedImageUri, selectedVideoUri,
                                            selectedWorldId, selectedWorldName
                                        ) { published ->
                                            if (published) {
                                                entryText = ""
                                                selectedImageUri = null
                                                selectedVideoUri = null
                                                selectedWorldId = null
                                                selectedWorldName = null
                                            }
                                        }
                                    },
                                    enabled = PulseInputRules.validEntry(
                                        entryText, selectedImageUri, selectedVideoUri
                                    ) && !daily.submitting,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (daily.submitting) "جارٍ الرفع والنشر…" else "⚡ انشر مشاركتك")
                                }
                                if (daily.submitting) {
                                    daily.uploadProgress?.let { progress ->
                                        LinearProgressIndicator(
                                            progress = { progress.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            if (progress >= 1f) "تم تحميل الملف · جارٍ حفظ المشاركة"
                                            else "رفع الملف: " + (progress * 100).toInt() + "%",
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } ?: Text("جارٍ إعداد النشر...", color = MaterialTheme.colorScheme.onSurface)
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("مشاركتك منشورة", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { confirmingEntryDeletion = true }, enabled = !daily.submitting) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف مشاركتي")
                                    }
                                }
                            }
                        }
                    }
                    daily.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (!daily.loading && daily.prompt != null) {
                        Text(
                            "المشاركات المعروضة: ${daily.entries.size}" + if (daily.hasMoreEntries) " · يتوفر المزيد" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (daily.badges.isNotEmpty()) {
                item {
                    NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                        NexaEngagementHeader(
                            title = "🏅 إنجازاتك في نبض",
                            detail = "شارات حقيقية تُفتح مع نشاطك في المجتمع",
                            count = daily.badges.count { it.isEarned }
                        )
                        Text(
                            "المكتسبة: " + daily.badges.count { it.isEarned } + " من " + daily.badges.size,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        daily.badges.forEach { badge ->
                            Column(modifier = Modifier.fillMaxWidth().padding(top = NexaSpacing.md)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (badge.isEarned) "🏆" else "🔒")
                                    Text(
                                        badge.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                        color = if (badge.isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(if (badge.isEarned) "مكتسبة" else "لم تُكتسب", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🤝 تحديات الأصدقاء", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text("تحدَّ أصدقاء المتابعة المتبادلة وتابع الدعوات والنتائج.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        TextButton(onClick = { showFriendChallengeDialog = true }) { Text("تحدَّ صديقاً") }
                    }
                    if (friendsState.loading && friendsState.challenges.isEmpty()) {
                        Text("جارٍ تحميل التحديات…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (friendsState.challenges.isEmpty()) {
                        Text("لا توجد تحديات بعد. ابدأ بإرسال تحدٍّ إلى أحد أصدقائك.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    friendsState.challenges.forEach { challenge ->
                        Column(modifier = Modifier.fillMaxWidth().padding(top = NexaSpacing.md)) {
                            Text(
                                if (challenge.isIncoming) "تحدٍّ وارد من ${challenge.challengerName}" else "تحدٍّ أرسلته إلى ${challenge.challengedName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (challenge.message.isNotBlank()) Text(challenge.message, style = MaterialTheme.typography.bodySmall)
                            Text("الحالة: ${when (challenge.status) { "pending" -> "بانتظار الرد"; "accepted" -> "مقبول"; "declined" -> "مرفوض"; else -> challenge.status }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (challenge.isIncoming && challenge.status == "pending") {
                                Row(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                                    TextButton(
                                        enabled = challenge.id !in friendsState.respondingIds,
                                        onClick = { viewModel.respondToFriendChallenge(challenge.id, true) }
                                    ) { Text("✓ قبول") }
                                    TextButton(
                                        enabled = challenge.id !in friendsState.respondingIds,
                                        onClick = { viewModel.respondToFriendChallenge(challenge.id, false) }
                                    ) { Text("رفض") }
                                }
                            }
                        }
                    }
                    friendsState.message?.let {
                        Text(
                            it,
                            color = if (friendsState.successMessage) NexaEngagementColors.Aurora
                                else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            item {
                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    Text(
                        "مشاركات المجتمع",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    NexaEngagementSortChips(
                        labels = listOf("الأحدث أولاً", "الأكثر تفاعلاً"),
                        selectedIndex = if (popularFirst) 1 else 0,
                        onSelect = { popularFirst = it == 1 }
                    )
                }
            }
            items(if (popularFirst) daily.entries.sortedWith(compareByDescending<DailyPulseEntry> { it.reactions }.thenByDescending { it.createdAt }) else daily.entries, key = { it.id }) { entry ->
                NexaCard(
                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                    onClick = { selectedEntryCache = entry; selectedEntryId = entry.id },
                    emphasized = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("@${entry.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { viewModel.toggleReaction(entry) },
                            enabled = entry.id !in daily.pendingEntryReactions
                        ) {
                            Icon(
                                if (entry.likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "إعجاب",
                                tint = if (entry.likedByMe) NexaEngagementColors.Aurora
                                    else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(entry.reactions.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (entry.body.isNotBlank()) Text(entry.body, style = MaterialTheme.typography.bodyMedium)
                    entry.worldName?.let {
                        Text("في عالم $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("💬 افتح التعليقات والردود", style = MaterialTheme.typography.labelLarge, color = NexaEngagementColors.Aurora)
                    entry.imageUrl?.let { image ->
                        AsyncImage(
                            model = image,
                            contentDescription = "صورة مشاركة نبض Nexa",
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        )
                    }
                    entry.videoUrl?.let { video -> PulseVideoPreview(video) }
                }
            }
            if (daily.hasMoreEntries || daily.loadingMore) {
                item {
                    Button(
                        enabled = !daily.loadingMore && !daily.loading,
                        onClick = { viewModel.loadMoreEntries() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg)
                    ) {
                        Text(if (daily.loadingMore) "جارٍ تحميل المشاركات..." else "تحميل المزيد من المشاركات")
                    }
                }
            }
            if (!daily.loading && daily.prompt != null && daily.entries.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Filled.Bolt,
                        title = "ابدأ نبض المجتمع",
                        body = "كن أول من يشارك في تحدي اليوم."
                    )
                }
            }
            item {
                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    SectionHeader(title = "نبض المجتمع")
                    Text(
                        "الإحصاءات أدناه لمشاركات نبض المحمّلة حالياً، وتزداد عند عرض المزيد. اكتشف أفضل الوسوم والمبدعين والعوالم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(NexaSpacing.md)
                ) {
                    PulseStat(
                        value = snapshot.totalPosts.toString(),
                        label = stringResource(R.string.pulse_stat_posts),
                        modifier = Modifier.weight(1f)
                    )
                    PulseStat(
                        value = snapshot.activeToday.toString(),
                        label = stringResource(R.string.pulse_stat_active),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (snapshot.tags.isEmpty() && snapshot.creators.isEmpty() && snapshot.worlds.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Filled.Bolt,
                        title = stringResource(R.string.pulse_empty),
                        body = stringResource(R.string.pulse_empty_body)
                    )
                }
            } else {
                if (snapshot.tags.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.pulse_trending_tags),
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = NexaSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                        ) {
                            items(snapshot.tags, key = { it.name }) { tag ->
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
                                        .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm)
                                ) {
                                    Text(
                                        text = "#${tag.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.pulse_tag_posts,
                                            tag.posts,
                                            tag.engagement
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (snapshot.creators.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.pulse_trending_creators),
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        )
                    }
                    items(snapshot.creators, key = { it.user.id }) { creator ->
                        CreatorRow(
                            creator = creator,
                            onClick = { onOpenProfile(creator.user.id) },
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        )
                    }
                }

                if (snapshot.worlds.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.pulse_worlds),
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        )
                    }
                    items(snapshot.worlds, key = { it.id }) { world ->
                        WorldRow(
                            world = world,
                            onClick = { onOpenWorld(world.id) },
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "إحصاءات الوسوم والمبدعين والعوالم هنا محسوبة من مشاركات نبض الفعلية للتحدي الحالي، وليست من المنشورات العامة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                )
            }
        }
    }
    if (showWorldPicker) {
        AlertDialog(
            onDismissRequest = { showWorldPicker = false },
            title = { Text("اختر عالماً للمشاركة") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
                ) {
                    TextButton(
                        onClick = {
                            selectedWorldId = null
                            selectedWorldName = null
                            showWorldPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("بدون عالم") }
                    availableWorlds.forEach { world ->
                        TextButton(
                            onClick = {
                                selectedWorldId = world.id
                                selectedWorldName = world.name
                                showWorldPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(world.name) }
                    }
                    if (availableWorlds.isEmpty()) Text("لا توجد عوالم متاحة حالياً.")
                }
            },
            confirmButton = { TextButton(onClick = { showWorldPicker = false }) { Text("إغلاق") } }
        )
    }
    if (showFriendChallengeDialog) {
        AlertDialog(
            onDismissRequest = { showFriendChallengeDialog = false },
            title = { Text("تحدَّ أحد أصدقائك") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                ) {
                    Text("تظهر هنا الحسابات التي تتابعك وتتابعها.", color = MaterialTheme.colorScheme.onSurface)
                    friendsState.message?.takeIf { !friendsState.successMessage }?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = friendChallengeMessage,
                        onValueChange = { if (it.length <= 240) friendChallengeMessage = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("رسالة قصيرة (اختياري)") },
                        maxLines = 2
                    )
                    when {
                        friendsState.loading -> Text("جارٍ تحميل الأصدقاء…", color = MaterialTheme.colorScheme.onSurface)
                        friendsState.friends.isEmpty() -> Text("لا يوجد أصدقاء بمتابعة متبادلة حالياً.")
                        else -> friendsState.friends.forEach { friend ->
                            TextButton(
                                onClick = {
                                    viewModel.sendFriendChallenge(friend.id, friendChallengeMessage) { ok ->
                                        if (ok) {
                                            showFriendChallengeDialog = false
                                            friendChallengeMessage = ""
                                        }
                                    }
                                },
                                enabled = !friendsState.submitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${friend.displayName}  @${friend.username}")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFriendChallengeDialog = false }) { Text("إغلاق") } }
        )
    }
    selectedEntry?.let { entry ->
        saveableStateHolder.SaveableStateProvider(entry.id) {
            PulseDiscussionSheet(
                entry = entry,
                state = commentsState,
                viewModel = viewModel,
                onDismiss = { selectedEntryId = null; selectedEntryCache = null },
                onOpenProfile = onOpenProfile,
                onOpenWorld = onOpenWorld
            )
        }
    }
    if (confirmingEntryDeletion) {
        AlertDialog(
            onDismissRequest = { confirmingEntryDeletion = false },
            title = { Text("حذف مشاركتك؟") },
            text = { Text("سيُحذف نبضك وتعليقاته نهائياً. يمكنك المشاركة مجدداً في التحدي إذا كان لا يزال نشطاً.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingEntryDeletion = false
                    viewModel.deleteMyEntry()
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingEntryDeletion = false }) { Text("إلغاء") }
            }
        )
    }

}

@Composable
private fun PulseStat(value: String, label: String, modifier: Modifier = Modifier) {
    NexaCard(modifier = modifier, emphasized = true) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = NexaEngagementColors.Aurora
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CreatorRow(
    creator: PulseCreator,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexaCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexaAvatar(
                displayName = creator.user.displayName,
                avatarUri = creator.user.avatarUri,
                size = 44.dp
            )
            Spacer(Modifier.size(NexaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = creator.user.displayName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "@${creator.user.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(
                    R.string.pulse_creator_meta,
                    creator.posts,
                    creator.engagement
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun WorldRow(
    world: PulseWorld,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexaCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = world.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "مشاركات نبض: ${world.posts} • التفاعلات: ${world.engagement}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.pulse_world_open),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

