package com.nexa.social.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource

private val sections = listOf(
    0 to "المستخدمون", 1 to "البلاغات", 6 to "المحتوى", 10 to "المجموعات",
    11 to "العوالم", 12 to "نبض نيكسا", 2 to "الإعلانات الرسمية", 3 to "المنشورات الرسمية",
    7 to "الحملات الإعلانية", 5 to "الدعم الفني", 4 to "إعدادات المنصة", 8 to "الأمان",
    9 to "سجل العمليات", 13 to "التحليلات", 14 to "جدولة النشر", 15 to "العقوبات والاعتراضات", 16 to "صحة النظام", 17 to "المشرفون", 18 to "بلاغات العوالم"
)
internal fun ownerSectionTitle(section: Int): String = sections.firstOrNull { it.first == section }?.second ?: "مركز قيادة Nexa"
private fun JsonObject.value(key: String): String = runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private val metrics = listOf(
    "users_total" to "المستخدمون", "users_today" to "تسجيلات اليوم",
    "posts_total" to "المنشورات", "reports_open" to "بلاغات المحتوى المفتوحة",
    "clips_total" to "الريلزات", "stories_total" to "القصص", "groups_total" to "المجموعات",
    "worlds_total" to "العوالم", "pulse_total" to "مشاركات النبض", "support_total" to "تذاكر الدعم",
    "suspended_users" to "الحسابات المقيدة", "banned_users" to "الحسابات المحظورة",
    "world_reports_total" to "بلاغات العوالم", "active_7d" to "نشط خلال 7 أيام"
)

@Composable internal fun OwnerControlHome(stats: JsonObject?, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth().testTag("owner_home"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17243B), contentColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("NEXA CONTROL CENTER", color = Color(0xFF9DBEFF), style = MaterialTheme.typography.labelLarge)
                    Text("نظرة عامة على المنصة", style = MaterialTheme.typography.headlineSmall)
                    Text(if (stats == null) "لم تتوفر الإحصائيات بعد" else "آخر لقطة من قاعدة البيانات", color = Color(0xFFD7E4FC))
                    metrics.take(8).chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label) -> MetricTile(label, stats?.value(key).orEmpty(), Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        item { Text("مراكز الإدارة", color = Color.White, style = MaterialTheme.typography.titleLarge) }
        items(sections.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (id, label) ->
                    Card(onClick = { onOpen(id) }, modifier = Modifier.weight(1f).heightIn(min = 86.dp).testTag("owner_section_"+id),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF19253A), contentColor = Color.White)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(when (id) { 1, 8 -> Icons.Default.Security; 2, 3, 7 -> Icons.Default.Campaign; else -> Icons.Default.AdminPanelSettings }, contentDescription = null, tint = Color(0xFF9DBEFF))
                            Text(label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF263752), contentColor = Color.White)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value.ifBlank { "—" }, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xFFD9E5F7))
        }
    }
}

@Composable internal fun OwnerMetricsPanel(stats: JsonObject?, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("مؤشرات فعلية من الخادم؛ — تعني عدم توفر القيمة.", color = Color.White) }
        items(metrics.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (key, label) -> MetricTile(label, stats?.value(key).orEmpty(), Modifier.weight(1f)) }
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
