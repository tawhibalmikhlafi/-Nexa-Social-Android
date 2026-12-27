package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.launch

private fun JsonObject.s(key: String) = runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonObject.child(key: String) = runCatching { getAsJsonObject(key) }.getOrNull()
private fun JsonObject.n(key: String) = runCatching { get(key)?.asLong ?: 0L }.getOrDefault(0L)
private fun formatPulseDateTime(raw: String) = runCatching {
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(raw))
}.getOrDefault(raw.take(10))

private fun eventRoute(kind: String) = when (kind) {
    "weekly", "monthly" -> "season"
    "cup", "cup_qualifier" -> "cup"
    else -> kind
}

private fun rewardLabel(id: String) = when (id) {
    "xp100" -> "مئة نقطة خبرة"
    "streak3" -> "ثلاثة أيام متتالية"
    "firstwin" -> "أول انتصار"
    else -> id
}

@Composable
internal fun PulseCityHistory(
    section: String,
    repository: SupabaseDailyPulseRepository?,
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = pulseColors()
    var revision by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var second by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var claims by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var progress by remember { mutableStateOf<JsonObject?>(null) }
    var catalog by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var equipped by remember { mutableStateOf<JsonObject?>(null) }
    var uid by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val title = when (section) {
        "calendar" -> "تقويم النبض"
        "missions" -> "المهام اليومية والأسبوعية"
        "passport" -> "جواز سفر النبض"
        "museum" -> "متحف الإنجازات"
        else -> "مشترياتي وتخصيص الهوية"
    }
    BackHandler(onBack = onBack)

    LaunchedEffect(section, revision) {
        loading = true
        error = false
        val repo = repository
        if (repo == null) {
            loading = false
            error = true
            return@LaunchedEffect
        }
        uid = repo.leagueUid().orEmpty()
        if (uid.isBlank()) {
            loading = false
            error = true
            return@LaunchedEffect
        }
        suspend fun read(key: String): List<JsonObject> {
            val result = repo.cityRows(key)
            if (result == null) error = true
            return result.orEmpty()
        }
        when (section) {
            "calendar" -> {
                rows = read("radar")
                second = read("calendar_saves")
            }
            "passport" -> {
                rows = read("passport")
                second = read("daily_history")
            }
            "museum" -> {
                rows = read("museum")
                val rewardsResult = repo.leagueRows("rewards")
                if (rewardsResult == null) error = true
                second = rewardsResult.orEmpty()
                progress = repo.leagueProgress()
                if (progress == null) error = true
            }
            "missions" -> {
                rows = read("mission_today")
                second = read("mission_week")
                claims = read("mission_claims")
            }
            "inventory" -> {
                catalog = read("catalog")
                rows = read("orders")
                equipped = read("equipped").firstOrNull()
            }
        }
        loading = false
    }

    fun perform(action: String, value: String) {
        val repo = repository ?: return
        if (busy) return
        busy = true
        scope.launch {
            val ok = repo.cityAction(action, value)
            busy = false
            message = if (ok) "تم تنفيذ العملية" else "تعذر التنفيذ أو سبق الاستلام"
            if (ok) revision++
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(
            title = title,
            onBack = onBack,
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
            if (loading || busy) item(key = "history_progress") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (error) item(key = "history_error") {
                PulseSurfaceCard(accent = colors.danger) {
                    Text("تعذر تحميل بعض البيانات.", color = colors.danger)
                    TextButton(onClick = { revision++ }) { Text("إعادة المحاولة") }
                }
            }
            if (message.isNotBlank()) item(key = "history_msg") {
                Text(message, color = colors.primary, style = MaterialTheme.typography.bodyMedium)
            }
            when (section) {
                "calendar" -> {
                    item(key = "calendar_header") {
                        PulseHeroCard(accent = colors.gold) {
                            Text("المنافسات الحالية والقادمة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("توقيت البداية والنهاية حسب المنطقة الزمنية لجهازك. احفظ الفعاليات لمتابعتها سريعًا.", color = colors.onSurfaceMuted)
                        }
                    }
                    items(rows.sortedBy { it.s("starts_at") }, key = { "cal_${it.s("id")}" }) { row ->
                        val saved = second.any { it.s("event_id") == row.s("id") }
                        PulseSurfaceCard(accent = if (saved) colors.gold else null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(row.s("title"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                IconButton(
                                    onClick = { perform(if (saved) "calendar_remove" else "calendar_save", row.s("id")) },
                                    enabled = !busy && !error
                                ) {
                                    Icon(
                                        imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = if (saved) "إزالة من التقويم" else "حفظ في التقويم",
                                        tint = if (saved) colors.gold else colors.onSurfaceMuted
                                    )
                                }
                            }
                            Text("البداية: ${formatPulseDateTime(row.s("starts_at"))}", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                            Text("النهاية: ${formatPulseDateTime(row.s("ends_at"))}", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onOpen(eventRoute(row.s("kind"))) }) {
                                Text("فتح قسم المنافسة")
                            }
                        }
                    }
                    if (!loading && !error && rows.isEmpty()) item(key = "calendar_empty") {
                        Text("لا توجد فعاليات متاحة الآن.", color = colors.onSurfaceMuted)
                    }
                }
                "passport" -> {
                    item(key = "passport_header") {
                        PulseHeroCard(accent = colors.primary) {
                            Text("سجل رحلتك", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("آخر 100 انضمام وآخر 100 مشاركة يومية. سجل خاص بك.", color = colors.onSurfaceMuted)
                        }
                    }
                    item(key = "passport_joined_header") {
                        Text("المنافسات التي انضممت إليها", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(rows, key = { "pass_ev_${it.s("event_id")}" }) { row ->
                        PulseSurfaceCard {
                            Text(row.child("pulse_league_events")?.s("title").orEmpty().ifBlank { "منافسة" }, fontWeight = FontWeight.Bold)
                            Text("تاريخ الانضمام: ${formatPulseDateTime(row.s("joined_at"))}", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (rows.isEmpty() && !loading) item(key = "passport_joined_empty") {
                        Text("لا توجد منافسات مسجلة.", color = colors.onSurfaceMuted)
                    }
                    item(key = "passport_daily_header") {
                        Text("مشاركات التحدي اليومي", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(second, key = { "pass_daily_${it.s("id")}" }) { row ->
                        PulseSurfaceCard {
                            Text(row.child("pulse_prompts")?.s("title").orEmpty().ifBlank { "نبضة يومية" }, fontWeight = FontWeight.SemiBold)
                            Text(formatPulseDateTime(row.s("created_at")), color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (second.isEmpty() && !loading) item(key = "passport_daily_empty") {
                        Text("لا توجد مشاركات يومية بعد.", color = colors.onSurfaceMuted)
                    }
                }
                "museum" -> {
                    item(key = "museum_header") {
                        PulseHeroCard(accent = colors.gold) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.gold, modifier = Modifier.size(28.dp))
                                Text("إنجازاتي", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(progress?.n("wins")?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.gold)
                                    Text("الانتصارات", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(progress?.n("best_streak")?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                                    Text("أفضل سلسلة", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(progress?.n("xp")?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.secondary)
                                    Text("XP", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                                }
                            }
                        }
                    }
                    item(key = "museum_badges_header") {
                        Text("الأوسمة المكتسبة", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(rows, key = { "badge_${it.s("badge_id")}" }) { row ->
                        val badgeId = row.s("badge_id")
                        PulseSurfaceCard(accent = colors.gold) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.MilitaryTech, contentDescription = null, tint = colors.gold, modifier = Modifier.size(26.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pulseBadgeTitle(badgeId), fontWeight = FontWeight.Bold)
                                    Text(pulseBadgeDescription(badgeId), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                }
                            }
                            Text(formatPulseDateTime(row.s("earned_at")), color = colors.gold, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item(key = "museum_rewards_header") {
                        Text("المكافآت المستلمة", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(second, key = { "rew_${it.s("reward")}" }) { row ->
                        PulseSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(20.dp))
                                Text(rewardLabel(row.s("reward")), fontWeight = FontWeight.Bold)
                            }
                            Text(formatPulseDateTime(row.s("claimed_at")), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceMuted)
                        }
                    }
                    if (!loading && rows.isEmpty() && second.isEmpty()) item(key = "museum_empty") {
                        Text("ستظهر إنجازاتك المكتسبة هنا.", color = colors.onSurfaceMuted)
                    }
                }
                "missions" -> {
                    item(key = "missions_card") {
                        val today = LocalDate.now(ZoneOffset.UTC)
                        val week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        val dailyClaimed = claims.any { it.s("mission") == "daily" && it.s("period_start") == today.toString() }
                        val weeklyClaimed = claims.any { it.s("mission") == "weekly" && it.s("period_start") == week.toString() }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PulseHeroCard(accent = colors.gold) {
                                Text("المهام الاختيارية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("حسب التوقيت العالمي UTC؛ لا عقوبة على الغياب. استلم العملات بعد تحقق الخادم من الإنجاز.", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            PulseSurfaceCard(accent = if (dailyClaimed) colors.success else colors.gold) {
                                Text("مهمة يومية: شارك في نبض اليوم", fontWeight = FontWeight.Bold)
                                Text("${rows.size.coerceAtMost(1)} / 1", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceMuted)
                                LinearProgressIndicator(
                                    progress = { rows.size.coerceAtMost(1).toFloat() },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                PulsePrimaryButton(onClick = { onOpen("daily") }, modifier = Modifier.fillMaxWidth()) {
                                    Text("فتح تحدي اليوم")
                                }
                                TextButton(
                                    onClick = { perform("mission_claim", "daily") },
                                    enabled = rows.isNotEmpty() && !dailyClaimed && !busy && !error
                                ) {
                                    Text(if (dailyClaimed) "تم استلام 5 عملات" else "استلام 5 عملات")
                                }
                            }
                            PulseSurfaceCard(accent = if (weeklyClaimed) colors.success else colors.primary) {
                                Text("مهمة أسبوعية: شارك في ثلاث منافسات", fontWeight = FontWeight.Bold)
                                Text("${second.size.coerceAtMost(3)} / 3", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceMuted)
                                LinearProgressIndicator(
                                    progress = { second.size.coerceAtMost(3) / 3f },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                                )
                                PulsePrimaryButton(onClick = { onOpen("custom") }, modifier = Modifier.fillMaxWidth()) {
                                    Text("استكشاف المنافسات")
                                }
                                TextButton(
                                    onClick = { perform("mission_claim", "weekly") },
                                    enabled = second.size >= 3 && !weeklyClaimed && !busy && !error
                                ) {
                                    Text(if (weeklyClaimed) "تم استلام 15 عملة" else "استلام 15 عملة")
                                }
                            }
                            TextButton(onClick = { onOpen("rewards") }) { Text("المكافآت المتاحة") }
                        }
                    }
                }
                "inventory" -> {
                    val owned = catalog.filter { item ->
                        item.s("category") != "gift" && rows.any {
                            it.s("item_id") == item.s("id") && it.s("buyer_id") == uid && it.s("recipient_id") == uid
                        }
                    }
                    item(key = "inventory_header") {
                        PulseHeroCard(accent = colors.primary) {
                            Text("مظهري في نبض", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            Text("جهّز المنتجات التي اشتريتها لتظهر في بصمة النبض وملفك الشخصي.", color = colors.onSurfaceMuted)
                            TextButton(onClick = { onOpen("shop") }) { Text("فتح المتجر") }
                        }
                    }
                    items(owned, key = { "inv_${it.s("id")}" }) { item ->
                        val active = listOf("frame_id", "theme_id", "badge_id").any { equipped?.s(it) == item.s("id") }
                        PulseSurfaceCard(accent = if (active) colors.success else null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.s("title"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (active) PulseStatusPill("مجهّز", colors.success, Icons.Rounded.CheckCircle)
                            }
                            PulsePrimaryButton(
                                onClick = {
                                    val repo = repository
                                    if (repo != null && !busy) {
                                        busy = true
                                        scope.launch {
                                            val ok = repo.cityAction("equip", item.s("id"))
                                            busy = false
                                            message = if (ok) "تم تجهيز المظهر" else "تعذر التجهيز"
                                            if (ok) revision++
                                        }
                                    }
                                },
                                enabled = !active && !busy && !error,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (active) "مجهّز" else "تجهيز")
                            }
                        }
                    }
                    if (!loading && owned.isEmpty()) item(key = "inventory_empty") {
                        Text("لم تشترِ عناصر تجميلية بعد.", color = colors.onSurfaceMuted)
                    }
                }
            }
            item(key = "history_footer") { Spacer(Modifier.height(20.dp)) }
        }
    }
}
