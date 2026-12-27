package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import com.nexa.social.domain.model.User
import com.nexa.social.ui.components.NexaEmptyState
import kotlinx.coroutines.launch

internal fun JsonObject?.profileValue(key: String): String? =
    this?.get(key)?.takeUnless { it.isJsonNull }?.asString

internal data class ProfileCompletionInfo(
    val completedCount: Int,
    val totalCount: Int,
    val percent: Int,
    val nextMissingLabel: String?,
    val nextMissingKey: String?
)

internal fun computeProfileCompletion(user: User): ProfileCompletionInfo {
    val checks = listOf(
        Triple("display_name", "الاسم المعروض", user.displayName.isNotBlank()),
        Triple("avatar", "الصورة الشخصية", !user.avatarUri.isNullOrBlank()),
        Triple("cover", "صورة الغلاف", !user.coverUri.isNullOrBlank()),
        Triple("bio", "نبذة عنك", user.bio.isNotBlank()),
        Triple("city", "المدينة", !user.city.isNullOrBlank()),
        Triple("birth_date", "تاريخ الميلاد", !user.birthDate.isNullOrBlank()),
        Triple("skills", "المهارات", !user.skills.isNullOrEmpty()),
        Triple("hobbies", "الهوايات", !user.hobbies.isNullOrEmpty())
    )
    val done = checks.count { it.third }
    val total = checks.size
    val percent = if (total == 0) 0 else (done * 100) / total
    val next = checks.firstOrNull { !it.third }
    return ProfileCompletionInfo(
        completedCount = done,
        totalCount = total,
        percent = percent,
        nextMissingLabel = next?.second,
        nextMissingKey = next?.first
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileOverviewCard(
    user: User,
    overview: JsonObject?,
    owner: Boolean,
    onAchievements: () -> Unit,
    onDetails: () -> Unit,
    onCompleteProfile: (() -> Unit)? = null,
    onCustomize: (() -> Unit)? = null
) {
    val badges = overview?.getAsJsonArray("badges")?.mapNotNull {
        runCatching { it.asJsonObject.profileValue("code") }.getOrNull()
    }.orEmpty()
    val badgeNames = mapOf(
        "FIRST_POST" to "أول منشور",
        "ACTIVE_CREATOR" to "صانع محتوى",
        "HELPFUL_VOICE" to "صوت مؤثر",
        "WORLD_EXPLORER" to "مستكشف",
        "WORLD_BUILDER" to "منشئ مجتمع",
        "SOCIAL_CONNECTOR" to "متواصل",
        "CLIP_MAKER" to "صانع ريلز",
        "STORYTELLER" to "راوي قصص",
        "RISING_STAR" to "نجم صاعد"
    )
    val completion = remember(user) { computeProfileCompletion(user) }
    val walletBalance = overview.profileValue("balance")
    val mutualCount = overview.profileValue("mutual_count")?.toIntOrNull()

    if (badges.isEmpty() && !owner && (mutualCount == null || mutualCount <= 0)) return

    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant.copy(alpha = 0.34f)
        ),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.50f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (owner && (walletBalance != null || onCustomize != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (walletBalance != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("🪙", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "$walletBalance نقطة نبض",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (walletBalance != null) Spacer(Modifier.weight(1f))
                    if (onCustomize != null) {
                        FilledTonalButton(
                            onClick = onCustomize,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("المظهر", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (badges.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "الأوسمة والإنجازات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (owner) {
                        TextButton(
                            onClick = onAchievements,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("عرض الكل", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    badges.take(4).forEach { code ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.11f),
                            border = BorderStroke(0.6.dp, colors.primary.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = "🏅 " + (badgeNames[code] ?: code),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (badges.size > 4) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.surfaceVariant
                        ) {
                            Text(
                                text = "+${badges.size - 4}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (owner) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = if (completion.percent == 100) Color(0xFF10B981) else colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (completion.percent == 100) "ملفك مكتمل تماماً" else "اكتمال الملف الشخصي",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                        }
                        Text(
                            text = "${completion.percent}٪",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (completion.percent == 100) Color(0xFF10B981) else colors.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { completion.completedCount / completion.totalCount.coerceAtLeast(1).toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (completion.percent == 100) Color(0xFF10B981) else colors.primary,
                        trackColor = colors.surfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val nextLabel = completion.nextMissingLabel
                        if (nextLabel != null && onCompleteProfile != null) {
                            TextButton(
                                onClick = onCompleteProfile,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "الخطوة التالية: أضف $nextLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        TextButton(
                            onClick = onDetails,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "التفاصيل والإنجازات",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(Icons.Default.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            } else if (mutualCount != null && mutualCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.People, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = "حسابات تتابعانها معاً: $mutualCount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileArchiveDialog(
    source: SupabaseOwnerAdminDataSource?,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(source, reload) {
        loading = true
        error = ""
        try {
            rows = source?.profileArchive()
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Archive, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("أرشيف المنشورات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = rows?.let { "${it.size} منشور مؤرشف" } ?: "استعرض واستعد منشوراتك المخفية",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            if (error.isNotBlank()) {
                Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall)
            }

            when {
                !loading && rows == null -> {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("تعذر تحميل الأرشيف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { reload++ }) { Text("إعادة المحاولة") }
                    }
                }
                !loading && rows?.isEmpty() == true -> {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                        NexaEmptyState(
                            icon = Icons.Default.Archive,
                            title = "لا توجد منشورات مؤرشفة",
                            body = "عند أرشفة أي منشور سيظهر هنا ويمكنك استعادته في أي وقت."
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(rows.orEmpty(), key = { it.profileValue("id").orEmpty() }) { row ->
                            val postId = row.profileValue("id").orEmpty()
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.42f)),
                                border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = row.profileValue("text").orEmpty().ifBlank { "منشور مصوّر" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "أُرشف في ${row.profileValue("archived_at").orEmpty().take(10)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        enabled = !busy,
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                error = ""
                                                try {
                                                    if (source?.profilePostAction(postId, "RESTORE") == true) {
                                                        rows = source.profileArchive()
                                                        onChanged()
                                                    } else {
                                                        error = "تعذرت استعادة المنشور"
                                                    }
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Restore, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("استعادة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
