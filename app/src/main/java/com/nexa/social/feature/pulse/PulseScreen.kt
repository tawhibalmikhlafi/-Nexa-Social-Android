package com.nexa.social.feature.pulse

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEngagementHeader
import com.nexa.social.ui.components.NexaEngagementColors
import com.nexa.social.ui.components.NexaEngagementSortChips
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.feature.labs.LabsHero
import com.nexa.social.feature.labs.LabsTool
import com.nexa.social.feature.labs.rememberLabsTime
import com.nexa.social.ui.components.SectionHeader
import com.nexa.social.ui.theme.NexaSpacing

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
    openNotices:Boolean=false,
    onNoticesOpened:()->Unit={}
) {
    var cityTab by rememberSaveable { mutableStateOf(PulseCityTab.TODAY) }
    var cityStack by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    LaunchedEffect(openNotices){if(openNotices){cityStack=arrayListOf("pulse_notices");onNoticesOpened()}}
    val leagueSection = cityStack.lastOrNull()
    var pulseOwner by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) { pulseOwner=runCatching{viewModel.leagueRepository?.pulseModuleRpc("nexa_is_owner")?.asBoolean==true}.getOrDefault(false) }
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val archive by viewModel.archiveState.collectAsStateWithLifecycle()
    var showArchive by rememberSaveable { mutableStateOf(false) }
    val openArchive: () -> Unit = { viewModel.loadArchive(); showArchive = true }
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

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val prompt = daily.prompt
    val now by rememberLabsTime(5_000)
    val endsAt = remember(prompt?.endsAt) { prompt?.let { runCatching { Instant.parse(it.endsAt) }.getOrNull() } }
    val expired = endsAt?.let { now >= it.toEpochMilli() } ?: false

    LaunchedEffect(expired, daily.submitting) {
        if (expired && !daily.submitting) viewModel.refreshDailyIfIdle()
    }

    LaunchedEffect(prompt?.id,leagueSection) {
        val id=prompt?.id ?: return@LaunchedEffect
        if(leagueSection in setOf("daily","duel","pulse_notices") || leagueSection==null){
            while(true){delay(15_000);if(!friendsState.loading && !friendsState.submitting && friendsState.respondingIds.isEmpty())viewModel.refreshFriends(id)}
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(120_000)
            viewModel.refreshDailyIfIdle()
        }
    }

    val feedIndex = 4
    val badgesIndex = feedIndex + 1 + daily.entries.size +
        (if (daily.hasMoreEntries || daily.loadingMore) 1 else 0) +
        (if (!daily.loading && daily.prompt != null && daily.entries.isEmpty()) 1 else 0)
    val friendsIndex = badgesIndex + if (daily.badges.isNotEmpty()) 1 else 0
    val rankingsIndex = friendsIndex + 1
    val creatorIndex = rankingsIndex + 2 + (if (snapshot.tags.isNotEmpty()) 2 else 0)
    val worldIndex = creatorIndex + (if (snapshot.creators.isNotEmpty()) 1 + snapshot.creators.size else 0)
    val jump: (Int) -> Unit = { index ->
        scope.launch { listState.animateScrollToItem(index) }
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
            key == "notifications" -> if(cityStack.lastOrNull()!="pulse_notices") cityStack=ArrayList(cityStack+"pulse_notices")
            key == "archive" -> { cityStack = ArrayList(cityStack + "daily"); openArchive() }
            else -> if(cityStack.lastOrNull()!=key) cityStack = ArrayList(cityStack + key)
        }
    }
    BackHandler(enabled = cityStack.isNotEmpty() || cityTab != PulseCityTab.TODAY, onBack = popCity)
    MaterialTheme(colorScheme = PulsePalette.scheme) {
    Column(Modifier.fillMaxSize().background(PulseCityDesign.background)) {
    Box(Modifier.weight(1f).fillMaxWidth()) {
    val activeLeague = leagueSection
    if (activeLeague == null) {
        Column(Modifier.fillMaxSize()){
            NexaTopBar(title = if(cityTab==PulseCityTab.TODAY) "مدينة النبض" else cityTab.title, onBack=popCity, actions={
                IconButton(onClick=onSearch){Icon(Icons.Filled.Search,contentDescription="بحث")}
                IconButton(onClick={openCity("pulse_notices")}){Icon(Icons.Filled.Notifications,contentDescription="إشعارات النبض")}
                IconButton(onClick=onMyProfile){Icon(Icons.Filled.Person,contentDescription="ملفي الشخصي")}
            })
            Box(Modifier.weight(1f)){PulseCityDashboard(cityTab,prompt?.title,prompt?.description,openCity,pulseOwner)}
        }
    } else if(activeLeague in setOf("community","media")) {
        PulseCityCommunity(popCity,openCity,media=activeLeague=="media")
    } else if(activeLeague in setOf("kingdoms","academy","justice","pulse_notices","pulse_admin","projects")) {
        androidx.compose.runtime.key(activeLeague){PulseAdvancedScreen(activeLeague,viewModel.leagueRepository,popCity,openCity)}
    } else if(activeLeague in setOf("calendar","missions","passport","museum","inventory")) {
        androidx.compose.runtime.key(activeLeague){PulseCityHistory(activeLeague,viewModel.leagueRepository,popCity,openCity)}
    } else if (activeLeague != "daily") {
        androidx.compose.runtime.key(activeLeague) {
            PulseLeagueScreen(section = activeLeague, repository = viewModel.leagueRepository,
                onBack = popCity, onSection = openCity,
                onProfile = onOpenProfile, onFriendChallenges = { cityStack = ArrayList(cityStack + "daily"); showFriendChallengeDialog = true },
                onAI = onAI)
        }
    } else {
    Column(modifier = Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(PulsePalette.Night, Color(0xFF151337), PulsePalette.Night))
    )) {
        NexaTopBar(
            title = stringResource(R.string.pulse_title),
            onBack = popCity,
            actions = {
                IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, contentDescription = pulseText("بحث", "Search")) }
                IconButton(onClick = onNotifications) { Icon(Icons.Filled.Notifications, contentDescription = pulseText("الإشعارات", "Notifications")) }
                IconButton(onClick = onMyProfile) { Icon(Icons.Filled.Person, contentDescription = pulseText("ملفي الشخصي", "My profile")) }
                IconButton(onClick = { viewModel.refreshDaily() }, enabled = !daily.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.pulse_refresh))
                }
            }
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            item {
                PulseHero(
                    title = stringResource(R.string.pulse_title),
                    description = stringResource(R.string.pulse_today_description),
                    onFeed = { jump(feedIndex) },
                    onChallenge = { jump(1) },
                    onArchive = openArchive
                )
            }
            item {
                PulseGlassCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg), emphasized = true, padding = 18) {
                    when {
                        daily.loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.pulse_labs_loading_today), color = MaterialTheme.colorScheme.onSurface)
                        }
                        prompt == null -> Column {
                            Text(
                                daily.message ?: stringResource(R.string.pulse_labs_no_today),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(onClick = { viewModel.refreshDaily() }) { Text(stringResource(R.string.action_retry)) }
                        }
                        else -> {
                            val activePrompt = requireNotNull(prompt)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("🏆", fontSize = 38.sp)
                                Column(Modifier.weight(1f)) {
                                    Text(pulseText("تحدي اليوم", "Today's challenge"), color = PulsePalette.Gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    Text(pulseDate(activePrompt.startsAt), color = PulsePalette.Muted, style = MaterialTheme.typography.labelMedium)
                                    Text(activePrompt.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            if (activePrompt.description.isNotBlank()) {
                                Text(activePrompt.description, color = MaterialTheme.colorScheme.onSurface)
                            }
                            val remaining = endsAt?.let { Duration.between(Instant.ofEpochMilli(now), it) }
                            val countdown = when {
                                remaining == null -> stringResource(R.string.pulse_labs_daily_hint)
                                expired -> stringResource(R.string.pulse_labs_ended)
                                remaining.toMinutes() == 0L -> stringResource(R.string.pulse_labs_less_than_minute)
                                else -> stringResource(
                                    R.string.pulse_labs_ends_in,
                                    if (remaining.toHours() > 0L) {
                                        stringResource(R.string.pulse_labs_time_remaining_hours, remaining.toHours(), remaining.toMinutes() % 60)
                                    } else {
                                        stringResource(R.string.pulse_labs_time_remaining_minutes, remaining.toMinutes())
                                    }
                                )
                            }
                            Text("◷  " + countdown, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF30285A)).padding(10.dp), style = MaterialTheme.typography.labelLarge, color = PulsePalette.Gold)
                            val incomingCount=friendsState.challenges.count{it.isIncoming && it.status=="pending"}
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Button(enabled=!expired,onClick={showFriendChallengeDialog=true},modifier=Modifier.weight(1f)){Text("⚔ تحدي صديق")}
                                OutlinedButton(onClick={openCity("duel")},modifier=Modifier.weight(1f)){Text("المواجهات")}
                            }
                            if(incomingCount>0 && !expired){
                                Text("لديك "+incomingCount+" دعوة تحدٍّ",color=PulsePalette.Gold,fontWeight=FontWeight.Bold)
                                friendsState.challenges.filter{it.isIncoming&&it.status=="pending"}.take(3).forEach{invite->
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text(invite.challengerName,modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
                                        TextButton(enabled=invite.id !in friendsState.respondingIds,onClick={viewModel.respondToFriendChallenge(invite.id,true)}){Text("قبول")}
                                        TextButton(enabled=invite.id !in friendsState.respondingIds,onClick={viewModel.respondToFriendChallenge(invite.id,false)}){Text("رفض")}
                                    }
                                }
                            }
                            val shareTitle = stringResource(R.string.pulse_labs_share_today)
                            val shareText = stringResource(R.string.pulse_labs_share_text, activePrompt.title, activePrompt.description)
                            TextButton(onClick = {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }, shareTitle))
                            }) { Text(shareTitle) }
                            Text(
                                if (daily.myEntryId != null) stringResource(R.string.pulse_labs_joined_today)
                                else stringResource(R.string.pulse_labs_join_today),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (daily.myEntryId == null && !expired) {
                                OutlinedTextField(
                                    value = entryText,
                                    onValueChange = { if (it.length <= 1000) entryText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !daily.submitting,
                                    shape = RoundedCornerShape(20.dp),
                                    label = { Text(stringResource(R.string.pulse_labs_write_entry)) },
                                    minLines = 2,
                                    maxLines = 4,
                                    trailingIcon = {
                                        Row {
                                            IconButton(onClick = { imagePicker.launch("image/*") }, enabled = !daily.submitting) {
                                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = stringResource(if (selectedImageUri == null) R.string.pulse_labs_add_image else R.string.pulse_labs_change_image), tint = PulsePalette.Lilac)
                                            }
                                            IconButton(onClick = { videoPicker.launch("video/*") }, enabled = !daily.submitting) {
                                                Icon(Icons.Filled.VideoLibrary, contentDescription = stringResource(if (selectedVideoUri == null) R.string.pulse_labs_add_video else R.string.pulse_labs_change_video), tint = PulsePalette.Cyan)
                                            }
                                        }
                                    }
                                )
                                Text(
                                    stringResource(R.string.pulse_labs_media_limits),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (selectedImageUri != null || selectedVideoUri != null) {
                                    TextButton(
                                        onClick = { selectedImageUri = null; selectedVideoUri = null },
                                        enabled = !daily.submitting
                                    ) { Text(stringResource(R.string.pulse_labs_remove_media), color = MaterialTheme.colorScheme.error) }
                                }
                                TextButton(
                                    onClick = { showWorldPicker = true },
                                    enabled = !daily.submitting,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(selectedWorldName?.let { stringResource(R.string.pulse_labs_mention_world, it) } ?: stringResource(R.string.pulse_labs_add_world))
                                }
                                selectedImageUri?.let { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = stringResource(R.string.pulse_labs_attached_image),
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    )
                                }
                                selectedVideoUri?.let { uri ->
                                    Text(stringResource(R.string.pulse_labs_video_preview), color = MaterialTheme.colorScheme.primary)
                                    PulseVideoPreview(uri.toString())
                                }
                                Text(
                                    entryText.length.toString() + "/1000",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                PulseActionButton(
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
                                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (daily.submitting) stringResource(R.string.pulse_labs_publishing) else stringResource(R.string.pulse_labs_publish), fontWeight = FontWeight.Bold)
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
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } ?: Text(stringResource(R.string.pulse_labs_preparing_entry), color = MaterialTheme.colorScheme.onSurface)
                                }
                            } else if (daily.myEntryId != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.pulse_labs_entry_published), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { confirmingEntryDeletion = true }, enabled = !daily.submitting) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.pulse_labs_delete_entry))
                                    }
                                }
                            }
                        }
                    }
                    daily.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (!daily.loading && daily.prompt != null) {
                        Text(
                            stringResource(R.string.pulse_today_entries, daily.entries.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = NexaSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulseMetric("👥", snapshot.totalPosts.toString(), pulseText("المشاركات", "Entries"), PulsePalette.Cyan, Modifier.weight(1f)) { jump(feedIndex) }
                        PulseMetric("🔥", daily.entries.sumOf { it.reactions }.toString(), pulseText("التفاعلات", "Reactions"), PulsePalette.Pink, Modifier.weight(1f)) { jump(feedIndex) }
                        PulseMetric("🏆", daily.badges.count { it.isEarned }.toString(), pulseText("أوسمتي", "My badges"), PulsePalette.Gold, Modifier.weight(1f)) { jump(if (daily.badges.isNotEmpty()) badgesIndex else friendsIndex) }
                    }
                    Text(pulseText("إحصاءات المشاركات المحمّلة حاليًا", "Statistics for currently loaded entries"), style = MaterialTheme.typography.labelSmall, color = PulsePalette.Muted)
                }
            }
            item {
                Column(Modifier.padding(horizontal = NexaSpacing.lg), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PulseLeagueLauncher(onOpen = openCity)
                    PulseGlassCard(accent = PulsePalette.Pink) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("⚔️", fontSize = 38.sp)
                            Column(Modifier.weight(1f)) {
                                Text(pulseText("ساحة المواجهات", "Challenge arena"), fontWeight = FontWeight.Bold, color = Color.White, style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(R.string.pulse_labs_friend_challenges_description), color = PulsePalette.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        PulseActionButton(onClick = { showFriendChallengeDialog = true }, enabled = prompt != null && !expired && !daily.loading, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.pulse_labs_challenge_friend), fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulseShortcut("👥", pulseText("الأصدقاء", "Friends"), Modifier.weight(1f)) { jump(friendsIndex) }
                        PulseShortcut("👑", pulseText("المبدعون", "Creators"), Modifier.weight(1f)) { jump(if (snapshot.creators.isNotEmpty()) creatorIndex else rankingsIndex) }
                        PulseShortcut("🌐", pulseText("العوالم", "Worlds"), Modifier.weight(1f)) { jump(if (snapshot.worlds.isNotEmpty()) worldIndex else rankingsIndex) }
                        PulseShortcut("🏅", pulseText("الأوسمة", "Badges"), Modifier.weight(1f)) { jump(if (daily.badges.isNotEmpty()) badgesIndex else friendsIndex) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PulseShortcut("#", pulseText("الوسوم", "Trending tags"), Modifier.weight(1f)) { jump(if (snapshot.tags.isNotEmpty()) rankingsIndex + 2 else rankingsIndex) }
                        PulseShortcut("📊", pulseText("الإحصائيات", "Statistics"), Modifier.weight(1f)) { jump(rankingsIndex) }
                        PulseShortcut("📅", pulseText("التحديات السابقة", "Past challenges"), Modifier.weight(1f), openArchive)
                    }
                }
            }
            item {
                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    Text(
                        stringResource(R.string.pulse_labs_community_entries),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    NexaEngagementSortChips(
                        labels = listOf(stringResource(R.string.pulse_labs_latest_entries), stringResource(R.string.pulse_labs_popular_entries)),
                        selectedIndex = if (popularFirst) 1 else 0,
                        onSelect = { popularFirst = it == 1 }
                    )
                }
            }
            items(if (popularFirst) daily.entries.sortedWith(compareByDescending<DailyPulseEntry> { it.reactions }.thenByDescending { it.createdAt }) else daily.entries, key = { it.id }) { entry ->
                PulseGlassCard(
                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                    onClick = { selectedEntryCache = entry; selectedEntryId = entry.id },
                    emphasized = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NexaAvatar(displayName = entry.displayName, avatarUri = entry.avatarUrl, size = 44.dp, modifier = Modifier.clickable { onOpenProfile(entry.userId) })
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("@${entry.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { viewModel.toggleReaction(entry) },
                            enabled = entry.id !in daily.pendingEntryReactions && entry.id!=daily.myEntryId && (!expired || entry.likedByMe)
                        ) {
                            Icon(
                                if (entry.likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.pulse_labs_like_entry),
                                tint = if (entry.likedByMe) NexaEngagementColors.Aurora
                                    else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(entry.reactions.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (entry.body.isNotBlank()) Text(entry.body, style = MaterialTheme.typography.bodyMedium)
                    entry.worldName?.let {
                        Text(stringResource(R.string.pulse_labs_entry_world, it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    entry.imageUrl?.let { image ->
                        AsyncImage(
                            model = image,
                            contentDescription = stringResource(R.string.pulse_labs_entry_image),
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        )
                    }
                    entry.videoUrl?.let { video -> PulseVideoPreview(video) }
                    TextButton(onClick = { selectedEntryCache = entry; selectedEntryId = entry.id }) {
                        Text("💬  " + stringResource(R.string.pulse_labs_open_discussion), color = PulsePalette.Lilac, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (daily.hasMoreEntries || daily.loadingMore) {
                item {
                    Button(
                        enabled = !daily.loadingMore && !daily.loading,
                        onClick = { viewModel.loadMoreEntries() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg)
                    ) {
                        Text(if (daily.loadingMore) stringResource(R.string.pulse_labs_loading_more) else stringResource(R.string.pulse_labs_load_more))
                    }
                }
            }
            if (!daily.loading && daily.prompt != null && daily.entries.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Filled.Bolt,
                        title = stringResource(R.string.pulse_labs_empty_community),
                        body = stringResource(R.string.pulse_labs_empty_community_description)
                    )
                }
            }
            if (daily.badges.isNotEmpty()) {
                item {
                    PulseGlassCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                        NexaEngagementHeader(
                            title = stringResource(R.string.pulse_labs_badges_title),
                            detail = stringResource(R.string.pulse_labs_badges_description),
                            count = daily.badges.count { it.isEarned }
                        )
                        Text(
                            stringResource(R.string.pulse_labs_badge_count, daily.badges.count { it.isEarned }, daily.badges.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(daily.badges, key = { it.id }) { badge ->
                                PulseGlassCard(modifier = Modifier.width(144.dp), accent = if (badge.isEarned) PulsePalette.Gold else PulsePalette.Lilac, padding = 12) {
                                    Text(if (badge.isEarned) "🏆" else "🔒", fontSize = 30.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                                    Text(badge.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(badge.description, style = MaterialTheme.typography.bodySmall, color = PulsePalette.Muted)
                                    Text(if (badge.isEarned) stringResource(R.string.pulse_labs_badge_earned) else stringResource(R.string.pulse_labs_badge_not_earned), style = MaterialTheme.typography.labelSmall, color = if (badge.isEarned) PulsePalette.Gold else PulsePalette.Muted)
                                }
                            }
                        }
                    }
                }
            }
            item {
                PulseGlassCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.pulse_labs_friend_challenges), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.pulse_labs_friend_challenges_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        TextButton(enabled=!expired && prompt!=null,onClick = { showFriendChallengeDialog = true }) { Text(stringResource(R.string.pulse_labs_challenge_friend)) }
                    }
                    if (friendsState.loading && friendsState.challenges.isEmpty()) {
                        Text(stringResource(R.string.pulse_labs_loading_challenges), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (friendsState.challenges.isEmpty()) {
                        Text(stringResource(R.string.pulse_labs_no_challenges), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("مواجهة واحدة مقبولة في اليوم • أصوات المجتمع • 25 عملة للفائز المؤهل",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick={openCity("duel")}){Text("عرض المواجهات والنتائج")}
                    friendsState.challenges.forEach { challenge ->
                        Column(modifier = Modifier.fillMaxWidth().padding(top = NexaSpacing.md)) {
                            Text(
                                if (challenge.isIncoming) stringResource(R.string.pulse_labs_incoming_challenge, challenge.challengerName) else stringResource(R.string.pulse_labs_outgoing_challenge, challenge.challengedName),
                                style = MaterialTheme.typography.titleSmall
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            color = if (friendsState.successMessage) NexaEngagementColors.Aurora
                                else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            item {
                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    SectionHeader(title = stringResource(R.string.pulse_labs_community_stats))
                    Text(
                        stringResource(R.string.pulse_labs_community_stats_description),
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

        }
    }
    if (showArchive) {
        AlertDialog(
            onDismissRequest = { showArchive = false },
            title = { Text(archive.selected?.title ?: pulseText("التحديات السابقة", "Past challenges"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val archived = archive.selected
                    if (archived == null) {
                        items(archive.prompts, key = { it.id }) { item ->
                            PulseGlassCard(onClick = { viewModel.openArchivedPrompt(item) }, padding = 12) {
                                Text(item.title, fontWeight = FontWeight.Bold)
                                Text(pulseDate(item.startsAt), color = PulsePalette.Gold, style = MaterialTheme.typography.labelMedium)
                                if (item.description.isNotBlank()) Text(item.description, color = PulsePalette.Muted)
                                Text(pulseText("عرض المشاركات", "View entries"), color = PulsePalette.Lilac)
                            }
                        }
                    } else {
                        item {
                            Text(pulseDate(archived.startsAt), color = PulsePalette.Gold)
                            Text(archived.description, color = PulsePalette.Muted)
                            Text(pulseText("أرشيف للقراءة فقط", "Read-only archive"), color = PulsePalette.Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        items(archive.entries, key = { it.id }) { entry ->
                            PulseGlassCard(padding = 12) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NexaAvatar(displayName = entry.displayName, avatarUri = entry.avatarUrl, size = 36.dp, modifier = Modifier.clickable { showArchive = false; onOpenProfile(entry.userId) })
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.displayName, fontWeight = FontWeight.Bold)
                                        Text("@${entry.username}", color = PulsePalette.Muted, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("♥ ${entry.reactions}", color = PulsePalette.Pink)
                                }
                                if (entry.body.isNotBlank()) Text(entry.body)
                                entry.imageUrl?.let { AsyncImage(model = it, contentDescription = stringResource(R.string.pulse_labs_entry_image), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) }
                                entry.videoUrl?.let { PulseVideoPreview(it) }
                            }
                        }
                    }
                    if (archive.loading) item { CircularProgressIndicator(Modifier.size(28.dp)) }
                    if (archive.failed) item {
                        Text(pulseText("تعذر تحميل الأرشيف. تحقق من الاتصال.", "Unable to load archive. Check your connection."), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { if (archived == null) viewModel.loadArchive() else viewModel.openArchivedPrompt(archived) }) { Text(stringResource(R.string.action_retry)) }
                    }
                    if (!archive.loading && !archive.failed && (if (archived == null) archive.prompts.isEmpty() else archive.entries.isEmpty())) item {
                        Text(pulseText("لا توجد عناصر حتى الآن", "Nothing here yet"), color = PulsePalette.Muted)
                    }
                    if (archive.hasMore && !archive.loading) item {
                        PulseActionButton(onClick = { if (archived == null) viewModel.loadArchive(true) else viewModel.openArchivedPrompt(archived, true) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.pulse_labs_load_more))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showArchive = false }) { Text(stringResource(R.string.action_close)) } },
            dismissButton = { if (archive.selected != null) TextButton(onClick = { viewModel.loadArchive() }) { Text(pulseText("رجوع للأرشيف", "Back to archive")) } }
        )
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
                        onClick = {
                            selectedWorldId = null
                            selectedWorldName = null
                            showWorldPicker = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.pulse_labs_no_world)) }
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
                    Text(stringResource(R.string.pulse_labs_mutual_friends), color = MaterialTheme.colorScheme.onSurface)
                    friendsState.message?.takeIf { !friendsState.successMessage }?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = friendChallengeMessage,
                        onValueChange = { if (it.length <= 240) friendChallengeMessage = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.pulse_labs_challenge_note)) },
                        maxLines = 2
                    )
                    when {
                        friendsState.loading -> Text(stringResource(R.string.pulse_labs_loading_friends), color = MaterialTheme.colorScheme.onSurface)
                        friendsState.friends.isEmpty() -> Text(stringResource(R.string.pulse_labs_no_friends))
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
                }) { Text(stringResource(R.string.pulse_labs_delete_entry), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingEntryDeletion = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
    } // Daily Pulse
    } // weighted content
    PulseCityNav(cityTab) { tab -> cityTab=tab; cityStack=arrayListOf() }
    } // city shell
    } // Pulse-only MaterialTheme

}

@Composable
private fun PulseStat(value: String, label: String, modifier: Modifier = Modifier) {
    PulseGlassCard(modifier = modifier, emphasized = true) {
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
    PulseGlassCard(modifier = modifier, onClick = onClick) {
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
    PulseGlassCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = world.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(R.string.pulse_labs_world_stats, world.posts, world.engagement),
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



private object PulsePalette {
    val Night = Color(0xFF0B0B22)
    val Lilac = Color(0xFFC9A5FF)
    val Cyan = Color(0xFF75E5FF)
    val Pink = Color(0xFFFF81D3)
    val Gold = Color(0xFFFFD27C)
    val Muted = Color(0xFFD1CDEA)
    val scheme = darkColorScheme(
        primary = Lilac, onPrimary = Color(0xFF23114D),
        secondary = Cyan, onSecondary = Night,
        tertiary = Gold, onTertiary = Night,
        background = Night, onBackground = Color.White,
        surface = Color(0xFF191735), onSurface = Color.White,
        surfaceVariant = Color(0xFF2A2552), onSurfaceVariant = Muted,
        outline = Color(0xFF9C79F0), outlineVariant = Color(0xFF514775),
        error = Color(0xFFFFA7B4)
    )
}

@Composable
private fun pulseText(ar: String, en: String): String =
    if (LocalConfiguration.current.locales[0].language == "ar") ar else en

@Composable
internal fun PulseGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Int = 16,
    emphasized: Boolean = false,
    accent: Color = PulsePalette.Lilac,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2B2458), Color(0xFF171831), Color(0xFF201638))))
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = if (emphasized) 0.95f else 0.65f), Color(0xFF43406C), accent.copy(alpha = 0.35f))), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        content = content
    )
}

@Composable
internal fun PulseActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.clip(shape).background(
            Brush.horizontalGradient(if (enabled) listOf(Color(0xFF6A29D8), Color(0xFFBD247F), Color(0xFFB64812)) else listOf(Color(0xFF39334F), Color(0xFF39334F)))
        ).heightIn(min = 50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White, disabledContainerColor = Color.Transparent, disabledContentColor = PulsePalette.Muted),
        shape = shape,
        content = content
    )
}

@Composable
private fun PulseHero(title: String, description: String, onFeed: () -> Unit, onChallenge: () -> Unit, onArchive: () -> Unit) {
    PulseGlassCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg), emphasized = true, accent = PulsePalette.Pink) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(25.dp)).background(
                Brush.radialGradient(listOf(Color(0xFF9146FD), Color(0xFF291651)))
            ), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(64.dp)) {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w * .04f, h * .55f)
                        lineTo(w * .24f, h * .55f)
                        lineTo(w * .34f, h * .32f)
                        lineTo(w * .46f, h * .78f)
                        lineTo(w * .62f, h * .17f)
                        lineTo(w * .73f, h * .55f)
                        lineTo(w * .96f, h * .55f)
                    }
                    drawPath(path, color = PulsePalette.Pink.copy(alpha = .25f), style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(path, color = Color.White, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("N E X A   P U L S E", color = PulsePalette.Pink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(description, color = PulsePalette.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PulseShortcut("⚡", pulseText("تحدي اليوم", "Daily challenge"), Modifier.weight(1f), onChallenge)
            PulseShortcut("💬", pulseText("المشاركات", "Community feed"), Modifier.weight(1f), onFeed)
            PulseShortcut("📅", pulseText("الأرشيف", "Archive"), Modifier.weight(1f), onArchive)
        }
    }
}

@Composable
private fun PulseMetric(icon: String, value: String, label: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    PulseGlassCard(modifier = modifier, onClick = onClick, accent = accent, padding = 10) {
        Text(icon, fontSize = 23.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 2)
    }
}

@Composable
internal fun PulseShortcut(icon: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    PulseGlassCard(modifier = modifier, onClick = onClick, padding = 8) {
        Text(icon, fontSize = 23.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 2)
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
