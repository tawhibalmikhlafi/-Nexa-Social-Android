package com.nexa.social.feature.pulse

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsKabaddi
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaEngagementHeader
import com.nexa.social.ui.components.NexaEngagementSortChips
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.SectionHeader
import com.nexa.social.ui.theme.NexaSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PulseScreen(
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenWorld: (String) -> Unit,
    viewModel: PulseViewModel = viewModel(factory = PulseViewModel.Factory),
    onSearch: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onMyProfile: () -> Unit = {},
    onAI: () -> Unit = {},
    openNotices: Boolean = false,
    onNoticesOpened: () -> Unit = {}
) {
    val colors = pulseColors()
    val lifecycleOwner = LocalLifecycleOwner.current
    var cityTab by rememberSaveable { mutableStateOf(PulseCityTab.TODAY) }
    var cityStack by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    LaunchedEffect(openNotices) {
        if (openNotices) {
            cityStack = arrayListOf("pulse_notices")
            onNoticesOpened()
        }
    }
    val leagueSection = cityStack.lastOrNull()
    val pulseOwner by viewModel.isOwner.collectAsStateWithLifecycle()
    val unreadNoticesCount by viewModel.unreadNoticesCount.collectAsStateWithLifecycle()
    val activeTagFilter by viewModel.activeTagFilter.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val archive by viewModel.archiveState.collectAsStateWithLifecycle()
    val daily by viewModel.dailyState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val availableWorlds by viewModel.availableWorlds.collectAsStateWithLifecycle()

    val incomingInvitesCount = remember(friendsState.challenges) {
        friendsState.challenges.count { it.isIncoming && it.status == "pending" }
    }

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
    var friendQuery by rememberSaveable { mutableStateOf("") }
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

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val prompt = daily.prompt

    // Compute expiry without a root 1Hz ticker (eliminates full-screen recomposition every second).
    val endsAt = remember(prompt?.endsAt) {
        prompt?.let { runCatching { Instant.parse(it.endsAt) }.getOrNull() }
    }
    var expired by remember(prompt?.id, endsAt) {
        mutableStateOf(endsAt?.let { Instant.now() >= it } ?: false)
    }
    LaunchedEffect(prompt?.id, endsAt) {
        val target = endsAt ?: return@LaunchedEffect
        val remainingMs = target.toEpochMilli() - System.currentTimeMillis()
        if (remainingMs > 0L) {
            delay(remainingMs)
            expired = true
            viewModel.refreshDailyIfIdle()
        } else {
            expired = true
        }
    }

    // Lifecycle-aware polling for friend challenges and periodic daily refresh.
    LaunchedEffect(prompt?.id, leagueSection, lifecycleOwner) {
        val id = prompt?.id ?: return@LaunchedEffect
        if (leagueSection in setOf("daily", "duel", "pulse_notices") || leagueSection == null) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(15_000)
                    if (!friendsState.loading && !friendsState.submitting && friendsState.respondingIds.isEmpty()) {
                        viewModel.refreshFriends(id)
                    }
                }
            }
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(120_000)
                viewModel.refreshDailyIfIdle()
                viewModel.refreshMeta()
            }
        }
    }

    val popCity: () -> Unit = {
        if (cityStack.isNotEmpty()) cityStack = ArrayList(cityStack.dropLast(1))
        else if (cityTab != PulseCityTab.TODAY) cityTab = PulseCityTab.TODAY
        else onBack()
    }
    val openCity: (String) -> Unit = { key ->
        when {
            key.startsWith("tab:") -> {
                cityTab = PulseCityTab.valueOf(key.removePrefix("tab:"))
                cityStack = arrayListOf()
            }
            key == "global_notifications" -> onNotifications()
            key == "notifications" -> {
                if (cityStack.lastOrNull() != "pulse_notices") cityStack = ArrayList(cityStack + "pulse_notices")
            }
            key == "archive" -> {
                viewModel.loadArchive()
                if (cityStack.lastOrNull() != "archive") cityStack = ArrayList(cityStack + "archive")
            }
            else -> {
                if (cityStack.lastOrNull() != key) cityStack = ArrayList(cityStack + key)
            }
        }
    }
    BackHandler(enabled = cityStack.isNotEmpty() || cityTab != PulseCityTab.TODAY, onBack = popCity)

    // Scroll to a section using semantic keys rather than brittle hardcoded indices.
    val scrollToKey: (String) -> Unit = { targetKey ->
        scope.launch {
            val found = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == targetKey }
            if (found != null) {
                listState.animateScrollToItem(found.index)
            } else {
                val fallback = when (targetKey) {
                    "sec_challenge" -> 1
                    "sec_feed_header" -> 4
                    "sec_badges" -> 4 + daily.entries.size + 1
                    "sec_friends" -> 4 + daily.entries.size + 2
                    "sec_stats" -> 4 + daily.entries.size + 3
                    else -> 0
                }
                listState.animateScrollToItem(fallback.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
            }
        }
    }

    val displayedEntries = remember(daily.entries, popularFirst, activeTagFilter) {
        val filtered = if (activeTagFilter.isNullOrBlank()) {
            daily.entries
        } else {
            val needle = "#$activeTagFilter"
            daily.entries.filter { it.body.contains(needle, ignoreCase = true) }
        }
        if (popularFirst) {
            filtered.sortedWith(compareByDescending<DailyPulseEntry> { it.reactions }.thenByDescending { it.createdAt })
        } else {
            filtered
        }
    }

    // Follows the active Nexa app theme (Light/Dark + custom accent).
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val activeLeague = leagueSection
            when {
                activeLeague == null -> {
                    Column(Modifier.fillMaxSize()) {
                        NexaTopBar(
                            title = if (cityTab == PulseCityTab.TODAY) "مدينة النبض" else cityTab.title,
                            onBack = popCity,
                            actions = {
                                IconButton(onClick = onSearch) {
                                    Icon(Icons.Rounded.Search, contentDescription = pulseText("بحث", "Search"))
                                }
                                IconButton(onClick = { openCity("pulse_notices") }) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = pulseText("إشعارات النبض", "Pulse notifications"))
                                }
                                IconButton(onClick = onMyProfile) {
                                    Icon(Icons.Rounded.Person, contentDescription = pulseText("ملفي الشخصي", "My profile"))
                                }
                            }
                        )
                        Box(Modifier.weight(1f)) {
                            PulseCityDashboard(
                                tab = cityTab,
                                promptTitle = prompt?.title,
                                promptDescription = prompt?.description,
                                onOpen = openCity,
                                owner = pulseOwner,
                                todayEntriesCount = daily.entries.size,
                                incomingInvitesCount = incomingInvitesCount,
                                unreadNoticesCount = unreadNoticesCount
                            )
                        }
                    }
                }
                activeLeague == "archive" -> {
                    PulseArchiveScreen(
                        archive = archive,
                        onBack = {
                            if (archive.selected != null) viewModel.loadArchive() else popCity()
                        },
                        onRetry = {
                            val selected = archive.selected
                            if (selected == null) viewModel.loadArchive() else viewModel.openArchivedPrompt(selected)
                        },
                        onLoadMore = {
                            val selected = archive.selected
                            if (selected == null) viewModel.loadArchive(true) else viewModel.openArchivedPrompt(selected, true)
                        },
                        onOpenPrompt = { viewModel.openArchivedPrompt(it) },
                        onOpenProfile = onOpenProfile
                    )
                }
                activeLeague in setOf("community", "media") -> {
                    PulseCityCommunity(popCity, openCity, media = activeLeague == "media")
                }
                activeLeague in setOf("kingdoms", "academy", "justice", "pulse_notices", "pulse_admin", "projects") -> {
                    key(activeLeague) {
                        PulseAdvancedScreen(activeLeague, viewModel.leagueRepository, popCity, openCity)
                    }
                }
                activeLeague in setOf("calendar", "missions", "passport", "museum", "inventory") -> {
                    key(activeLeague) {
                        PulseCityHistory(activeLeague, viewModel.leagueRepository, popCity, openCity)
                    }
                }
                activeLeague != "daily" -> {
                    key(activeLeague) {
                        PulseLeagueScreen(
                            section = activeLeague,
                            repository = viewModel.leagueRepository,
                            onBack = popCity,
                            onSection = openCity,
                            onProfile = onOpenProfile,
                            onFriendChallenges = {
                                if (cityStack.lastOrNull() != "daily") cityStack = ArrayList(cityStack + "daily")
                                showFriendChallengeDialog = true
                            },
                            onAI = onAI
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background)
                    ) {
                        NexaTopBar(
                            title = stringResource(R.string.pulse_title),
                            onBack = popCity,
                            actions = {
                                IconButton(onClick = onSearch) {
                                    Icon(Icons.Rounded.Search, contentDescription = pulseText("بحث", "Search"))
                                }
                                IconButton(onClick = { openCity("pulse_notices") }) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = pulseText("الإشعارات", "Notifications"))
                                }
                                IconButton(onClick = onMyProfile) {
                                    Icon(Icons.Rounded.Person, contentDescription = pulseText("ملفي الشخصي", "My profile"))
                                }
                                IconButton(onClick = { viewModel.refreshDaily() }, enabled = !daily.loading) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.pulse_refresh))
                                }
                            }
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
                            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
                        ) {
                            item(key = "sec_hero") {
                                PulseHero(
                                    title = stringResource(R.string.pulse_title),
                                    description = stringResource(R.string.pulse_today_description),
                                    onFeed = { scrollToKey("sec_feed_header") },
                                    onChallenge = { scrollToKey("sec_challenge") },
                                    onArchive = { openCity("archive") }
                                )
                            }

                            item(key = "sec_challenge") {
                                PulseHeroCard(
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                                    accent = colors.gold
                                ) {
                                    when {
                                        daily.loading && prompt == null -> Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                            Text(stringResource(R.string.pulse_labs_loading_today), color = colors.onSurface)
                                        }
                                        prompt == null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                daily.message ?: stringResource(R.string.pulse_labs_no_today),
                                                color = colors.onSurface
                                            )
                                            TextButton(onClick = { viewModel.refreshDaily() }) {
                                                Text(stringResource(R.string.action_retry))
                                            }
                                        }
                                        else -> {
                                            val activePrompt = requireNotNull(prompt)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = colors.gold,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        pulseText("تحدي اليوم", "Today's challenge"),
                                                        color = colors.gold,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelLarge
                                                    )
                                                    Text(
                                                        pulseDate(activePrompt.startsAt),
                                                        color = colors.onSurfaceMuted,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                    Text(
                                                        activePrompt.title,
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.onSurface
                                                    )
                                                }
                                            }
                                            if (activePrompt.description.isNotBlank()) {
                                                Text(activePrompt.description, color = colors.onSurface)
                                            }
                                            ChallengeCountdown(
                                                activePrompt.startsAt,
                                                activePrompt.endsAt,
                                                onBoundary = {
                                                    expired = true
                                                    viewModel.refreshDailyIfIdle()
                                                }
                                            )
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PulseStatusPill(
                                                    label = if (daily.myEntryId != null) "شاركت اليوم" else "لم تشارك بعد",
                                                    color = if (daily.myEntryId != null) colors.success else colors.primary
                                                )
                                                PulseStatusPill("جائزة المواجهة: 25 عملة", colors.gold)
                                            }
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                PulsePrimaryButton(
                                                    enabled = !expired,
                                                    onClick = { showFriendChallengeDialog = true },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.SportsKabaddi, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تحدّي صديق")
                                                }
                                                OutlinedButton(
                                                    onClick = { openCity("duel") },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("المواجهات")
                                                }
                                            }
                                            if (incomingInvitesCount > 0 && !expired) {
                                                Text(
                                                    "لديك $incomingInvitesCount دعوة تحدٍّ واردة",
                                                    color = colors.gold,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                friendsState.challenges
                                                    .filter { it.isIncoming && it.status == "pending" }
                                                    .take(3)
                                                    .forEach { invite ->
                                                        Row(
                                                            Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(invite.challengerName, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                                            TextButton(
                                                                enabled = invite.id !in friendsState.respondingIds,
                                                                onClick = { viewModel.respondToFriendChallenge(invite.id, true) }
                                                            ) { Text("قبول") }
                                                            TextButton(
                                                                enabled = invite.id !in friendsState.respondingIds,
                                                                onClick = { viewModel.respondToFriendChallenge(invite.id, false) }
                                                            ) { Text("رفض") }
                                                        }
                                                    }
                                            }
                                            val shareTitle = stringResource(R.string.pulse_labs_share_today)
                                            val shareText = stringResource(R.string.pulse_labs_share_text, activePrompt.title, activePrompt.description)
                                            TextButton(onClick = {
                                                context.startActivity(
                                                    Intent.createChooser(
                                                        Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                                        },
                                                        shareTitle
                                                    )
                                                )
                                            }) {
                                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(shareTitle)
                                            }
                                            Text(
                                                if (daily.myEntryId != null) stringResource(R.string.pulse_labs_joined_today)
                                                else stringResource(R.string.pulse_labs_join_today),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceMuted
                                            )
                                            if (daily.myEntryId == null && !expired) {
                                                OutlinedTextField(
                                                    value = entryText,
                                                    onValueChange = { if (it.length <= 1000) entryText = it },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    enabled = !daily.submitting,
                                                    shape = RoundedCornerShape(18.dp),
                                                    label = { Text(stringResource(R.string.pulse_labs_write_entry)) },
                                                    minLines = 2,
                                                    maxLines = 4,
                                                    trailingIcon = {
                                                        Row {
                                                            IconButton(
                                                                onClick = { imagePicker.launch("image/*") },
                                                                enabled = !daily.submitting
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.AddPhotoAlternate,
                                                                    contentDescription = stringResource(
                                                                        if (selectedImageUri == null) R.string.pulse_labs_add_image else R.string.pulse_labs_change_image
                                                                    ),
                                                                    tint = colors.primary
                                                                )
                                                            }
                                                            IconButton(
                                                                onClick = { videoPicker.launch("video/*") },
                                                                enabled = !daily.submitting
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.VideoLibrary,
                                                                    contentDescription = stringResource(
                                                                        if (selectedVideoUri == null) R.string.pulse_labs_add_video else R.string.pulse_labs_change_video
                                                                    ),
                                                                    tint = colors.secondary
                                                                )
                                                            }
                                                        }
                                                    }
                                                )
                                                Text(
                                                    stringResource(R.string.pulse_labs_media_limits),
                                                    color = colors.onSurfaceMuted,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                if (selectedImageUri != null || selectedVideoUri != null) {
                                                    TextButton(
                                                        onClick = { selectedImageUri = null; selectedVideoUri = null },
                                                        enabled = !daily.submitting
                                                    ) {
                                                        Text(stringResource(R.string.pulse_labs_remove_media), color = colors.danger)
                                                    }
                                                }
                                                TextButton(
                                                    onClick = { showWorldPicker = true },
                                                    enabled = !daily.submitting,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        selectedWorldName?.let { stringResource(R.string.pulse_labs_mention_world, it) }
                                                            ?: stringResource(R.string.pulse_labs_add_world)
                                                    )
                                                }
                                                selectedImageUri?.let { uri ->
                                                    AsyncImage(
                                                        model = uri,
                                                        contentDescription = stringResource(R.string.pulse_labs_attached_image),
                                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                                    )
                                                }
                                                selectedVideoUri?.let { uri ->
                                                    Text(stringResource(R.string.pulse_labs_video_preview), color = colors.primary)
                                                    PulseVideoPreview(uri)
                                                }
                                                Text(
                                                    "${entryText.length}/1000",
                                                    color = colors.onSurfaceMuted,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                PulsePrimaryButton(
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
                                                    enabled = PulseInputRules.validEntry(entryText, selectedImageUri, selectedVideoUri) && !daily.submitting,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        if (daily.submitting) stringResource(R.string.pulse_labs_publishing)
                                                        else stringResource(R.string.pulse_labs_publish),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                if (daily.submitting) {
                                                    daily.uploadProgress?.let { progress ->
                                                        LinearProgressIndicator(
                                                            progress = { progress.coerceIn(0f, 1f) },
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                        Text(
                                                            if (progress >= 1f) stringResource(R.string.pulse_labs_saving_entry)
                                                            else stringResource(R.string.pulse_labs_upload_progress, (progress * 100).toInt()),
                                                            color = colors.onSurface,
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    } ?: Text(
                                                        stringResource(R.string.pulse_labs_preparing_entry),
                                                        color = colors.onSurfaceMuted,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            } else if (daily.myEntryId != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        stringResource(R.string.pulse_labs_entry_published),
                                                        modifier = Modifier.weight(1f),
                                                        color = colors.success,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    IconButton(
                                                        onClick = { confirmingEntryDeletion = true },
                                                        enabled = !daily.submitting
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Delete,
                                                            contentDescription = stringResource(R.string.pulse_labs_delete_entry),
                                                            tint = colors.danger
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    daily.message?.let {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(it, color = colors.danger, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                            IconButton(onClick = { viewModel.clearMessage() }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "إخفاء", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    if (!daily.loading && daily.prompt != null) {
                                        Text(
                                            stringResource(R.string.pulse_today_entries, daily.entries.size),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.onSurfaceMuted
                                        )
                                    }
                                }
                            }

                            item(key = "sec_metrics") {
                                Column(
                                    Modifier.padding(horizontal = NexaSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PulseCompactTile(
                                            icon = Icons.Rounded.Groups,
                                            value = snapshot.totalPosts.toString(),
                                            label = pulseText("المشاركات", "Entries"),
                                            accent = colors.primary,
                                            modifier = Modifier.weight(1f)
                                        ) { scrollToKey("sec_feed_header") }
                                        PulseCompactTile(
                                            icon = Icons.Rounded.Whatshot,
                                            value = daily.entries.sumOf { it.reactions }.toString(),
                                            label = pulseText("التفاعلات", "Reactions"),
                                            accent = colors.pink,
                                            modifier = Modifier.weight(1f)
                                        ) { scrollToKey("sec_feed_header") }
                                        PulseCompactTile(
                                            icon = Icons.Rounded.EmojiEvents,
                                            value = daily.badges.count { it.isEarned }.toString(),
                                            label = pulseText("أوسمتي", "My badges"),
                                            accent = colors.gold,
                                            modifier = Modifier.weight(1f)
                                        ) { scrollToKey("sec_badges") }
                                    }
                                    Text(
                                        pulseText("إحصاءات المشاركات المحمّلة حاليًا", "Statistics for currently loaded entries"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceMuted
                                    )
                                }
                            }

                            item(key = "sec_quick_nav") {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = NexaSpacing.lg),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PulseCompactTile(Icons.Rounded.SportsKabaddi, pulseText("الأصدقاء", "Friends"), Modifier.weight(1f), accent = colors.pink) {
                                        scrollToKey("sec_friends")
                                    }
                                    PulseCompactTile(Icons.Rounded.MilitaryTech, pulseText("الأوسمة", "Badges"), Modifier.weight(1f), accent = colors.gold) {
                                        scrollToKey("sec_badges")
                                    }
                                    PulseCompactTile(Icons.Rounded.BarChart, pulseText("الإحصائيات", "Stats"), Modifier.weight(1f), accent = colors.secondary) {
                                        scrollToKey("sec_stats")
                                    }
                                    PulseCompactTile(Icons.Rounded.History, pulseText("الأرشيف", "Archive"), Modifier.weight(1f), accent = colors.primary) {
                                        openCity("archive")
                                    }
                                }
                            }

                            item(key = "sec_feed_header") {
                                Column(
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        stringResource(R.string.pulse_labs_community_entries),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    NexaEngagementSortChips(
                                        labels = listOf(
                                            stringResource(R.string.pulse_labs_latest_entries),
                                            stringResource(R.string.pulse_labs_popular_entries)
                                        ),
                                        selectedIndex = if (popularFirst) 1 else 0,
                                        onSelect = { popularFirst = it == 1 }
                                    )
                                    if (snapshot.tags.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(snapshot.tags.take(8), key = { "filter_${it.name}" }) { tag ->
                                                FilterChip(
                                                    selected = activeTagFilter == tag.name,
                                                    onClick = { viewModel.selectTagFilter(tag.name) },
                                                    label = { Text("#${tag.name}") }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            items(displayedEntries, key = { it.id }) { entry ->
                                val isOwnEntry = entry.id == daily.myEntryId
                                PulseSurfaceCard(
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                                    onClick = { selectedEntryCache = entry; selectedEntryId = entry.id }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        NexaAvatar(
                                            displayName = entry.displayName,
                                            avatarUri = entry.avatarUrl,
                                            size = 42.dp,
                                            modifier = Modifier.clickable { onOpenProfile(entry.userId) }
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onOpenProfile(entry.userId) }
                                        ) {
                                            Text(entry.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                            Text("@${entry.username}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                                        }
                                        if (isOwnEntry) {
                                            PulseStatusPill("مشاركتك", colors.primary)
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.toggleReaction(entry) },
                                            enabled = entry.id !in daily.pendingEntryReactions && !isOwnEntry && (!expired || entry.likedByMe)
                                        ) {
                                            Icon(
                                                imageVector = if (entry.likedByMe) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = if (isOwnEntry) pulseText("لا يمكنك الإعجاب بمشاركتك", "Cannot like your own entry")
                                                else stringResource(R.string.pulse_labs_like_entry),
                                                tint = when {
                                                    entry.likedByMe -> colors.pink
                                                    isOwnEntry -> colors.onSurfaceMuted.copy(alpha = 0.45f)
                                                    else -> colors.onSurface
                                                }
                                            )
                                        }
                                        Text(entry.reactions.toString(), style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                                    }
                                    if (entry.body.isNotBlank()) {
                                        Text(entry.body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                                    }
                                    entry.worldName?.let {
                                        TextButton(
                                            onClick = { entry.worldId?.let(onOpenWorld) },
                                            enabled = entry.worldId != null,
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.pulse_labs_entry_world, it), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    entry.imageUrl?.let { image ->
                                        AsyncImage(
                                            model = image,
                                            contentDescription = stringResource(R.string.pulse_labs_entry_image),
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        )
                                    }
                                    entry.videoUrl?.let { video -> PulseVideoPreview(video) }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        TextButton(onClick = { selectedEntryCache = entry; selectedEntryId = entry.id }) {
                                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (entry.commentCount > 0) "${stringResource(R.string.pulse_labs_open_discussion)} (${entry.commentCount})"
                                                else stringResource(R.string.pulse_labs_open_discussion),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        val shareTitle = stringResource(R.string.pulse_labs_discussion_share)
                                        val attribution = stringResource(R.string.pulse_labs_discussion_share_by, entry.displayName)
                                        IconButton(onClick = {
                                            val summary = if (entry.body.isBlank()) attribution else "$attribution\n${entry.body}"
                                            context.startActivity(
                                                Intent.createChooser(
                                                    Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, summary)
                                                    },
                                                    shareTitle
                                                )
                                            )
                                        }) {
                                            Icon(Icons.Rounded.Share, contentDescription = shareTitle, tint = colors.onSurfaceMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            if (daily.hasMoreEntries || daily.loadingMore) {
                                item(key = "sec_load_more") {
                                    PulsePrimaryButton(
                                        enabled = !daily.loadingMore && !daily.loading,
                                        onClick = { viewModel.loadMoreEntries() },
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg)
                                    ) {
                                        Text(
                                            if (daily.loadingMore) stringResource(R.string.pulse_labs_loading_more)
                                            else stringResource(R.string.pulse_labs_load_more)
                                        )
                                    }
                                }
                            }

                            if (!daily.loading && daily.prompt != null && displayedEntries.isEmpty()) {
                                item(key = "sec_empty_feed") {
                                    NexaEmptyState(
                                        icon = Icons.Rounded.Bolt,
                                        title = if (activeTagFilter != null) pulseText("لا توجد مشاركات بهذا الوسم", "No entries for this tag")
                                        else stringResource(R.string.pulse_labs_empty_community),
                                        body = if (activeTagFilter != null) pulseText("اضغط على الوسم لإزالة الفلتر.", "Tap the tag chip to clear the filter.")
                                        else stringResource(R.string.pulse_labs_empty_community_description)
                                    )
                                }
                            }

                            if (daily.badges.isNotEmpty()) {
                                item(key = "sec_badges") {
                                    PulseSurfaceCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                                        NexaEngagementHeader(
                                            title = stringResource(R.string.pulse_labs_badges_title),
                                            detail = stringResource(R.string.pulse_labs_badges_description),
                                            count = daily.badges.count { it.isEarned }
                                        )
                                        Text(
                                            stringResource(R.string.pulse_labs_badge_count, daily.badges.count { it.isEarned }, daily.badges.size),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.onSurface
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(daily.badges, key = { it.id }) { badge ->
                                                PulseSurfaceCard(
                                                    modifier = Modifier.width(152.dp),
                                                    accent = if (badge.isEarned) colors.gold else null,
                                                    padding = 12
                                                ) {
                                                    Icon(
                                                        imageVector = if (badge.isEarned) Icons.Rounded.MilitaryTech else Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = if (badge.isEarned) colors.gold else colors.onSurfaceMuted,
                                                        modifier = Modifier.size(28.dp).align(Alignment.CenterHorizontally)
                                                    )
                                                    Text(badge.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, fontWeight = FontWeight.Bold)
                                                    Text(badge.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                                    Text(
                                                        if (badge.isEarned) stringResource(R.string.pulse_labs_badge_earned)
                                                        else stringResource(R.string.pulse_labs_badge_not_earned),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (badge.isEarned) colors.gold else colors.onSurfaceMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "sec_friends") {
                                PulseSurfaceCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(stringResource(R.string.pulse_labs_friend_challenges), style = MaterialTheme.typography.titleMedium, color = colors.primary, fontWeight = FontWeight.Bold)
                                            Text(stringResource(R.string.pulse_labs_friend_challenges_description), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                        }
                                        TextButton(enabled = !expired && prompt != null, onClick = { showFriendChallengeDialog = true }) {
                                            Text(stringResource(R.string.pulse_labs_challenge_friend))
                                        }
                                    }
                                    if (friendsState.loading && friendsState.challenges.isEmpty()) {
                                        Text(stringResource(R.string.pulse_labs_loading_challenges), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                    } else if (friendsState.challenges.isEmpty()) {
                                        Text(stringResource(R.string.pulse_labs_no_challenges), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                    }
                                    Text("مواجهة واحدة مقبولة في اليوم • أصوات المجتمع • 25 عملة للفائز المؤهل", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                                    TextButton(onClick = { openCity("duel") }) { Text("عرض المواجهات والنتائج") }
                                    friendsState.challenges.forEach { challenge ->
                                        Column(modifier = Modifier.fillMaxWidth().padding(top = NexaSpacing.sm)) {
                                            Text(
                                                if (challenge.isIncoming) stringResource(R.string.pulse_labs_incoming_challenge, challenge.challengerName)
                                                else stringResource(R.string.pulse_labs_outgoing_challenge, challenge.challengedName),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (challenge.message.isNotBlank()) Text(challenge.message, style = MaterialTheme.typography.bodySmall)
                                            val status = when (challenge.status) {
                                                "pending" -> stringResource(R.string.pulse_labs_challenge_pending)
                                                "accepted" -> stringResource(R.string.pulse_labs_challenge_accepted)
                                                "declined" -> stringResource(R.string.pulse_labs_challenge_declined)
                                                else -> challenge.status
                                            }
                                            Text(
                                                stringResource(R.string.pulse_labs_challenge_status, status),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceMuted
                                            )
                                            if (!expired && challenge.isIncoming && challenge.status == "pending") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                                                    TextButton(
                                                        enabled = challenge.id !in friendsState.respondingIds,
                                                        onClick = { viewModel.respondToFriendChallenge(challenge.id, true) }
                                                    ) { Text(stringResource(R.string.pulse_labs_accept_challenge)) }
                                                    TextButton(
                                                        enabled = challenge.id !in friendsState.respondingIds,
                                                        onClick = { viewModel.respondToFriendChallenge(challenge.id, false) }
                                                    ) { Text(stringResource(R.string.pulse_labs_decline_challenge)) }
                                                }
                                            }
                                        }
                                    }
                                    friendsState.message?.let {
                                        Text(
                                            it,
                                            color = if (friendsState.successMessage) colors.success else colors.danger,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            item(key = "sec_stats") {
                                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                                    SectionHeader(title = stringResource(R.string.pulse_labs_community_stats))
                                    Text(
                                        stringResource(R.string.pulse_labs_community_stats_description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceMuted
                                    )
                                }
                            }
                            item(key = "sec_stats_row") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg),
                                    horizontalArrangement = Arrangement.spacedBy(NexaSpacing.md)
                                ) {
                                    PulseStat(snapshot.totalPosts.toString(), stringResource(R.string.pulse_stat_posts), Modifier.weight(1f))
                                    PulseStat(snapshot.activeToday.toString(), stringResource(R.string.pulse_stat_active), Modifier.weight(1f))
                                }
                            }

                            if (snapshot.tags.isEmpty() && snapshot.creators.isEmpty() && snapshot.worlds.isEmpty()) {
                                item(key = "sec_stats_empty") {
                                    NexaEmptyState(
                                        icon = Icons.Rounded.Bolt,
                                        title = stringResource(R.string.pulse_empty),
                                        body = stringResource(R.string.pulse_empty_body)
                                    )
                                }
                            } else {
                                if (snapshot.tags.isNotEmpty()) {
                                    item(key = "sec_tags_header") {
                                        SectionHeader(
                                            title = stringResource(R.string.pulse_trending_tags),
                                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                        )
                                    }
                                    item(key = "sec_tags_row") {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = NexaSpacing.lg),
                                            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                                        ) {
                                            items(snapshot.tags, key = { it.name }) { tag ->
                                                PulseSurfaceCard(
                                                    modifier = Modifier.width(136.dp),
                                                    accent = if (activeTagFilter == tag.name) colors.primary else null,
                                                    padding = 12,
                                                    onClick = {
                                                        viewModel.selectTagFilter(tag.name)
                                                        scrollToKey("sec_feed_header")
                                                    }
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Icon(Icons.Rounded.Tag, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                                        Text(tag.name, style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Text(
                                                        stringResource(R.string.pulse_tag_posts, tag.posts, tag.engagement),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.onSurfaceMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (snapshot.creators.isNotEmpty()) {
                                    item(key = "sec_creators_header") {
                                        SectionHeader(
                                            title = stringResource(R.string.pulse_trending_creators),
                                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                        )
                                    }
                                    items(snapshot.creators, key = { "creator_${it.user.id}" }) { creator ->
                                        CreatorRow(
                                            creator = creator,
                                            onClick = { onOpenProfile(creator.user.id) },
                                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                        )
                                    }
                                }
                                if (snapshot.worlds.isNotEmpty()) {
                                    item(key = "sec_worlds_header") {
                                        SectionHeader(
                                            title = stringResource(R.string.pulse_worlds),
                                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                        )
                                    }
                                    items(snapshot.worlds, key = { "world_${it.id}" }) { world ->
                                        WorldRow(
                                            world = world,
                                            onClick = { onOpenWorld(world.id) },
                                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showWorldPicker) {
                        AlertDialog(
                            onDismissRequest = { showWorldPicker = false },
                            title = { Text(stringResource(R.string.pulse_labs_world_picker)) },
                            text = {
                                Column(
                                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
                                ) {
                                    TextButton(
                                        onClick = { selectedWorldId = null; selectedWorldName = null; showWorldPicker = false },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(stringResource(R.string.pulse_labs_no_world)) }
                                    availableWorlds.forEach { world ->
                                        TextButton(
                                            onClick = { selectedWorldId = world.id; selectedWorldName = world.name; showWorldPicker = false },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(world.name) }
                                    }
                                    if (availableWorlds.isEmpty()) Text(stringResource(R.string.pulse_labs_no_worlds))
                                }
                            },
                            confirmButton = { TextButton(onClick = { showWorldPicker = false }) { Text(stringResource(R.string.action_close)) } }
                        )
                    }
                    if (showFriendChallengeDialog) {
                        AlertDialog(
                            onDismissRequest = { showFriendChallengeDialog = false },
                            title = { Text(stringResource(R.string.pulse_labs_challenge_picker)) },
                            text = {
                                Column(
                                    modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                                ) {
                                    Text(stringResource(R.string.pulse_labs_mutual_friends), color = colors.onSurface)
                                    friendsState.message?.takeIf { !friendsState.successMessage }?.let {
                                        Text(it, color = colors.danger)
                                    }
                                    OutlinedTextField(
                                        value = friendQuery,
                                        onValueChange = { friendQuery = it.take(100) },
                                        label = { Text("ابحث عن صديق") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("اختر صديقًا من المتابعين المتبادلين. مواجهة واحدة مقبولة في اليوم.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                    OutlinedTextField(
                                        value = friendChallengeMessage,
                                        onValueChange = { if (it.length <= 240) friendChallengeMessage = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(stringResource(R.string.pulse_labs_challenge_note)) },
                                        maxLines = 2
                                    )
                                    val filteredFriends = friendsState.friends.filter {
                                        it.displayName.contains(friendQuery.trim(), ignoreCase = true) ||
                                            it.username.contains(friendQuery.trim().removePrefix("@"), ignoreCase = true)
                                    }
                                    when {
                                        friendsState.loading -> Text(stringResource(R.string.pulse_labs_loading_friends), color = colors.onSurface)
                                        friendsState.friends.isEmpty() -> Text(stringResource(R.string.pulse_labs_no_friends))
                                        filteredFriends.isEmpty() -> Text("لا يوجد صديق مطابق للبحث", color = colors.onSurfaceMuted)
                                        else -> filteredFriends.forEach { friend ->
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
                                            ) { Text("${friend.displayName}  @${friend.username}") }
                                        }
                                    }
                                }
                            },
                            confirmButton = { TextButton(onClick = { showFriendChallengeDialog = false }) { Text(stringResource(R.string.action_close)) } }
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
                            title = { Text(stringResource(R.string.pulse_labs_delete_confirm_title)) },
                            text = { Text(stringResource(R.string.pulse_labs_delete_confirm_body)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmingEntryDeletion = false
                                    viewModel.deleteMyEntry()
                                }) { Text(stringResource(R.string.pulse_labs_delete_entry), color = colors.danger) }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmingEntryDeletion = false }) { Text(stringResource(R.string.action_cancel)) }
                            }
                        )
                    }
                }
            }
        }
        PulseCityNav(
            tab = cityTab,
            todayBadge = incomingInvitesCount,
            identityBadge = unreadNoticesCount
        ) { tab ->
            cityTab = tab
            cityStack = arrayListOf()
        }
    }
}

/** Full-screen archive replacing the cramped AlertDialog. */
@Composable
private fun PulseArchiveScreen(
    archive: PulseViewModel.ArchiveState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPrompt: (DailyPulsePrompt) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    val colors = pulseColors()
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(
            title = archive.selected?.title ?: pulseText("أرشيف التحديات", "Past challenges"),
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val archived = archive.selected
            if (archived == null) {
                items(archive.prompts, key = { it.id }) { item ->
                    PulseSurfaceCard(onClick = { onOpenPrompt(item) }, padding = 14) {
                        Text(item.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(pulseDate(item.startsAt), color = colors.gold, style = MaterialTheme.typography.labelMedium)
                        if (item.description.isNotBlank()) Text(item.description, color = colors.onSurfaceMuted)
                        Text(pulseText("عرض المشاركات", "View entries"), color = colors.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                item(key = "arch_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Text(pulseDate(archived.startsAt), color = colors.gold, style = MaterialTheme.typography.labelLarge)
                        Text(archived.description, color = colors.onSurfaceMuted)
                        PulseStatusPill(pulseText("أرشيف للقراءة فقط", "Read-only archive"), colors.onSurfaceMuted)
                    }
                }
                items(archive.entries, key = { it.id }) { entry ->
                    PulseSurfaceCard(padding = 14) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NexaAvatar(
                                displayName = entry.displayName,
                                avatarUri = entry.avatarUrl,
                                size = 38.dp,
                                modifier = Modifier.clickable { onOpenProfile(entry.userId) }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(entry.displayName, fontWeight = FontWeight.Bold)
                                Text("@${entry.username}", color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.pink, modifier = Modifier.size(16.dp))
                                Text(entry.reactions.toString(), color = colors.pink, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (entry.body.isNotBlank()) Text(entry.body)
                        entry.imageUrl?.let {
                            AsyncImage(
                                model = it,
                                contentDescription = stringResource(R.string.pulse_labs_entry_image),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            )
                        }
                        entry.videoUrl?.let { PulseVideoPreview(it) }
                    }
                }
            }
            if (archive.loading) item(key = "arch_loading") {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            }
            if (archive.failed) item(key = "arch_error") {
                PulseSurfaceCard(accent = colors.danger) {
                    Text(pulseText("تعذر تحميل الأرشيف. تحقق من الاتصال.", "Unable to load archive. Check your connection."), color = colors.danger)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                }
            }
            if (!archive.loading && !archive.failed && (if (archived == null) archive.prompts.isEmpty() else archive.entries.isEmpty())) {
                item(key = "arch_empty") {
                    Text(pulseText("لا توجد عناصر حتى الآن", "Nothing here yet"), color = colors.onSurfaceMuted)
                }
            }
            if (archive.hasMore && !archive.loading) {
                item(key = "arch_more") {
                    PulsePrimaryButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.pulse_labs_load_more))
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseStat(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = pulseColors()
    PulseSurfaceCard(modifier = modifier, accent = colors.primary) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = colors.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceMuted)
    }
}

@Composable
private fun CreatorRow(creator: PulseCreator, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = pulseColors()
    PulseSurfaceCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexaAvatar(displayName = creator.user.displayName, avatarUri = creator.user.avatarUri, size = 44.dp)
            Spacer(Modifier.size(NexaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(creator.user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("@${creator.user.username}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
            }
            Text(
                stringResource(R.string.pulse_creator_meta, creator.posts, creator.engagement),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WorldRow(world: PulseWorld, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = pulseColors()
    PulseSurfaceCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(world.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.pulse_labs_world_stats, world.posts, world.engagement), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
            }
            Text(stringResource(R.string.pulse_world_open), style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun pulseText(ar: String, en: String): String =
    if (LocalConfiguration.current.locales[0].language == "ar") ar else en

@Composable
private fun PulseHero(title: String, description: String, onFeed: () -> Unit, onChallenge: () -> Unit, onArchive: () -> Unit) {
    val colors = pulseColors()
    PulseHeroCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg), accent = colors.primary) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.radialGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.45f)))),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(54.dp)) {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w * 0.04f, h * 0.55f)
                        lineTo(w * 0.24f, h * 0.55f)
                        lineTo(w * 0.34f, h * 0.32f)
                        lineTo(w * 0.46f, h * 0.78f)
                        lineTo(w * 0.62f, h * 0.17f)
                        lineTo(w * 0.73f, h * 0.55f)
                        lineTo(w * 0.96f, h * 0.55f)
                    }
                    drawPath(path, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(path, color = Color.White, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                Text("NEXA PULSE", color = colors.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                Text(description, color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PulseCompactTile(Icons.Rounded.Bolt, pulseText("تحدي اليوم", "Daily"), Modifier.weight(1f), accent = colors.gold, onClick = onChallenge)
            PulseCompactTile(Icons.Rounded.ChatBubbleOutline, pulseText("المشاركات", "Feed"), Modifier.weight(1f), accent = colors.primary, onClick = onFeed)
            PulseCompactTile(Icons.Rounded.History, pulseText("الأرشيف", "Archive"), Modifier.weight(1f), accent = colors.secondary, onClick = onArchive)
        }
    }
}

@Composable
private fun pulseDate(timestamp: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return runCatching {
        DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", locale)
            .withZone(ZoneId.systemDefault()).format(Instant.parse(timestamp))
    }.getOrDefault(timestamp.take(10))
}
