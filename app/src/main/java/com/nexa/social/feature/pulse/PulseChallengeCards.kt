package com.nexa.social.feature.pulse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.delay

internal fun JsonObject.challengeText(key: String): String =
    runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")

internal fun JsonObject.challengeNumber(key: String): Long =
    runCatching { get(key)?.asLong ?: 0L }.getOrDefault(0L)

internal fun JsonObject.challengeFlag(key: String): Boolean =
    runCatching { get(key)?.asBoolean == true }.getOrDefault(false)

internal fun challengeInstant(value: String): Instant? =
    runCatching { Instant.parse(value) }.getOrNull()

internal fun challengeState(start: String, end: String, now: Instant): String = when {
    challengeInstant(end)?.let { now >= it } == true -> "ENDED"
    challengeInstant(start)?.let { now < it } == true -> "UPCOMING"
    challengeInstant(end) != null && challengeInstant(start) != null -> "OPEN"
    else -> "UNKNOWN"
}

internal fun challengeKind(kind: String): String = when (kind) {
    "weekly" -> "بطولة أسبوعية"
    "monthly" -> "بطولة شهرية"
    "cup" -> "كأس نيكسا"
    "cup_qualifier" -> "تصفيات الكأس"
    "duel" -> "مواجهة"
    "team" -> "فرق"
    "world" -> "عوالم"
    "lightning" -> "برق"
    "live" -> "فعالية مباشرة"
    "private" -> "خاص"
    "talent" -> "مواهب"
    "creative" -> "إبداع"
    "collab" -> "تعاون"
    "country" -> "ثقافات"
    "opinion" -> "رأي"
    "charity" -> "مبادرة"
    else -> "تحدي المجتمع"
}

/**
 * Isolated 1-second countdown timer so only this tiny composable recomposes each tick.
 */
@Composable
internal fun ChallengeCountdown(
    start: String,
    end: String,
    compact: Boolean = false,
    onBoundary: () -> Unit = {}
) {
    val colors = pulseColors()
    var now by remember(start, end) { mutableStateOf(Instant.now()) }
    val callback by rememberUpdatedState(onBoundary)
    LaunchedEffect(start, end) {
        var previous = challengeState(start, end, now)
        while (true) {
            delay(1_000)
            now = Instant.now()
            val state = challengeState(start, end, now)
            if (state != previous) {
                previous = state
                callback()
            }
            if (state == "ENDED" || state == "UNKNOWN") break
        }
    }
    val status = challengeState(start, end, now)
    val from = challengeInstant(start)
    val until = challengeInstant(end)
    val target = if (status == "UPCOMING") from else until
    val seconds = target?.let { Duration.between(now, it).seconds.coerceAtLeast(0) } ?: 0L
    val statusColor = when (status) {
        "OPEN" -> colors.success
        "UPCOMING" -> colors.secondary
        else -> colors.gold
    }
    val statusIcon = when (status) {
        "OPEN" -> Icons.Rounded.RadioButtonChecked
        "UPCOMING" -> Icons.Rounded.Schedule
        else -> Icons.Rounded.EmojiEvents
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
            Text(
                text = when (status) {
                    "OPEN" -> "نشط الآن"
                    "UPCOMING" -> "يبدأ بعد"
                    "ENDED" -> "انتهى التحدي"
                    else -> "الوقت غير متاح"
                },
                color = statusColor,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium
            )
            Spacer(Modifier.weight(1f))
            if (status == "OPEN" || status == "UPCOMING") {
                val d = seconds / 86_400
                val clock = String.format(
                    Locale.US,
                    "%02d:%02d:%02d",
                    (seconds / 3_600) % 24,
                    (seconds / 60) % 60,
                    seconds % 60
                )
                Text(
                    text = if (d > 0) "${d}ي  $clock" else clock,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall
                )
            }
        }
        if (from != null && until != null && status != "UNKNOWN") {
            val total = Duration.between(from, until).seconds.coerceAtLeast(1)
            val elapsed = Duration.between(from, now).seconds.coerceIn(0, total)
            LinearProgressIndicator(
                progress = { elapsed.toFloat() / total.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = statusColor,
                trackColor = colors.surfaceMuted
            )
        }
    }
}

@Composable
internal fun ChallengeStatusPill(label: String, color: Color = MaterialTheme.colorScheme.primary) {
    PulseStatusPill(label = label, color = color)
}

@Composable
internal fun ChallengeCatalogCard(
    row: JsonObject,
    onOpen: () -> Unit,
    onBoundary: () -> Unit
) {
    val colors = pulseColors()
    PulseSurfaceCard(onClick = onOpen, padding = 14) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PulseStatusPill(challengeKind(row.challengeText("kind")), colors.primary)
            if (row.challengeFlag("submitted")) PulseStatusPill("نشرت", colors.success)
            else if (row.challengeFlag("joined")) PulseStatusPill("منضم", colors.success)
            if (row.challengeFlag("voted")) PulseStatusPill("صوّتت", colors.gold)
        }
        Text(
            text = row.challengeText("title"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = row.challengeText("description"),
            color = colors.onSurfaceMuted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        ChallengeCountdown(row.challengeText("starts_at"), row.challengeText("ends_at"), compact = true, onBoundary = onBoundary)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Group, contentDescription = null, tint = colors.onSurfaceMuted, modifier = Modifier.size(16.dp))
                Text("المشاركون: ${row.challengeNumber("member_count")}", color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Article, contentDescription = null, tint = colors.onSurfaceMuted, modifier = Modifier.size(16.dp))
                Text("المشاركات: ${row.challengeNumber("entry_count")}", color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
            }
        }
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text(if (row.challengeText("challenge_status") == "ENDED") "عرض النتائج" else "عرض التحدي", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun ChallengeDuelScore(row: JsonObject, onProfile: (String) -> Unit) {
    val colors = pulseColors()
    val a = row.challengeNumber("challenger_votes")
    val b = row.challengeNumber("challenged_votes")
    val result = row.challengeText("outcome")
    PulseSurfaceCard(accent = colors.pink) {
        Text(row.challengeText("title"), fontWeight = FontWeight.Bold, color = colors.onSurface)
        PulseStatusPill(
            label = if (result.isNotBlank()) "نتيجة معتمدة" else "مواجهة الأصدقاء",
            color = colors.gold,
            icon = if (result.isNotBlank()) Icons.Rounded.Verified else null
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = { onProfile(row.challengeText("challenger_id")) }) {
                    Text(row.challengeText("challenger_name"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(a.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.primary)
            }
            Text("VS", color = colors.onSurfaceMuted, fontWeight = FontWeight.Bold)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = { onProfile(row.challengeText("challenged_user_id")) }) {
                    Text(row.challengeText("challenged_name"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(b.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = colors.pink)
            }
        }
        LinearProgressIndicator(
            progress = { if (a + b > 0) a.toFloat() / (a + b).toFloat() else 0.5f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp)),
            color = colors.primary,
            trackColor = colors.pink.copy(alpha = 0.35f)
        )
        Text(
            text = when (result) {
                "WIN_A" -> "الفائز: ${row.challengeText("challenger_name")}"
                "WIN_B" -> "الفائز: ${row.challengeText("challenged_name")}"
                "DRAW" -> "تعادل — نتيجة مثبتة"
                "NO_CONTEST" -> "لا فائز: لم يشارك الطرفان"
                "EXPIRED" -> "انتهت الدعوة دون قبول"
                else -> if (challengeInstant(row.challengeText("ends_at"))?.isAfter(Instant.now()) == true) {
                    "المواجهة مستمرة • أصوات المجتمع"
                } else {
                    "بانتظار اعتماد الخادم"
                }
            },
            color = colors.gold,
            fontWeight = FontWeight.Bold
        )
        if (result.startsWith("WIN")) {
            Text("جائزة الفوز المؤهل: 25 عملة", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
