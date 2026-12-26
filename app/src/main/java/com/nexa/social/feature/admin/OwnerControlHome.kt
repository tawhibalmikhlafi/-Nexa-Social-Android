package com.nexa.social.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.JsonObject
import com.nexa.social.core.common.formatCompactCount
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private data class OwnerSectionGroup(val title: String, val items: List<Pair<Int, String>>)

private val sectionGroups = listOf(
    OwnerSectionGroup(
        "المستخدمون والمحتوى",
        listOf(0 to "المستخدمون", 1 to "البلاغات", 6 to "المحتوى", 15 to "العقوبات والاعتراضات")
    ),
    OwnerSectionGroup(
        "المجتمعات والتفاعل",
        listOf(10 to "المجموعات", 11 to "العوالم", 18 to "بلاغات العوالم", 12 to "نبض نيكسا")
    ),
    OwnerSectionGroup(
        "النشر والدعم",
        listOf(2 to "الإعلانات الرسمية", 3 to "المنشورات الرسمية", 7 to "الحملات الإعلانية", 14 to "جدولة النشر", 5 to "الدعم الفني")
    ),
    OwnerSectionGroup(
        "الأمان والنظام",
        listOf(4 to "إعدادات المنصة", 8 to "الأمان", 9 to "سجل العمليات", 13 to "التحليلات", 16 to "صحة النظام", 17 to "المشرفون")
    )
)

private val sections = sectionGroups.flatMap { it.items }

internal fun ownerSectionTitle(section: Int): String = sections.firstOrNull { it.first == section }?.second ?: "مركز قيادة Nexa"

private fun sectionIcon(id: Int): ImageVector = when (id) {
    0 -> Icons.Default.People
    1 -> Icons.Default.Report
    2 -> Icons.Default.Campaign
    3 -> Icons.Default.Newspaper
    4 -> Icons.Default.Tune
    5 -> Icons.Default.SupportAgent
    6 -> Icons.Default.Article
    7 -> Icons.Default.Campaign
    8 -> Icons.Default.Security
    9 -> Icons.Default.History
    10 -> Icons.Default.Groups
    11 -> Icons.Default.Public
    12 -> Icons.Default.Bolt
    13 -> Icons.Default.Insights
    14 -> Icons.Default.Schedule
    15 -> Icons.Default.Gavel
    16 -> Icons.Default.HealthAndSafety
    17 -> Icons.Default.SupervisorAccount
    18 -> Icons.Default.Flag
    else -> Icons.Default.AdminPanelSettings
}

private val attentionMetricKeys = setOf("reports_open", "world_reports_total", "support_total")

private fun JsonObject.value(key: String): String = runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonObject.numericValue(key: String): Long? = runCatching {
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong
}.getOrNull()

private val metrics = listOf(
    "users_total" to "المستخدمون", "users_today" to "تسجيلات اليوم",
    "posts_total" to "المنشورات", "reports_open" to "بلاغات المحتوى المفتوحة",
    "clips_total" to "الريلزات", "stories_total" to "القصص", "groups_total" to "المجموعات",
    "worlds_total" to "العوالم", "pulse_total" to "مشاركات النبض", "support_total" to "تذاكر الدعم",
    "suspended_users" to "الحسابات المقيدة", "banned_users" to "الحسابات المحظورة",
    "world_reports_total" to "بلاغات العوالم", "active_7d" to "نشط خلال 7 أيام"
)

@Composable
internal fun OwnerControlHome(
    stats: JsonObject?,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    capturedAtMs: Long? = null,
    onRefresh: (() -> Unit)? = null
) {
    var sectionQuery by remember { mutableStateOf("") }
    val trimmedQuery = sectionQuery.trim()
    val filteredSections = remember(trimmedQuery) {
        if (trimmedQuery.isBlank()) emptyList()
        else sections.filter { (_, label) -> label.contains(trimmedQuery, ignoreCase = true) }
    }
    val updatedLabel = remember(stats, capturedAtMs) {
        when {
            stats == null -> "لم تتوفر الإحصائيات بعد"
            capturedAtMs != null -> "آخر تحديث: " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(capturedAtMs))
            else -> "آخر لقطة من قاعدة البيانات"
        }
    }

    LazyColumn(
        modifier.fillMaxWidth().testTag("owner_home"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF17243B), contentColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFF2E4368))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("NEXA CONTROL CENTER", color = Color(0xFF9DBEFF), style = MaterialTheme.typography.labelLarge)
                            Text("نظرة عامة على المنصة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(updatedLabel, color = Color(0xFFD7E4FC), style = MaterialTheme.typography.labelMedium)
                        }
                        if (onRefresh != null) {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Default.Refresh, contentDescription = "تحديث الإحصائيات", tint = Color(0xFF9DBEFF))
                            }
                        }
                    }
                    metrics.take(8).chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label) ->
                                val num = stats?.numericValue(key)
                                val display = num?.let(::formatCompactCount) ?: stats?.value(key).orEmpty()
                                val urgent = key in attentionMetricKeys && (num ?: 0L) > 0L
                                MetricTile(label, display, Modifier.weight(1f), highlightAttention = urgent)
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = sectionQuery,
                onValueChange = { sectionQuery = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                placeholder = { Text("ابحث في مراكز الإدارة (مثل: البلاغات، الدعم، الأمان)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (sectionQuery.isNotEmpty()) {
                    { IconButton(onClick = { sectionQuery = "" }) { Icon(Icons.Default.Close, contentDescription = "مسح البحث") } }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color(0xFF131D30),
                    unfocusedContainerColor = Color(0xFF131D30),
                    focusedPlaceholderColor = Color(0xFF8FA3C4),
                    unfocusedPlaceholderColor = Color(0xFF8FA3C4),
                    focusedBorderColor = Color(0xFF7DA8FF),
                    unfocusedBorderColor = Color(0xFF2B3D5E)
                )
            )
        }

        if (trimmedQuery.isNotBlank()) {
            item {
                Text(
                    "نتائج البحث (${filteredSections.size})",
                    color = Color(0xFFCFDDF7),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (filteredSections.isEmpty()) {
                item {
                    Text(
                        "لا يوجد قسم مطابق لعبارة البحث.",
                        color = Color(0xFF9FB0CE),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(filteredSections.chunked(2), key = { "search_" + it.first().first }) { pair ->
                    SectionPairRow(pair, stats, onOpen)
                }
            }
        } else {
            sectionGroups.forEach { group ->
                item(key = "hdr_" + group.title) {
                    Text(
                        text = group.title,
                        color = Color(0xFF9DBEFF),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(group.items.chunked(2), key = { "grp_" + group.title + "_" + it.first().first }) { pair ->
                    SectionPairRow(pair, stats, onOpen)
                }
            }
        }
    }
}

@Composable
private fun SectionPairRow(pair: List<Pair<Int, String>>, stats: JsonObject?, onOpen: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pair.forEach { (id, label) ->
            val badgeCount = when (id) {
                1 -> stats?.numericValue("reports_open")
                5 -> stats?.numericValue("support_total")
                18 -> stats?.numericValue("world_reports_total")
                else -> null
            }?.takeIf { it > 0L }
            Card(
                onClick = { onOpen(id) },
                modifier = Modifier.weight(1f).heightIn(min = 90.dp).testTag("owner_section_" + id),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF19253A), contentColor = Color.White),
                border = BorderStroke(
                    1.dp,
                    if (badgeCount != null) Color(0xFFFFB74D).copy(alpha = 0.65f) else Color(0xFF283956)
                )
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Icon(
                            sectionIcon(id),
                            contentDescription = null,
                            tint = if (badgeCount != null) Color(0xFFFFC971) else Color(0xFF9DBEFF),
                            modifier = Modifier.size(22.dp)
                        )
                        if (badgeCount != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFFB74D).copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = formatCompactCount(badgeCount),
                                    color = Color(0xFFFFD18A),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier, highlightAttention: Boolean = false) {
    Card(
        modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlightAttention) Color(0xFF3A2D21) else Color(0xFF263752),
            contentColor = Color.White
        ),
        border = if (highlightAttention) BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.7f)) else null
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                value.ifBlank { "—" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlightAttention) Color(0xFFFFD18A) else Color.White,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlightAttention) Color(0xFFFFE5B8) else Color(0xFFD9E5F7),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun OwnerMetricsPanel(stats: JsonObject?, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("مؤشرات فعلية من الخادم؛ — تعني عدم توفر القيمة.", color = Color.White) }
        items(metrics.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (key, label) ->
                    val num = stats?.numericValue(key)
                    val display = num?.let(::formatCompactCount) ?: stats?.value(key).orEmpty()
                    val urgent = key in attentionMetricKeys && (num ?: 0L) > 0L
                    MetricTile(label, display, Modifier.weight(1f), highlightAttention = urgent)
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable internal fun OwnerCommunityPanel(admin: SupabaseOwnerAdminDataSource?, kind: String, modifier: Modifier = Modifier, vm: OwnerCommunityViewModel = viewModel(key = "owner_community_"+kind)) {
    var query by remember(kind) { mutableStateOf("") }
    var submitted by remember(kind) { mutableStateOf("") }
    var page by remember(kind) { mutableIntStateOf(0) }
    var revision by remember(kind) { mutableIntStateOf(0) }
    val state by vm.state.collectAsStateWithLifecycle()
    val loading = state.loading
    val rows = state.data?.rows
    val holds = state.data?.holds
    var actionError by remember(kind) { mutableStateOf<String?>(null) }
    var selected by remember(kind) { mutableStateOf<JsonObject?>(null) }
    var reason by remember(kind) { mutableStateOf("") }
    var busy by remember(kind) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(admin, kind, submitted, page, revision) { actionError = null; vm.load(admin, kind, submitted, page) }
    DisposableEffect(vm) { onDispose { vm.clear() } }
    selected?.let { row ->
        val frozen = row.value("id") in holds.orEmpty()
        AlertDialog(onDismissRequest = { if (!busy) selected = null }, title = { Text(if (frozen) "رفع التجميد" else "تجميد النشاط الجديد") },
            text = { Column { Text(row.value("name")); Text("يمنع التجميد إنشاء المحتوى والعضويات الجديدة وتعديل النشاط الحالي، دون حذف البيانات."); OutlinedTextField(reason, { reason = it }, label = { Text("سبب الإجراء") }) } },
            confirmButton = { TextButton(enabled = !busy && reason.trim().length >= 3, onClick = {
                busy = true
                scope.launch {
                    try {
                        val ok = admin?.ownerOperation(if (frozen) "release" else "hold", ownerArgs("id" to row.value("id"), "kind" to kind, "reason" to reason)).isTrue()
                        if (ok) { selected = null; revision++ } else actionError = admin?.lastError ?: "لم يؤكد الخادم الإجراء"
                    } finally { busy = false }
                }
            }) { Text("تأكيد") } }, dismissButton = { TextButton(onClick = { selected = null }, enabled = !busy) { Text("إلغاء") } })
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("دليل إداري • بيانات تعريفية وإحصائيات دون كشف المحتوى الخاص", color = Color(0xFFDFE7F4))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("بحث بالاسم") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { submitted = query; page = 0; revision++ }, enabled = !loading) { Text("بحث") }
            OutlinedButton(onClick = { revision++ }, enabled = !loading) { Text("تحديث") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        (actionError ?: state.error)?.let { Text(it, color = Color(0xFFFF9C9C)) }
        if (rows?.isEmpty() == true && !loading) Text("لا توجد نتائج", color = Color.White)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows.orEmpty(), key = { it.value("id") }) { row ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF19253A), contentColor = Color.White)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(row.value("name"), style = MaterialTheme.typography.titleLarge)
                        Text("الخصوصية: " + row.value("privacy"))
                        Text("الأعضاء: " + row.value("members") + " • المنشورات: " + row.value("posts"))
                        Text("البلاغات: " + row.value("reports"))
                        if (kind == "groups") Text(if (row.value("archived") == "true") "مؤرشفة" else "غير مؤرشفة")
                        Text("الإنشاء: " + row.value("created_at"), style = MaterialTheme.typography.labelSmall)
                        if (holds != null) OutlinedButton(onClick = { selected = row; reason = "" }, enabled = !busy) { Text(if (row.value("id") in holds.orEmpty()) "رفع تجميد النشاط" else "تجميد النشاط") }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { page-- }, enabled = page > 0 && !loading) { Text("السابق") }
            Text("صفحة " + (page + 1), color = Color.White)
            OutlinedButton(onClick = { page++ }, enabled = rows?.size == 50 && !loading) { Text("التالي") }
        }
    }
}
