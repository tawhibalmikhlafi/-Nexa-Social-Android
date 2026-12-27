package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val pulseCitySections = listOf(
    Triple("radar", "📡", "رادار النبض"), Triple("identity", "🪪", "بصمة النبض"),
    Triple("shop", "🛍️", "متجر النبض"), Triple("wallet", "🪙", "عملات نيكسا"),
    Triple("gifts", "🎁", "الهدايا الرقمية"), Triple("map", "🌍", "نبض العالم"),
    Triple("lightning", "⚡", "تحديات البرق"), Triple("private", "🔒", "تحديات خاصة"),
    Triple("charity", "🤝", "نبض الخير"), Triple("talent", "🎭", "نبض المواهب"),
    Triple("creative", "🎨", "تحديات الإبداع"), Triple("collab", "🧩", "نبض التعاون"),
    Triple("country", "🌐", "نبض الثقافات"), Triple("opinion", "🗳️", "نبض الرأي"),
    Triple("quiz", "🧠", "معركة العقول"), Triple("polls", "📊", "استطلاعات النبض"),
    Triple("anon", "🎭", "النبض المجهول"), Triple("cup", "🏆", "كأس نيكسا"),
    Triple("cup_bracket", "🏅", "شجرة الكأس"), Triple("world_league", "🌐", "دوري العوالم")
)

private fun JsonObject.txt(k: String) =
    runCatching { get(k)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")

private fun JsonObject.number(k: String) =
    runCatching { get(k)?.asLong ?: 0L }.getOrDefault(0L)

private fun rank(xp: Long) = when {
    xp >= 5000 -> "الأسطورة"
    xp >= 2000 -> "النخبة"
    xp >= 1000 -> "المحترف"
    xp >= 500 -> "المبدع"
    xp >= 100 -> "النشيط"
    else -> "المبتدئ"
}

private val countryNames = linkedMapOf(
    "YE" to "اليمن", "SA" to "السعودية", "AE" to "الإمارات", "EG" to "مصر",
    "JO" to "الأردن", "OM" to "عُمان", "IQ" to "العراق", "MA" to "المغرب",
    "DZ" to "الجزائر", "TN" to "تونس", "SD" to "السودان", "PS" to "فلسطين",
    "LB" to "لبنان", "QA" to "قطر", "KW" to "الكويت", "BH" to "البحرين",
    "OTHER" to "دولة أخرى"
)

private fun eventSection(kind: String) = when (kind) {
    "weekly", "monthly" -> "season"
    "cup", "cup_qualifier" -> "cup"
    else -> kind
}

@Composable
internal fun PulseCityExtras(
    section: String,
    repository: SupabaseDailyPulseRepository?,
    onBack: () -> Unit,
    onSection: (String) -> Unit
) {
    val colors = pulseColors()
    val lifecycleOwner = LocalLifecycleOwner.current
    val baseSection = if (section.startsWith("shop:")) "shop" else section
    var shopCategory by rememberSaveable(section) { mutableStateOf(PulseShopRoute.parse(section)) }
    var revision by remember(baseSection) { mutableIntStateOf(0) }
    var loading by remember(baseSection) { mutableStateOf(true) }
    var error by remember(baseSection) { mutableStateOf(false) }
    var busy by remember(baseSection) { mutableStateOf(false) }
    var message by remember(baseSection) { mutableStateOf("") }
    var balance by remember(baseSection) { mutableStateOf<Long?>(null) }
    var catalog by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var orders by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var competitionAwards by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var equipped by remember(baseSection) { mutableStateOf<JsonObject?>(null) }
    var progress by remember(baseSection) { mutableStateOf<JsonObject?>(null) }
    var radar by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var countries by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var country by remember(baseSection) { mutableStateOf("") }
    var uid by remember(baseSection) { mutableStateOf("") }
    var friends by remember(baseSection) { mutableStateOf<List<PulseFriend>>(emptyList()) }
    var quiz by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var quizBoard by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var showQuizBoard by rememberSaveable(baseSection) { mutableStateOf(false) }
    var socialRows by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupSeasons by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupMatches by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupByes by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var worldLeague by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var seasonId by rememberSaveable(baseSection) { mutableStateOf("") }
    var pollId by rememberSaveable(baseSection) { mutableStateOf("") }
    var pollTotals by remember(baseSection) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var pollMine by remember(baseSection) { mutableStateOf<Int?>(null) }
    var socialText by rememberSaveable(baseSection) { mutableStateOf("") }
    var optionA by rememberSaveable(baseSection) { mutableStateOf("") }
    var optionB by rememberSaveable(baseSection) { mutableStateOf("") }
    var optionC by rememberSaveable(baseSection) { mutableStateOf("") }
    var optionD by rememberSaveable(baseSection) { mutableStateOf("") }
    var reportId by rememberSaveable(baseSection) { mutableStateOf("") }
    var reportReason by rememberSaveable(baseSection) { mutableStateOf("") }
    var recipient by rememberSaveable(baseSection) { mutableStateOf("") }
    var countryPicker by rememberSaveable(baseSection) { mutableStateOf(false) }
    var pendingItem by rememberSaveable(baseSection) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val back: () -> Unit = { if (pollId.isNotBlank()) pollId = "" else onBack() }
    BackHandler(onBack = back)

    LaunchedEffect(baseSection, revision, pollId, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            loading = true
            error = false
            val repo = repository
            if (repo == null) {
                error = true
                loading = false
                return@repeatOnLifecycle
            }
            uid = repo.leagueUid().orEmpty()
            if (uid.isBlank()) {
                error = true
                loading = false
                return@repeatOnLifecycle
            }
            do {
                if (!busy) {
                    var failed = false
                    suspend fun read(key: String): List<JsonObject> {
                        val rows = repo.cityRows(key)
                        if (rows == null) failed = true
                        return rows.orEmpty()
                    }
                    when (baseSection) {
                        "shop", "wallet", "gifts", "identity" -> {
                            val wallet = repo.cityWallet()
                            balance = wallet?.number("balance")
                            if (wallet == null) failed = true
                            catalog = read("catalog")
                            orders = read("orders")
                            equipped = read("equipped").firstOrNull()
                            if (baseSection == "wallet") competitionAwards = read("competition_awards")
                            if (baseSection == "identity") {
                                progress = repo.leagueProgress()
                                if (progress == null) failed = true
                            }
                            if (baseSection == "gifts") {
                                val f = repo.loadMutualFriends()
                                if (f == null) failed = true
                                friends = f.orEmpty()
                            }
                        }
                        "radar" -> radar = read("radar")
                        "cup_bracket" -> {
                            cupSeasons = read("cup_seasons")
                            cupMatches = read("cup_bracket")
                            cupByes = read("cup_byes")
                            if (seasonId.isBlank()) seasonId = cupSeasons.firstOrNull()?.txt("id").orEmpty()
                        }
                        "world_league" -> worldLeague = read("world_league")
                        "polls", "anon" -> {
                            val list = repo.citySocialRows(baseSection)
                            if (list == null) failed = true
                            socialRows = list.orEmpty()
                            if (baseSection == "polls" && pollId.isNotBlank()) {
                                val totals = repo.citySocialRows("poll_results", pollId)
                                val own = repo.citySocialRows("poll_mine", pollId)
                                if (totals == null || own == null) failed = true
                                pollTotals = totals.orEmpty()
                                pollMine = own?.firstOrNull()?.number("choice")?.toInt()
                            }
                        }
                        "quiz" -> {
                            val questions = repo.cityQuizRows(false)
                            val leaderboard = repo.cityQuizRows(true)
                            if (questions == null || leaderboard == null) failed = true
                            quiz = questions.orEmpty()
                            quizBoard = leaderboard.orEmpty()
                        }
                        "map" -> {
                            countries = read("countries")
                            country = read("country").firstOrNull()?.txt("country").orEmpty()
                        }
                    }
                    error = failed
                    loading = false
                }
                if (baseSection == "radar") delay(15_000) else break
            } while (true)
        }
    }

    fun perform(action: String, value: String, extra: String = "") {
        val repo = repository ?: return
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            val ok = repo.cityAction(action, value, extra)
            busy = false
            message = if (ok) "تم تنفيذ العملية" else "لم تنجح العملية؛ تحقق من الرصيد والاتصال والشروط."
            if (ok) {
                pendingItem = ""
                revision++
            }
        }
    }

    fun socialAction(action: String, id: String = "", text: String = "", options: List<String> = emptyList(), choice: Int = 0, done: () -> Unit = {}) {
        val repo = repository ?: return
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            val ok = repo.citySocialWrite(action, id, text, options, choice)
            busy = false
            message = if (ok) "تم تنفيذ العملية" else "تعذر التنفيذ؛ تحقق من الاتصال والشروط."
            if (ok) {
                done()
                revision++
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(
            title = pulseCitySections.firstOrNull { it.first == baseSection }?.third ?: "مدينة النبض",
            onBack = back,
            actions = {
                IconButton(onClick = { revision++ }, enabled = !busy) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث")
                }
            }
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading || busy) item(key = "extra_progress") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (error) item(key = "extra_error") {
                PulseSurfaceCard(accent = colors.danger) {
                    Text("تعذر تحميل بعض البيانات.", color = colors.danger)
                    TextButton(onClick = { revision++ }) { Text("إعادة المحاولة") }
                }
            }
            if (message.isNotBlank()) item(key = "extra_msg") {
                Text(message, color = colors.primary, style = MaterialTheme.typography.bodyMedium)
            }

            if (baseSection in setOf("shop", "wallet", "gifts", "identity")) {
                item(key = "wallet_summary") {
                    PulseHeroCard(accent = colors.gold) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = colors.gold)
                            Text("رصيد عملات نيكسا", color = colors.gold, fontWeight = FontWeight.Bold)
                        }
                        Text(balance?.toString() ?: "—", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = colors.gold)
                        Text(
                            "عملات رقمية تجميلية غير قابلة للتحويل إلى نقود. تحصل عليها باستلام مكافآت الإنجازات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { onSection("rewards") }) { Text("المكافآت") }
                            TextButton(onClick = { onSection("shop") }) { Text("المتجر") }
                            TextButton(onClick = { onSection("gifts") }) { Text("الهدايا") }
                        }
                    }
                }
            }

            if (baseSection == "identity") {
                item(key = "identity_card") {
                    PulseSurfaceCard(accent = colors.primary) {
                        val xp = progress?.number("xp")
                        Text("بصمتي الشخصية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (xp != null) {
                            Text(rank(xp), style = MaterialTheme.typography.headlineMedium, color = colors.gold, fontWeight = FontWeight.ExtraBold)
                            Text("المستوى ${xp / 100 + 1} • $xp XP", color = colors.onSurface)
                            Text("الانتصارات: ${progress?.number("wins")} • السلسلة: ${progress?.number("streak")} يوم", color = colors.onSurfaceMuted)
                            LinearProgressIndicator(progress = { (xp % 100).toFloat() / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        Text("المظهر المجهّز", color = colors.primary, fontWeight = FontWeight.Bold)
                        listOf("frame_id" to "الإطار", "theme_id" to "الثيم", "badge_id" to "الشارة").forEach { (key, label) ->
                            val item = catalog.firstOrNull { it.txt("id") == equipped?.txt(key) }
                            val tint = runCatching { Color(android.graphics.Color.parseColor(item?.txt("color"))) }.getOrDefault(colors.primary)
                            Text("$label: ${item?.txt("title") ?: "افتراضي"}", color = tint, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { onSection("shop") }) { Text("تخصيص الهوية") }
                    }
                }
                item(key = "rank_ladder") {
                    PulseSurfaceCard {
                        Text("سُلّم الرتب", fontWeight = FontWeight.Bold)
                        listOf(0L, 100L, 500L, 1000L, 2000L, 5000L).forEach { threshold ->
                            val unlocked = (progress?.number("xp") ?: 0) >= threshold
                            Text(
                                "${rank(threshold)} • $threshold XP",
                                color = if (unlocked) colors.gold else colors.onSurfaceMuted,
                                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            if (baseSection == "shop") {
                item(key = "shop_categories") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf("all" to "الكل", "frame" to "إطارات", "theme" to "ثيمات", "badge" to "أوسمة"),
                            key = { it.first }
                        ) { (code, label) ->
                            FilterChip(
                                selected = shopCategory == code,
                                onClick = { shopCategory = code },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                val shopItems = catalog.filter {
                    val cat = it.txt("category")
                    cat != "gift" && (shopCategory == "all" || cat == shopCategory)
                }
                items(shopItems, key = { "shop_${it.txt("id")}" }) { item ->
                    val id = item.txt("id")
                    val owned = orders.any { it.txt("item_id") == id && it.txt("buyer_id") == uid && it.txt("recipient_id") == uid }
                    val active = listOf("frame_id", "theme_id", "badge_id").any { equipped?.txt(it) == id }
                    val itemIcon = when (item.txt("category")) {
                        "frame" -> Icons.Rounded.FilterFrames
                        "theme" -> Icons.Rounded.Palette
                        else -> Icons.Rounded.MilitaryTech
                    }
                    val accent = runCatching { Color(android.graphics.Color.parseColor(item.txt("color"))) }.getOrDefault(colors.primary)
                    PulseSurfaceCard(accent = if (active) colors.success else accent) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(itemIcon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.txt("title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${item.number("price")} عملة", color = colors.gold, style = MaterialTheme.typography.labelLarge)
                            }
                            if (active) PulseStatusPill("مجهّز", colors.success, Icons.Rounded.CheckCircle)
                            else if (owned) PulseStatusPill("مملوك", colors.primary)
                        }
                        PulsePrimaryButton(
                            onClick = { if (owned) perform("equip", id) else pendingItem = id },
                            enabled = !busy && !error && !active && (owned || (balance ?: 0) >= item.number("price")),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (active) "مجهّز" else if (owned) "تجهيز" else "شراء")
                        }
                    }
                }
                if (!loading && shopItems.isEmpty()) item(key = "shop_empty") {
                    Text("لا توجد عناصر في هذه الفئة حاليًا.", color = colors.onSurfaceMuted)
                }
            }

            if (baseSection == "wallet") {
                item(key = "wallet_awards_title") { Text("الجوائز التلقائية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (competitionAwards.isEmpty()) item(key = "wallet_awards_empty") {
                    Text("لا توجد جوائز منافسات مستلمة بعد.", color = colors.onSurfaceMuted)
                }
                items(competitionAwards, key = { "${it.txt("source_kind")}:${it.txt("source_id")}" }) { award ->
                    PulseSurfaceCard(accent = colors.gold) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.gold)
                            Text(
                                when (award.txt("source_kind")) {
                                    "DUEL_DAILY" -> "فوز بتحدي صديق"
                                    "CUP" -> "كأس نيكسا"
                                    else -> "جائزة منافسة"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text("+${award.number("coins")} عملة • ${award.txt("created_at").take(10)}", color = colors.gold)
                    }
                }
                item(key = "wallet_orders_title") { Text("سجل المشتريات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (orders.none { it.txt("buyer_id") == uid }) item(key = "wallet_orders_empty") {
                    Text("لا توجد عمليات شراء بعد.", color = colors.onSurfaceMuted)
                }
                items(orders.filter { it.txt("buyer_id") == uid }, key = { "ord_${it.txt("id")}" }) { o ->
                    PulseSurfaceCard {
                        Text(catalog.firstOrNull { it.txt("id") == o.txt("item_id") }?.txt("title") ?: o.txt("item_id"), fontWeight = FontWeight.Bold)
                        Text("-${o.number("cost")} عملة • ${o.txt("created_at").take(10)}", color = colors.gold)
                    }
                }
            }

            if (baseSection == "gifts") {
                item(key = "gift_friends") {
                    PulseSurfaceCard {
                        Text("اختر صديقًا من المتابعة المتبادلة", fontWeight = FontWeight.Bold)
                        if (friends.isEmpty()) Text("لا يوجد أصدقاء متبادلون متاحون.", color = colors.onSurfaceMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(friends, key = { it.id }) { f ->
                                FilterChip(selected = recipient == f.id, onClick = { recipient = f.id }, label = { Text(f.displayName) })
                            }
                        }
                    }
                }
                items(catalog.filter { it.txt("category") == "gift" }, key = { "gift_${it.txt("id")}" }) { item ->
                    PulseSurfaceCard(accent = colors.pink) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = colors.pink)
                            Text(item.txt("title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${item.number("price")} عملة", color = colors.gold, fontWeight = FontWeight.Bold)
                        }
                        PulsePrimaryButton(
                            onClick = { pendingItem = item.txt("id") },
                            enabled = recipient.isNotBlank() && !busy && !error && (balance ?: 0) >= item.number("price"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("إرسال الهدية") }
                    }
                }
                item(key = "gifts_received_title") { Text("الهدايا الواردة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(orders.filter { it.txt("recipient_id") == uid && it.txt("buyer_id") != uid }, key = { "rgift_${it.txt("id")}" }) { o ->
                    PulseSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = colors.pink)
                            Text(catalog.firstOrNull { it.txt("id") == o.txt("item_id") }?.txt("title") ?: "هدية", fontWeight = FontWeight.Bold)
                        }
                        Text(o.txt("created_at").take(10), color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (baseSection == "cup_bracket") {
                item(key = "cup_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Text("كأس نيكسا", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.gold)
                        Text(
                            "تصفيات مفتوحة ثم مباريات إقصائية لعدد 2 أو 4 أو 8 متأهلين. تتقدم الجولات تلقائيًا بعد انتهاء التصويت؛ ويُحسم التعادل لصالح الطرف الأول في الجدول.",
                            color = colors.onSurfaceMuted
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cupSeasons, key = { it.txt("id") }) { season ->
                                FilterChip(
                                    selected = seasonId == season.txt("id"),
                                    onClick = { seasonId = season.txt("id") },
                                    label = { Text(season.txt("season").take(7)) }
                                )
                            }
                        }
                        val selected = cupSeasons.firstOrNull { it.txt("id") == seasonId }
                        if (selected != null) {
                            PulseStatusPill(
                                label = if (selected.txt("finished") == "true") "انتهت البطولة"
                                else if (selected.number("stage") == 0L) "التصفيات جارية"
                                else "الجولة ${selected.number("stage")}",
                                color = colors.gold
                            )
                        }
                        PulsePrimaryButton(onClick = { onSection("cup") }, modifier = Modifier.fillMaxWidth()) {
                            Text("فتح التصفيات والمباريات")
                        }
                    }
                }
                val matches = cupMatches.filter { it.txt("season_id") == seasonId }
                if (matches.isEmpty() && !loading) item(key = "cup_empty") {
                    Text("تظهر شجرة المباريات بعد إغلاق التصفيات.", color = colors.onSurfaceMuted)
                }
                matches.groupBy { it.number("round") }.toSortedMap().forEach { (round, rows) ->
                    item(key = "cup_round_$round") {
                        Text("الجولة $round", style = MaterialTheme.typography.titleMedium, color = colors.gold, fontWeight = FontWeight.Bold)
                    }
                    items(rows, key = { "match_${it.txt("event_id")}" }) { match ->
                        PulseSurfaceCard(accent = colors.primary) {
                            Text("مباراة ${match.number("slot")}", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                            Text("${match.txt("player_a_name")}  VS  ${match.txt("player_b_name")}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (match.txt("finalized") == "true") {
                                    if (match.txt("winner").isBlank()) "لا فائز" else "الفائز: ${match.txt("winner_name")}"
                                } else "تنتهي: ${match.txt("ends_at").take(10)}",
                                color = colors.gold
                            )
                        }
                    }
                    val byes = cupByes.count { it.txt("season_id") == seasonId && it.number("round") == round }
                    if (byes > 0) item(key = "cup_bye_$round") {
                        Text("تأهل مباشر: $byes بسبب عدم اكتمال عدد المتأهلين", color = colors.onSurfaceMuted)
                    }
                }
            }

            if (baseSection == "world_league") {
                item(key = "wl_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.gold)
                            Text("دوري العوالم", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "جدول الشهر الجاري من البطولات الأسبوعية المنتهية: 3 نقاط للفوز المنفرد ونقطة للتعادل على المركز الأول مع أصوات.",
                            color = colors.onSurfaceMuted
                        )
                        PulsePrimaryButton(onClick = { onSection("world") }, modifier = Modifier.fillMaxWidth()) {
                            Text("فتح بطولة العوالم")
                        }
                    }
                }
                itemsIndexed(worldLeague, key = { index, row -> row.txt("group_id").ifBlank { "wl_$index" } }) { index, row ->
                    PulseSurfaceCard(accent = if (index == 0) colors.gold else null) {
                        Text("#${index + 1}  ${row.txt("group_name")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "النقاط: ${row.number("points")} • البطولات: ${row.number("played")} • الأصوات: ${row.number("votes")}",
                            color = colors.gold
                        )
                    }
                }
                if (worldLeague.isEmpty() && !loading) item(key = "wl_empty") {
                    Text("لا توجد بطولات عوالم مكتملة هذا الشهر حتى الآن.", color = colors.onSurfaceMuted)
                }
            }

            if (baseSection == "anon") {
                item(key = "anon_form") {
                    PulseHeroCard(accent = colors.pink) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = colors.pink)
                            Text("شارك دون إظهار اسمك", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "هويتك مخفية عن المستخدمين، وليست مخفية عن إدارة المنصة. لا تنشر معلومات شخصية أو إساءات. 3 مشاركات يوميًا.",
                            color = colors.onSurfaceMuted
                        )
                        OutlinedTextField(
                            value = socialText,
                            onValueChange = { socialText = it.take(500) },
                            label = { Text("اكتب فكرتك") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        PulsePrimaryButton(
                            onClick = { socialAction("anon_publish", text = socialText) { socialText = "" } },
                            enabled = !busy && !error && socialText.trim().length >= 3,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("نشر دون اسم") }
                    }
                }
                items(socialRows, key = { "anon_${it.txt("id")}" }) { post ->
                    PulseSurfaceCard {
                        Text("مشارك مجهول", fontWeight = FontWeight.Bold, color = colors.primary)
                        Text(post.txt("body"))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(post.txt("created_at").take(10), color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                            if (post.txt("is_mine") == "true") {
                                TextButton(onClick = { socialAction("anon_remove", post.txt("id")) }, enabled = !busy) {
                                    Text("حذف مشاركتي", color = colors.danger)
                                }
                            } else {
                                TextButton(
                                    onClick = { reportId = post.txt("id") },
                                    enabled = !busy && post.txt("reported") != "true"
                                ) {
                                    Text(if (post.txt("reported") == "true") "تم الإبلاغ" else "إبلاغ")
                                }
                            }
                        }
                    }
                }
            }

            if (baseSection == "polls") {
                val selectedPoll = socialRows.firstOrNull { it.txt("id") == pollId }
                if (pollId.isBlank()) {
                    item(key = "poll_create") {
                        PulseHeroCard(accent = colors.gold) {
                            Text("أنشئ استطلاعًا لمدة 24 ساعة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(socialText, { socialText = it.take(160) }, label = { Text("السؤال") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(optionA, { optionA = it.take(80) }, label = { Text("الخيار الأول") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(optionB, { optionB = it.take(80) }, label = { Text("الخيار الثاني") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(optionC, { optionC = it.take(80) }, label = { Text("الخيار الثالث (اختياري)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(optionD, { optionD = it.take(80) }, label = { Text("الخيار الرابع (اختياري)") }, modifier = Modifier.fillMaxWidth())
                            val choices = listOf(optionA, optionB, optionC, optionD).map { it.trim() }.filter { it.isNotBlank() }
                            PulsePrimaryButton(
                                onClick = {
                                    socialAction("poll_create", text = socialText, options = choices) {
                                        socialText = ""; optionA = ""; optionB = ""; optionC = ""; optionD = ""
                                    }
                                },
                                enabled = !busy && !error && socialText.trim().length >= 5 && choices.size >= 2 &&
                                    choices.distinctBy { it.lowercase() }.size == choices.size,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("نشر الاستطلاع") }
                        }
                    }
                    items(socialRows, key = { "poll_${it.txt("id")}" }) { poll ->
                        PulseSurfaceCard(onClick = { pollId = poll.txt("id"); pollTotals = emptyList(); pollMine = null }) {
                            Text(poll.txt("question"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("عرض التصويت والنتائج", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else if (selectedPoll != null) {
                    item(key = "poll_detail") {
                        PulseSurfaceCard(accent = colors.gold) {
                            Text(selectedPoll.txt("question"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val open = runCatching { Instant.parse(selectedPoll.txt("ends_at")).isAfter(Instant.now()) }.getOrDefault(false)
                            PulseStatusPill(if (open) "مفتوح للتصويت" else "انتهى التصويت", if (open) colors.success else colors.onSurfaceMuted)
                            val choices = runCatching { selectedPoll.getAsJsonArray("options").map { it.asString } }.getOrDefault(emptyList())
                            val total = pollTotals.sumOf { it.number("votes") }
                            choices.forEachIndexed { index, choice ->
                                val votes = pollTotals.firstOrNull { it.number("choice") == index.toLong() }?.number("votes") ?: 0
                                val fraction = if (total > 0) votes.toFloat() / total else 0f
                                Text(choice + " • $votes صوت" + if (pollMine == index) " ✓" else "", fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                                if (open && pollMine == null) {
                                    OutlinedButton(
                                        onClick = { socialAction("poll_vote", pollId, choice = index) },
                                        enabled = !busy && !error && !loading,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("تصويت") }
                                }
                            }
                            Text("إجمالي الأصوات: $total", color = colors.onSurfaceMuted)
                            if (open && pollMine != null) {
                                TextButton(onClick = { socialAction("poll_remove", pollId) }, enabled = !busy) {
                                    Text("إلغاء تصويتي", color = colors.danger)
                                }
                            }
                        }
                    }
                } else if (!loading) item(key = "poll_missing") {
                    Text("لم يعد الاستطلاع متاحًا.", color = colors.onSurfaceMuted)
                }
            }

            if (baseSection == "quiz") {
                item(key = "quiz_header") {
                    PulseHeroCard(accent = colors.gold) {
                        Text("معركة العقول", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("خمسة أسئلة يومية بتوقيت UTC. محاولة واحدة لكل سؤال؛ النتيجة تُحتسب على الخادم.", color = colors.onSurfaceMuted)
                        Text("أجبت عن ${quiz.count { it.txt("answered") == "true" }} / ${quiz.size} سؤال", color = colors.primary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !showQuizBoard, onClick = { showQuizBoard = false }, label = { Text("الأسئلة") })
                            FilterChip(selected = showQuizBoard, onClick = { showQuizBoard = true }, label = { Text("المتصدرون") })
                        }
                    }
                }
                if (!showQuizBoard) {
                    items(quiz, key = { "q_${it.txt("id")}" }) { q ->
                        val answered = q.txt("answered") == "true"
                        val choices = runCatching { q.getAsJsonArray("options").map { it.asString } }.getOrDefault(emptyList())
                        PulseSurfaceCard(accent = if (answered) colors.success else null) {
                            Text(q.txt("question"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (answered) PulseStatusPill("تمت الإجابة", colors.success, Icons.Rounded.CheckCircle)
                            else choices.forEachIndexed { index, choice ->
                                OutlinedButton(
                                    onClick = {
                                        val repo = repository
                                        if (repo != null && !busy) {
                                            busy = true
                                            scope.launch {
                                                val result = repo.cityQuizAnswer(q.number("id").toInt(), index)
                                                busy = false
                                                message = when (result) {
                                                    true -> "إجابة صحيحة!"
                                                    false -> "إجابة غير صحيحة."
                                                    null -> "تعذر تسجيل الإجابة أو سبق إرسالها."
                                                }
                                                revision++
                                            }
                                        }
                                    },
                                    enabled = !busy && !loading && !error,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(choice) }
                            }
                        }
                    }
                } else {
                    itemsIndexed(quizBoard, key = { index, row -> row.txt("user_id").ifBlank { "qb_$index" } }) { index, row ->
                        PulseSurfaceCard(accent = if (index == 0) colors.gold else null) {
                            Text("#${index + 1}  ${row.txt("display_name")}", fontWeight = FontWeight.Bold)
                            Text("${row.number("score")} صحيحة من ${row.number("answered")} إجابات", color = colors.primary)
                        }
                    }
                    if (quizBoard.isEmpty() && !loading) item(key = "qb_empty") {
                        Text("لا توجد نتائج عامة اليوم.", color = colors.onSurfaceMuted)
                    }
                }
            }

            if (baseSection == "radar") {
                item(key = "radar_card") {
                    PulseHeroCard(accent = colors.secondary) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, tint = colors.secondary)
                            Text("رادار الأنشطة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                            val center = Offset(size.width / 2, size.height / 2)
                            val radius = size.height * 0.44f
                            for (i in 1..4) drawCircle(colors.secondary.copy(alpha = 0.28f), radius * i / 4f, center, style = Stroke(2f))
                            drawLine(colors.secondary.copy(alpha = 0.32f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y))
                            drawLine(colors.secondary.copy(alpha = 0.32f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius))
                            radar.take(12).forEachIndexed { i, _ ->
                                val angle = i * 2 * Math.PI / 12
                                val r = radius * (0.35f + (i % 3) * 0.25f)
                                val pt = Offset(center.x + (cos(angle) * r).toFloat(), center.y + (sin(angle) * r).toFloat())
                                drawCircle(colors.pink.copy(alpha = 0.28f), 14f, pt)
                                drawCircle(colors.secondary, 6f, pt)
                            }
                        }
                        Text("${radar.size} نشاطًا محمّلًا • تحديث كل 15 ثانية", color = colors.secondary, fontWeight = FontWeight.Bold)
                        Text("رسم تخطيطي للأنشطة، وليس مواقع جغرافية.", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(radar, key = { "rad_${it.txt("id")}" }) { e ->
                    PulseSurfaceCard(onClick = { onSection(eventSection(e.txt("kind"))) }) {
                        Text(e.txt("title"), fontWeight = FontWeight.Bold)
                        Text(e.txt("description"), color = colors.onSurfaceMuted)
                        Text("فتح قسم النشاط", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (baseSection == "map") {
                item(key = "map_header") {
                    PulseHeroCard(accent = colors.secondary) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.secondary)
                            Text("نبض الدول", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "إحصاءات مجمعة لآخر 30 يومًا. اختيار الدولة اختياري، ولا نطلب الموقع الجغرافي. لا تظهر دولة بأقل من 5 مشاركين.",
                            color = colors.onSurfaceMuted
                        )
                        Text("اختيارك: ${countryNames[country] ?: "غير محدد"}", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { countryPicker = true }) { Text("اختيار الدولة") }
                            if (country.isNotBlank()) {
                                TextButton(onClick = { perform("country_clear", "") }, enabled = !busy) {
                                    Text("إلغاء المشاركة", color = colors.danger)
                                }
                            }
                        }
                        TextButton(onClick = { onSection("country") }) { Text("فتح تحديات الثقافات") }
                    }
                }
                if (countries.isEmpty() && !loading) item(key = "map_empty") {
                    Text("لا توجد بيانات مجمعة كافية للعرض.", color = colors.onSurfaceMuted)
                }
                items(countries.sortedByDescending { it.number("entries") }, key = { "ct_${it.txt("country")}" }) { c ->
                    PulseSurfaceCard {
                        Text(countryNames[c.txt("country")] ?: c.txt("country"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${c.number("participants")} مشارك • ${c.number("entries")} نبضة", color = colors.primary)
                    }
                }
            }

            item(key = "extra_footer") { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (countryPicker) {
        AlertDialog(
            onDismissRequest = { countryPicker = false },
            title = { Text("اختر الدولة اختياريًا") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(countryNames.entries.toList(), key = { it.key }) { (key, label) ->
                        TextButton(onClick = { countryPicker = false; perform("country", key) }, enabled = !busy) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { countryPicker = false }) { Text("إغلاق") } }
        )
    }

    if (pendingItem.isNotBlank()) {
        val item = catalog.firstOrNull { it.txt("id") == pendingItem }
        if (item != null) {
            AlertDialog(
                onDismissRequest = { pendingItem = "" },
                title = { Text("تأكيد العملية") },
                text = {
                    val to = if (baseSection == "gifts") " إلى ${friends.firstOrNull { it.id == recipient }?.displayName.orEmpty()}" else ""
                    Text("${item.txt("title")} • ${item.number("price")} عملة$to")
                },
                confirmButton = {
                    TextButton(
                        onClick = { perform(if (baseSection == "gifts") "gift" else "buy", pendingItem, recipient) },
                        enabled = !busy
                    ) { Text("تأكيد") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingItem = "" }, enabled = !busy) { Text("إلغاء") }
                }
            )
        }
    }

    if (reportId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { reportId = "" },
            title = { Text("إبلاغ عن المحتوى") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it.take(300) },
                    label = { Text("سبب الإبلاغ") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { socialAction("anon_report", reportId, reportReason) { reportId = ""; reportReason = "" } },
                    enabled = !busy && reportReason.trim().length >= 3
                ) { Text("إرسال البلاغ") }
            },
            dismissButton = {
                TextButton(onClick = { reportId = "" }) { Text("إلغاء") }
            }
        )
    }
}
