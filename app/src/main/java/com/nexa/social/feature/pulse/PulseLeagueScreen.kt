package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun JsonObject.str(key: String) =
    runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")

private fun JsonObject.num(key: String) =
    runCatching { get(key)?.asLong ?: 0L }.getOrDefault(0L)

private fun JsonObject.endTime() = runCatching { Instant.parse(str("ends_at")) }.getOrNull()

internal val pulseLeagueSections = listOf(
    Triple("challenges", "🎯", "كل التحديات"),
    Triple("my_challenges", "👤", "تحدياتي"),
    Triple("live", "🔴", "النبض المباشر"),
    Triple("duel", "⚔️", "المواجهات"),
    Triple("world", "🌐", "بطولات العوالم"),
    Triple("team", "👥", "تحديات الفرق"),
    Triple("season", "🏆", "البطولات الموسمية"),
    Triple("board", "📊", "لوحة المتصدرين"),
    Triple("xp", "💎", "نقاط الخبرة"),
    Triple("streak", "🔥", "سلسلة النبض"),
    Triple("rewards", "🎁", "صندوق المكافآت"),
    Triple("hall", "👑", "قاعة المشاهير"),
    Triple("create", "➕", "إنشاء تحدٍّ"),
    Triple("votes", "🗳️", "التصويت المباشر"),
    Triple("custom", "🎯", "تحديات المجتمع")
) + pulseCitySections

private val primaryLeagueTabs = listOf(
    "challenges" to "الكل",
    "duel" to "مواجهات",
    "world" to "عوالم وفرق",
    "cup" to "الكأس",
    "board" to "الترتيب"
)

@Composable
internal fun PulseLeagueScreen(
    section: String,
    repository: SupabaseDailyPulseRepository?,
    onBack: () -> Unit,
    onSection: (String) -> Unit,
    onProfile: (String) -> Unit,
    onFriendChallenges: () -> Unit,
    onAI: () -> Unit
) {
    val baseExtra = if (section.startsWith("shop:")) "shop" else section
    if (baseExtra in setOf("radar", "identity", "shop", "wallet", "gifts", "map", "quiz", "polls", "anon", "cup_bracket", "world_league")) {
        PulseCityExtras(section, repository, onBack, onSection)
        return
    }

    val colors = pulseColors()
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedId by rememberSaveable(section) { mutableStateOf("") }
    var period by rememberSaveable(section) { mutableStateOf(if (section == "hall") "all" else "week") }
    var revision by remember(section) { mutableIntStateOf(0) }
    var events by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var entries by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var groups by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var board by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var duels by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var progress by remember(section) { mutableStateOf<JsonObject?>(null) }
    var rewards by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var worlds by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var mine by remember(section) { mutableStateOf<JsonObject?>(null) }
    var ownEntry by remember(section) { mutableStateOf<JsonObject?>(null) }
    var stream by remember(section) { mutableStateOf<JsonObject?>(null) }
    var finalResult by remember(section) { mutableStateOf<JsonObject?>(null) }
    var myEventAward by remember(section) { mutableLongStateOf(0L) }
    var vote by remember(section) { mutableStateOf("") }
    var uid by remember(section) { mutableStateOf("") }
    var loading by remember(section) { mutableStateOf(true) }
    var error by remember(section) { mutableStateOf(false) }
    var busy by remember(section) { mutableStateOf(false) }
    var notice by remember(section) { mutableStateOf("") }
    var challengeStatus by rememberSaveable(section) { mutableStateOf(if (section == "my_challenges") "ALL" else "OPEN") }
    var query by rememberSaveable(section) { mutableStateOf("") }
    var onlyMine by rememberSaveable(section) { mutableStateOf(section == "my_challenges") }
    var personalRank by remember(selectedId) { mutableStateOf<JsonObject?>(null) }
    var offset by rememberSaveable(section, selectedId, period, challengeStatus, query, onlyMine) { mutableIntStateOf(0) }
    var hasMore by remember(section, selectedId, period, challengeStatus, query, onlyMine) { mutableStateOf(false) }
    var entryOrder by rememberSaveable(selectedId) { mutableStateOf("TOP") }
    var title by rememberSaveable(section) { mutableStateOf("") }
    var description by rememberSaveable(section) { mutableStateOf("") }
    var kind by rememberSaveable(section) { mutableStateOf("custom") }
    var hours by rememberSaveable(section) { mutableLongStateOf(24L) }
    var body by rememberSaveable(selectedId) { mutableStateOf("") }
    var entryImage by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var entryVideo by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var entryAudio by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { entryImage = uri.toString(); entryVideo = null; entryAudio = null }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { entryVideo = uri.toString(); entryImage = null; entryAudio = null }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { entryAudio = uri.toString(); entryVideo = null; entryImage = null }
    }
    var minutes by rememberSaveable(section) { mutableLongStateOf(15L) }
    var invitePicker by rememberSaveable(section) { mutableStateOf(false) }
    var inviteFriends by remember(section) { mutableStateOf<List<PulseFriend>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val selected = events.firstOrNull { it.str("id") == selectedId }
    val eventKinds = when (section) {
        "challenges", "my_challenges" -> emptySet()
        "season" -> setOf("weekly", "monthly")
        "cup" -> setOf("cup", "cup_qualifier")
        "live", "duel", "world", "team", "custom", "lightning", "private", "charity", "talent", "creative", "collab", "country", "opinion" -> setOf(section)
        else -> setOf("custom", "live", "duel", "team", "world", "weekly", "monthly", "lightning", "private", "charity", "talent", "creative", "collab", "country", "opinion")
    }
    val isEventSection = section in setOf("challenges", "my_challenges", "live", "duel", "world", "team", "season", "custom", "votes", "lightning", "private", "charity", "talent", "creative", "collab", "country", "opinion", "cup")
    val back: () -> Unit = {
        if (selectedId.isNotBlank()) { selectedId = ""; offset = 0 } else onBack()
    }
    BackHandler(onBack = back)

    LaunchedEffect(section, selectedId) {
        mine = null
        ownEntry = null
        stream = null
        vote = ""
        entries = emptyList()
        groups = emptyList()
        worlds = emptyList()
        notice = ""
    }

    LaunchedEffect(section, selectedId, period, revision, offset, challengeStatus, query, onlyMine, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            loading = true
            error = false
            val repo = repository
            if (repo == null) { error = true; loading = false; return@repeatOnLifecycle }
            uid = repo.leagueUid().orEmpty()
            if (uid.isBlank()) { error = true; loading = false; return@repeatOnLifecycle }
            if (query.isNotBlank() && selectedId.isBlank()) delay(300)
            do {
                if (!busy) {
                    var failed = false
                    suspend fun read(resource: String, id: String? = null, page: Int = 0): List<JsonObject> {
                        val rows = repo.leagueRows(resource, id, period, page, eventKinds)
                        if (rows == null) failed = true
                        return rows.orEmpty()
                    }
                    when {
                        isEventSection && selectedId.isBlank() -> {
                            val list = repo.challengeCatalog(challengeStatus, query, eventKinds, onlyMine, offset)
                            if (list == null) failed = true
                            events = list.orEmpty()
                            hasMore = list?.size == 40
                            if (section == "duel") duels = read("duels")
                        }
                        isEventSection -> {
                            val currentEvent = read("event", selectedId).firstOrNull()
                            if (currentEvent == null) failed = true
                            else events = (events.filterNot { it.str("id") == selectedId } + currentEvent)
                            finalResult = if (currentEvent?.endTime()?.isBefore(Instant.now()) == true) read("final_result", selectedId).firstOrNull() else null
                            myEventAward = if (finalResult != null) runCatching {
                                repo.pulseModuleRpc("pulse_my_event_award", JsonObject().apply { addProperty("p_event", selectedId) })?.asLong ?: 0L
                            }.getOrDefault(0L) else 0L
                            entries = read("entries", selectedId, offset)
                            hasMore = entries.size == 40
                            mine = read("members", selectedId).firstOrNull()
                            ownEntry = read("mine", selectedId).firstOrNull()
                            personalRank = if (ownEntry != null) repo.challengeRank(selectedId) else null
                            vote = read("votes", selectedId).firstOrNull()?.str("entry_id").orEmpty()
                            groups = if (currentEvent?.str("kind") in setOf("team", "world")) read("groups", selectedId) else emptyList()
                            worlds = if (currentEvent?.str("kind") == "world") read("worlds") else emptyList()
                            stream = if (currentEvent?.str("kind") == "live") repo.pulseModuleRows("live_stream", selectedId)?.firstOrNull() else null
                        }
                        section in setOf("board", "hall") -> {
                            board = read("board", page = offset)
                            hasMore = board.size == 40
                        }
                        section in setOf("xp", "streak", "rewards") -> {
                            progress = repo.leagueProgress()
                            if (progress == null) failed = true
                            if (section == "rewards") rewards = read("rewards")
                        }
                        else -> Unit
                    }
                    error = failed
                    loading = false
                }
                if (isEventSection) delay(15_000) else break
            } while (true)
        }
    }

    fun action(name: String, value: String = "", extra: String = "", actionKind: String = selected?.str("kind").orEmpty(), done: () -> Unit = {}) {
        if (busy || repository == null) return
        busy = true
        notice = ""
        scope.launch {
            val ok = repository.leagueWrite(name, selectedId, value, extra, actionKind, hours, if (actionKind == "lightning") minutes else null)
            busy = false
            notice = if (ok) "تم بنجاح" else "تعذر التنفيذ؛ تحقق من الاتصال أو شروط التحدي."
            if (ok) { done(); revision++ }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(
            title = selected?.str("title") ?: pulseLeagueSections.firstOrNull { it.first == section }?.third ?: "التحديات",
            onBack = back,
            actions = {
                IconButton(onClick = { revision++ }, enabled = !busy) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث")
                }
            }
        )
        // Simplified 5-chip primary bar replaces the overwhelming 25+ horizontal chip row.
        if (selectedId.isBlank() && section != "create") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(primaryLeagueTabs, key = { it.first }) { (key, label) ->
                    val isSelected = section == key ||
                        (key == "world" && section == "team") ||
                        (key == "board" && section == "hall")
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSection(key) },
                        label = { Text(label) }
                    )
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading) item(key = "lg_loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error) item(key = "lg_error") {
                PulseSurfaceCard(accent = colors.danger) {
                    Text("تعذر جلب بعض البيانات من الخادم.", color = colors.danger)
                    TextButton(onClick = { revision++ }) { Text("إعادة المحاولة") }
                }
            }
            if (notice.isNotBlank()) item(key = "lg_notice") {
                Text(notice, color = if (notice == "تم بنجاح") colors.success else colors.danger)
            }

            if (isEventSection && selectedId.isBlank()) {
                item(key = "lg_filter_header") {
                    PulseHeroCard(accent = colors.primary) {
                        Text(
                            if (onlyMine) "منافساتي" else "ساحة التحديات",
                            color = colors.onSurface,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text("اختر منافسة، انضم إليها، شارك وصوّت وفق قواعدها.", color = colors.onSurfaceMuted)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(100) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("ابحث عن تحدٍّ") },
                            trailingIcon = {
                                if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("مسح") }
                            }
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("OPEN" to "نشطة", "UPCOMING" to "قادمة", "ENDED" to "منتهية", "ALL" to "الكل")) { (code, label) ->
                                FilterChip(selected = challengeStatus == code, onClick = { challengeStatus = code }, label = { Text(label) })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("منافساتي فقط", modifier = Modifier.weight(1f), color = colors.onSurface)
                            Switch(checked = onlyMine, onCheckedChange = { onlyMine = it })
                        }
                        if (section == "cup") TextButton(onClick = { onSection("cup_bracket") }) { Text("شجرة البطولة") }
                        if (section == "world") TextButton(onClick = { onSection("world_league") }) { Text("ترتيب دوري العوالم") }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PulsePrimaryButton(onClick = onFriendChallenges, modifier = Modifier.weight(1f)) {
                                Text("تحدَّ صديقًا")
                            }
                            OutlinedButton(onClick = { onSection("create") }, modifier = Modifier.weight(1f)) {
                                Text("إنشاء تحدٍّ")
                            }
                        }
                    }
                }
                items(events, key = { it.str("id") }) { event ->
                    ChallengeCatalogCard(event, onOpen = { selectedId = event.str("id") }, onBoundary = { revision++ })
                }
                if (!loading && !error && events.isEmpty()) item(key = "lg_empty") {
                    PulseSurfaceCard {
                        Text("لا توجد تحديات مطابقة", fontWeight = FontWeight.Bold)
                        Text("جرّب تغيير التصنيف أو البحث.", color = colors.onSurfaceMuted)
                        TextButton(onClick = { query = ""; challengeStatus = "ALL"; onlyMine = false }) {
                            Text("عرض جميع التحديات")
                        }
                    }
                }
                if (section == "duel" && duels.isNotEmpty()) {
                    item(key = "duels_title") {
                        Text("مواجهات الأصدقاء", style = MaterialTheme.typography.titleLarge, color = colors.onSurface, fontWeight = FontWeight.Bold)
                    }
                    items(duels, key = { "duel_${it.str("id")}" }) { d ->
                        ChallengeDuelScore(d, onProfile)
                    }
                }
            }

            if (isEventSection && selected != null) {
                val event = selected
                val state = challengeState(event.str("starts_at"), event.str("ends_at"), Instant.now())
                val open = state == "OPEN"
                item(key = "lg_selected_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Text(event.str("title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(event.str("description"), color = colors.onSurfaceMuted)
                        PulseStatusPill(challengeKind(event.str("kind")), colors.primary)
                        ChallengeCountdown(event.str("starts_at"), event.str("ends_at"), onBoundary = { revision++ })
                        if (state == "UPCOMING") Text("تُفتح المشاركة عند بدء المنافسة.", color = colors.primary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PulseStatusPill(if (mine != null) "منضم" else "لم تنضم", if (mine != null) colors.success else colors.onSurfaceMuted)
                            PulseStatusPill(if (ownEntry != null) "نشرت مشاركتك" else "لم تنشر", if (ownEntry != null) colors.success else colors.onSurfaceMuted)
                            if (vote.isNotBlank()) PulseStatusPill("صوّتت", colors.gold)
                        }
                        personalRank?.let { r ->
                            Text(
                                "ترتيب مشاركتك الحالي: ${r.num("rank")} من ${r.num("total")} • ${r.num("votes")} صوت",
                                color = colors.gold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (state == "ENDED" && event.str("kind") !in setOf("cup", "cup_qualifier", "private")) {
                            val result = finalResult ?: JsonObject()
                            Text(
                                when (result.str("outcome")) {
                                    "WIN" -> if (result.str("winner_id") == uid) "فزت بالمنافسة"
                                    else if (result.str("winning_group").isNotBlank()) {
                                        "المجموعة الفائزة: ${groups.firstOrNull { it.str("group_id") == result.str("winning_group") }?.str("group_name") ?: result.str("winning_group")}"
                                    } else {
                                        "فائز المنافسة: ${entries.firstOrNull { it.str("user_id") == result.str("winner_id") }?.str("display_name") ?: "مشارك مؤهل"}"
                                    }
                                    "DRAW" -> "تعادل — النتيجة مثبتة"
                                    "NO_CONTEST" -> "لا فائز: لا أصوات مؤهلة"
                                    else -> "بانتظار اعتماد النتيجة"
                                },
                                color = colors.gold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (myEventAward > 0 && !open) {
                            Text("تمت إضافة $myEventAward عملة إلى محفظتك", color = colors.gold, fontWeight = FontWeight.Bold)
                        }
                        if (event.str("kind") == "live") {
                            val url = stream?.takeIf { it.str("enabled") == "true" }?.str("stream_url").orEmpty()
                            if (open && url.isNotBlank()) {
                                Text("بث مباشر من المصدر المعتمد", color = colors.success, fontWeight = FontWeight.Bold)
                                PulseVideoPreview(url)
                            } else {
                                Text("لا يوجد مصدر بث حي مفعّل الآن. المشاركة والتصويت متاحان حسب وقت الفعالية.", color = colors.onSurfaceMuted)
                            }
                        }
                        if (open && event.str("kind") == "private" && event.str("creator_id") == uid) {
                            Text("هذا التحدي مرئي لك وللأصدقاء المدعوين فقط.", color = colors.primary)
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val friends = repository?.loadMutualFriends()
                                        inviteFriends = friends.orEmpty()
                                        invitePicker = true
                                    }
                                },
                                enabled = !busy
                            ) { Text("دعوة أصدقاء") }
                        }
                        if (open && mine == null && !loading && !error) {
                            when (event.str("kind")) {
                                "team" -> {
                                    Text("اختر فريقًا واحدًا", fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PulsePrimaryButton(onClick = { action("join", "aurora") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("أورورا") }
                                        OutlinedButton(onClick = { action("join", "nova") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("نوفا") }
                                    }
                                }
                                "world" -> {
                                    Text("اختر عالمًا تنتمي إليه", fontWeight = FontWeight.Bold)
                                    worlds.forEach { w ->
                                        val name = runCatching { w.getAsJsonObject("nexa_worlds").str("name") }.getOrDefault("عالم")
                                        TextButton(onClick = { action("join", w.str("world_id")) }, enabled = !busy) { Text(name) }
                                    }
                                    if (worlds.isEmpty()) Text("انضم إلى عالم عام مدرج أولًا.", color = colors.onSurfaceMuted)
                                }
                                else -> PulsePrimaryButton(onClick = { action("join") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (event.str("kind") == "cup") "انضم إذا كنت متأهلًا" else "انضم الآن")
                                }
                            }
                        }
                        if (mine != null) {
                            PulseStatusPill("أنت مشارك", colors.success)
                            if (ownEntry == null && open) {
                                OutlinedTextField(
                                    value = body,
                                    onValueChange = { body = it.take(1000) },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    label = { Text("مشاركتك في المنافسة") }
                                )
                                if (event.str("kind") != "private") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { imagePicker.launch("image/*") }, enabled = !busy) {
                                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "إضافة صورة", tint = colors.primary)
                                        }
                                        IconButton(onClick = { videoPicker.launch("video/*") }, enabled = !busy) {
                                            Icon(Icons.Rounded.VideoLibrary, contentDescription = "إضافة فيديو", tint = colors.secondary)
                                        }
                                        IconButton(onClick = { audioPicker.launch("audio/*") }, enabled = !busy) {
                                            Icon(Icons.Rounded.GraphicEq, contentDescription = "إضافة صوت", tint = colors.pink)
                                        }
                                    }
                                    entryImage?.let {
                                        AsyncImage(
                                            model = it,
                                            contentDescription = "الصورة المختارة",
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 250.dp).clip(RoundedCornerShape(16.dp))
                                        )
                                    }
                                    entryVideo?.let { PulseVideoPreview(it) }
                                    PulseVoiceRecorder(
                                        enabled = !busy,
                                        onReady = { uri -> entryAudio = uri; entryImage = null; entryVideo = null },
                                        onError = { notice = it }
                                    )
                                    entryAudio?.let { PulseAudioPreview(it) }
                                    if (entryImage != null || entryVideo != null || entryAudio != null) {
                                        TextButton(onClick = { entryImage = null; entryVideo = null; entryAudio = null }, enabled = !busy) {
                                            Text("إزالة الوسائط", color = colors.danger)
                                        }
                                    }
                                }
                                PulsePrimaryButton(
                                    onClick = {
                                        val repo = repository
                                        if (repo != null && !busy) {
                                            busy = true
                                            uploadProgress = 0f
                                            notice = ""
                                            scope.launch {
                                                val ok = repo.leaguePublishMedia(selectedId, body, entryImage, entryVideo, entryAudio) { p -> uploadProgress = p }
                                                busy = false
                                                notice = if (ok) "تم نشر المشاركة" else "تعذر نشر المشاركة؛ تحقق من الاتصال وحجم الملف."
                                                if (ok) { body = ""; entryImage = null; entryVideo = null; entryAudio = null; revision++ }
                                            }
                                        }
                                    },
                                    enabled = !busy && !error && PulseInputRules.validEntry(body, entryImage, entryVideo, entryAudio),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("إرسال المشاركة") }
                                if (busy && (entryImage != null || entryVideo != null || entryAudio != null)) {
                                    LinearProgressIndicator(progress = { uploadProgress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                                    Text("الرفع: ${(uploadProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                }
                            } else if (ownEntry != null) {
                                Text("تم نشر مشاركتك", color = colors.success, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (groups.isNotEmpty()) {
                    item(key = "lg_groups_title") {
                        Text("ترتيب الفرق والعوالم", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (state == "ENDED" && finalResult == null) {
                            val winner = groups.first()
                            val tied = groups.getOrNull(1)?.num("votes") == winner.num("votes")
                            Text(
                                when {
                                    winner.num("votes") == 0L -> "لا فائز دون أصوات"
                                    tied -> "تعادل في المركز الأول"
                                    else -> "الفريق / العالم الفائز: ${winner.str("group_name")}"
                                },
                                color = colors.gold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    items(groups, key = { "group_${it.str("group_id")}" }) { g ->
                        PulseSurfaceCard {
                            Text(g.str("group_name"), fontWeight = FontWeight.Bold)
                            Text("${g.num("votes")} صوت • ${g.num("entries")} مشاركة", color = colors.onSurfaceMuted)
                        }
                    }
                }
                item(key = "lg_entries_header") {
                    val first = entries.firstOrNull()
                    val tie = first != null && entries.getOrNull(1)?.num("votes") == first.num("votes")
                    if (state == "ENDED" && finalResult == null && offset == 0 && first != null && event.str("kind") in setOf("cup", "cup_qualifier", "private")) {
                        Text(
                            if (first.num("votes") == 0L) "لا فائز دون أصوات"
                            else if (tie) "تعادل في المركز الأول"
                            else "المتصدر: ${first.str("display_name")}",
                            color = colors.gold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text("المشاركات والتصويت", style = MaterialTheme.typography.titleLarge, color = colors.onSurface, fontWeight = FontWeight.Bold)
                    Text(
                        if (vote.isNotBlank()) "تم تسجيل صوتك" else if (open) "يمكنك التصويت لمشاركة واحدة" else "التصويت غير متاح الآن",
                        color = colors.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = entryOrder == "TOP", onClick = { entryOrder = "TOP" }, label = { Text("الأعلى أصواتًا") })
                        FilterChip(selected = entryOrder == "NEW", onClick = { entryOrder = "NEW" }, label = { Text("الأحدث في الصفحة") })
                    }
                }
                items(
                    if (entryOrder == "NEW") entries.sortedByDescending { it.str("created_at") } else entries,
                    key = { it.str("id") }
                ) { e ->
                    PulseSurfaceCard(accent = if (vote == e.str("id")) colors.gold else null) {
                        TextButton(onClick = { onProfile(e.str("user_id")) }) { Text(e.str("display_name")) }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (e.str("user_id") == uid) PulseStatusPill("مشاركتك", colors.primary)
                            if (vote == e.str("id")) PulseStatusPill("صوتك مسجل", colors.gold)
                        }
                        if (e.str("body").isNotBlank()) Text(e.str("body"), color = colors.onSurface)
                        if (repository != null) {
                            e.str("image_path").takeIf { it.isNotBlank() }?.let {
                                AsyncImage(
                                    model = repository.leagueMediaUrl(it, false),
                                    contentDescription = "صورة المنافسة",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(RoundedCornerShape(16.dp))
                                )
                            }
                            e.str("video_path").takeIf { it.isNotBlank() }?.let { PulseVideoPreview(repository.leagueMediaUrl(it, true)) }
                            e.str("audio_path").takeIf { it.isNotBlank() }?.let { PulseAudioPreview(repository.leagueAudioUrl(it)) }
                        }
                        Text("${e.num("votes")} صوت", color = colors.gold, fontWeight = FontWeight.Bold)
                        if (open && e.str("user_id") != uid) {
                            if (vote == e.str("id")) {
                                TextButton(onClick = { action("unvote") }, enabled = !busy) { Text("إلغاء تصويتي", color = colors.danger) }
                            } else {
                                PulsePrimaryButton(onClick = { action("vote", e.str("id")) }, enabled = !busy && vote.isBlank(), modifier = Modifier.fillMaxWidth()) {
                                    Text("صوّت لهذه المشاركة")
                                }
                            }
                        }
                    }
                }
            }

            if (section == "board" || section == "hall") {
                item(key = "board_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Text(
                            if (section == "hall") "قاعة المشاهير • مجموع الخبرة" else "ترتيب المتصدرين",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.gold
                        )
                        if (section == "board") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("day" to "يومي", "week" to "أسبوعي", "month" to "شهري", "all" to "الكل")) { (key, label) ->
                                    FilterChip(selected = period == key, onClick = { period = key }, label = { Text(label) })
                                }
                            }
                        }
                        Text("ترتيب حقيقي من الخادم بحسب الخبرة المكتسبة.", color = colors.onSurfaceMuted)
                    }
                }
                itemsIndexed(board, key = { index, row -> row.str("user_id").ifBlank { "b_$index" } }) { index, b ->
                    PulseSurfaceCard(onClick = { onProfile(b.str("user_id")) }, accent = if (offset + index == 0) colors.gold else null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("#${offset + index + 1}", color = colors.gold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(12.dp))
                            Text(b.str("display_name"), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text("${b.num("xp")} XP", color = colors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (!loading && board.isEmpty()) item(key = "board_empty") {
                    Text("لا توجد نتائج حتى الآن.", color = colors.onSurfaceMuted)
                }
            }

            if (section in setOf("xp", "streak", "rewards") && progress != null) {
                val p = progress!!
                val xp = p.num("xp")
                val streak = p.num("streak")
                val best = p.num("best_streak")
                val wins = p.num("wins")
                item(key = "xp_hero") {
                    PulseHeroCard(accent = colors.gold) {
                        Text(
                            if (section == "streak") "$streak يوم متتالي" else "$xp XP",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.gold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text("المستوى ${xp / 100 + 1} • أفضل سلسلة: $best يوم • الانتصارات: $wins", color = colors.onSurface)
                        LinearProgressIndicator(progress = { (xp % 100).toFloat() / 100f }, modifier = Modifier.fillMaxWidth())
                        Text("10 XP لكل نبضة يومية؛ 20 للمشاركة التنافسية و2 لكل صوت. السلسلة حسب أيام UTC.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                        TextButton(onClick = { onSection("rewards") }) { Text("عرض المكافآت") }
                    }
                }
                if (section == "rewards") {
                    val options = listOf(
                        Triple("xp100", "مئة نقطة خبرة", xp >= 100),
                        Triple("streak3", "ثلاثة أيام متتالية", best >= 3),
                        Triple("firstwin", "أول انتصار", wins >= 1)
                    )
                    items(options, key = { it.first }) { reward ->
                        val claimed = rewards.any { it.str("reward") == reward.first }
                        PulseSurfaceCard(accent = if (claimed) colors.success else if (reward.third) colors.gold else null) {
                            Text(reward.second, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (claimed) "تم الاستلام" else if (reward.third) "جاهزة للاستلام" else "مقفلة حتى تحقق الشرط",
                                color = colors.onSurfaceMuted
                            )
                            PulsePrimaryButton(
                                onClick = { action("reward", reward.first) },
                                enabled = reward.third && !claimed && !busy && !error,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (claimed) "مستلمة" else "استلام المكافأة الرقمية") }
                        }
                    }
                }
            }

            if (section == "create") item(key = "create_form") {
                PulseHeroCard(accent = colors.pink) {
                    Text("أنشئ منافسة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("اختر نوع المنافسة ومدتها. التحدي الخاص يظهر للمدعوين فقط. الحد الأقصى 5 تحديات خلال 24 ساعة.", color = colors.onSurfaceMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "custom" to "تحدٍّ عام", "duel" to "مواجهة لشخصين", "team" to "فرق",
                                "live" to "فعالية مباشرة", "lightning" to "برق", "private" to "خاص بالدعوة",
                                "charity" to "خير", "talent" to "مواهب", "creative" to "إبداع",
                                "collab" to "تعاون", "country" to "ثقافات", "opinion" to "رأي"
                            )
                        ) { (k, l) ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(l) })
                        }
                    }
                    OutlinedTextField(title, { title = it.take(100) }, label = { Text("عنوان التحدي") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it.take(500) }, label = { Text("الوصف والقواعد") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (kind == "lightning") {
                            items(listOf(5L, 15L, 30L)) { m ->
                                FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m دقيقة") })
                            }
                        } else {
                            items(listOf(1L to "ساعة", 24L to "يوم", 168L to "أسبوع")) { (h, l) ->
                                FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text(l) })
                            }
                        }
                    }
                    PulsePrimaryButton(
                        onClick = { action("create", title, description, kind) { title = ""; description = ""; onSection(if (kind == "custom") "custom" else kind) } },
                        enabled = !busy && title.trim().length >= 3 && description.trim().length >= 3,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("نشر التحدي") }
                    TextButton(onClick = { onSection("custom") }) { Text("تصفح التحديات العامة") }
                }
            }

            if (hasMore || offset > 0) item(key = "lg_pagination") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { offset = (offset - 40).coerceAtLeast(0) }, enabled = offset > 0 && !loading) { Text("السابق") }
                    TextButton(onClick = { offset += 40 }, enabled = hasMore && !loading) { Text("التالي") }
                }
            }
            item(key = "lg_footer") { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (invitePicker) {
        AlertDialog(
            onDismissRequest = { invitePicker = false },
            title = { Text("دعوة الأصدقاء") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    if (inviteFriends.isEmpty()) item { Text("لا يوجد أصدقاء متبادلون متاحون.") }
                    items(inviteFriends, key = { it.id }) { friend ->
                        TextButton(
                            onClick = {
                                val repo = repository
                                if (repo != null && !busy) {
                                    busy = true
                                    scope.launch {
                                        val ok = repo.cityAction("invite", selectedId, friend.id)
                                        busy = false
                                        notice = if (ok) "تم إرسال الدعوة" else "تعذر إرسال الدعوة أو أنها موجودة مسبقًا"
                                        if (ok) invitePicker = false
                                    }
                                }
                            },
                            enabled = !busy
                        ) { Text(friend.displayName) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { invitePicker = false }) { Text("إغلاق") } }
        )
    }
}
