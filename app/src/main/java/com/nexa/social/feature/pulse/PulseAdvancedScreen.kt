package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun JsonObject.value(k: String) =
    runCatching { get(k)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")

private fun JsonObject.list(k: String) =
    runCatching { getAsJsonArray(k).map { it.asJsonObject } }.getOrDefault(emptyList())

private fun params(vararg values: Pair<String, String>) =
    JsonObject().apply { values.forEach { (k, v) -> addProperty(k, v) } }

private fun emblemIcon(name: String) = when (name) {
    "star" -> Icons.Rounded.AutoAwesome
    "shield" -> Icons.Rounded.Shield
    "flame" -> Icons.Rounded.LocalFireDepartment
    else -> Icons.Rounded.MilitaryTech
}

private fun emblemLabel(name: String) = when (name) {
    "star" -> "نجمة"
    "shield" -> "درع"
    "flame" -> "شعلة"
    else -> "تاج"
}

@Composable
internal fun PulseAdvancedScreen(
    section: String,
    repo: SupabaseDailyPulseRepository?,
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    val colors = pulseColors()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Key all saveable state by section so switching screens never leaks drafts/selections.
    var selected by rememberSaveable(section) { mutableStateOf("") }
    var revision by remember(section) { mutableIntStateOf(0) }
    var loading by remember(section) { mutableStateOf(true) }
    var busy by remember(section) { mutableStateOf(false) }
    var error by remember(section) { mutableStateOf(false) }
    var message by remember(section) { mutableStateOf("") }
    var uid by remember(section) { mutableStateOf("") }
    var rows by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var other by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var third by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var flags by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    var owner by remember(section) { mutableStateOf<JsonObject?>(null) }
    var friends by remember(section) { mutableStateOf<List<PulseFriend>>(emptyList()) }
    var title by rememberSaveable(section) { mutableStateOf("") }
    var body by rememberSaveable(section) { mutableStateOf("") }
    var emblem by rememberSaveable(section) { mutableStateOf("crown") }
    var privateKingdom by rememberSaveable(section) { mutableStateOf(false) }
    var track by rememberSaveable(section) { mutableStateOf("") }
    var choice by rememberSaveable(section, selected) { mutableIntStateOf(-1) }
    var editing by rememberSaveable(section) { mutableStateOf(false) }
    var ownerTab by rememberSaveable(section) { mutableStateOf("reports") }
    var actionId by rememberSaveable(section) { mutableStateOf("") }
    var actionValue by rememberSaveable(section) { mutableStateOf("") }
    var confirmAction by rememberSaveable(section) { mutableStateOf("") }
    // Dedicated fields prevent overwriting drafts across streams, appeals, and catalog price dialogs.
    var streamUrlInput by rememberSaveable(section) { mutableStateOf("") }
    var appealDecisionInput by rememberSaveable(section) { mutableStateOf("") }
    var catalogPriceInput by rememberSaveable(section) { mutableStateOf("") }
    var eventKind by rememberSaveable(section) { mutableStateOf("custom") }
    var eventDelay by rememberSaveable(section) { mutableIntStateOf(0) }
    var eventDuration by rememberSaveable(section) { mutableIntStateOf(1440) }
    var upcoming by remember(section) { mutableStateOf<List<JsonObject>>(emptyList()) }
    val scope = rememberCoroutineScope()

    val back: () -> Unit = {
        if (selected.isNotBlank() || editing) {
            selected = ""
            editing = false
            body = ""
            title = ""
            choice = -1
        } else {
            onBack()
        }
    }
    BackHandler(onBack = back)

    LaunchedEffect(section, selected, revision, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            loading = true
            error = false
            val r = repo
            if (r == null) {
                error = true
                loading = false
                return@repeatOnLifecycle
            }
            uid = r.leagueUid().orEmpty()
            if (uid.isBlank()) {
                error = true
                loading = false
                return@repeatOnLifecycle
            }
            do {
                if (!busy) {
                    suspend fun read(name: String, id: String = ""): List<JsonObject> {
                        val result = r.pulseModuleRows(name, id)
                        if (result == null) error = true
                        return result.orEmpty()
                    }
                    flags = read("flags")
                    when (section) {
                        "kingdoms" -> {
                            rows = read("kingdoms")
                            other = read("kingdom_mine")
                            third = if (selected.isBlank()) read("kingdom_invites") else read("kingdom_members", selected)
                            friends = r.loadMutualFriends().orEmpty()
                        }
                        "academy" -> {
                            rows = read("academy")
                            other = read("academy_progress")
                        }
                        "justice" -> {
                            rows = read("appeals")
                            val history = r.cityRows("passport")
                            if (history == null) error = true
                            other = history.orEmpty()
                        }
                        "pulse_notices" -> {
                            rows = read("notices")
                            other = read("preferences")
                        }
                        "projects" -> {
                            rows = read("projects")
                            other = if (selected.isBlank()) emptyList() else read("parts", selected)
                        }
                        "pulse_admin" -> {
                            owner = runCatching { r.pulseModuleRpc("pulse_owner_data")?.asJsonObject }.getOrNull()
                            if (owner == null) {
                                error = true
                            } else {
                                rows = read("live_events")
                                other = read("live_streams")
                                upcoming = runCatching {
                                    r.pulseModuleRpc("pulse_owner_upcoming_events")?.asJsonArray?.map { it.asJsonObject }
                                }.getOrNull().orEmpty()
                            }
                        }
                    }
                    loading = false
                }
                if (section == "pulse_notices" || (section == "projects" && selected.isNotBlank())) {
                    delay(15_000)
                } else {
                    break
                }
            } while (true)
        }
    }

    fun run(action: suspend () -> Boolean, done: () -> Unit = {}) {
        if (busy || repo == null) return
        busy = true
        message = ""
        scope.launch {
            val ok = action()
            busy = false
            message = if (ok) "تم تنفيذ العملية" else "تعذر التنفيذ؛ تحقق من الشروط والاتصال."
            if (ok) {
                done()
                revision++
            }
        }
    }

    fun write(action: String, id: String = "", v: String = "", extra: String = "", done: () -> Unit = {}) {
        val r = repo ?: return
        run({ r.pulseModuleWrite(action, id, v, extra) }, done)
    }

    fun kingdom(action: String, id: String = "", user: String = "", done: () -> Unit = {}) {
        val r = repo ?: return
        val args = params("p_action" to action, "p_name" to title, "p_description" to body, "p_emblem" to emblem).apply {
            addProperty("p_private", privateKingdom)
            if (id.isNotBlank()) addProperty("p_id", id)
            if (user.isNotBlank()) addProperty("p_user", user)
        }
        run({ runCatching { r.pulseModuleRpc("pulse_kingdom_action", args)?.asBoolean == true }.getOrDefault(false) }, done)
    }

    fun admin(action: String, id: String, v: String = "", extra: String = "", done: () -> Unit = {}) {
        val r = repo ?: return
        run({
            runCatching {
                r.pulseModuleRpc("pulse_owner_action", params("p_action" to action, "p_id" to id, "p_value" to v, "p_extra" to extra))?.asBoolean == true
            }.getOrDefault(false)
        }, done)
    }

    val heading = when (section) {
        "kingdoms" -> "ممالك النبض"
        "academy" -> "أكاديمية النبض"
        "justice" -> "مركز العدالة"
        "pulse_notices" -> "إشعارات النبض"
        "projects" -> "مشاريع التعاون"
        else -> "إدارة نبض نيكسا"
    }
    val flagKey = if (section == "projects") "collab" else section
    val paused = flags.any { it.value("key") == flagKey && it.value("enabled") == "false" }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(
            title = heading,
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
            if (loading || busy) item(key = "adv_progress") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (error) item(key = "adv_error") {
                PulseSurfaceCard(accent = colors.danger) {
                    Text(
                        if (section == "pulse_admin") "اللوحة متاحة لمالك التطبيق فقط، أو تعذر الاتصال."
                        else "تعذر تحميل بعض البيانات.",
                        color = colors.danger
                    )
                    TextButton(onClick = { revision++ }) { Text("إعادة المحاولة") }
                }
            }
            if (message.isNotBlank()) item(key = "adv_msg") {
                Text(message, color = colors.primary, style = MaterialTheme.typography.bodyMedium)
            }
            if (paused) item(key = "adv_paused") {
                PulseStatusPill("هذه الميزة متوقفة مؤقتًا من الإدارة.", colors.gold)
            }

            when (section) {
                "kingdoms" -> {
                    val k = rows.firstOrNull { it.value("id") == selected }
                    if (selected.isBlank()) {
                        item(key = "k_header") {
                            PulseHeroCard(accent = colors.gold) {
                                Text("ممالك دائمة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("أنشئ فريقًا أو انضم إلى مملكة. الحد الأقصى 100 عضو للمملكة.", color = colors.onSurfaceMuted)
                                if (!editing) {
                                    PulsePrimaryButton(
                                        onClick = { title = ""; body = ""; editing = true },
                                        enabled = !paused && !busy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("إنشاء مملكة") }
                                }
                            }
                        }
                        if (editing) item(key = "k_create") {
                            PulseSurfaceCard {
                                OutlinedTextField(title, { title = it.take(60) }, label = { Text("اسم المملكة") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(body, { body = it.take(500) }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("crown", "star", "shield", "flame")) { e ->
                                        FilterChip(
                                            selected = emblem == e,
                                            onClick = { emblem = e },
                                            label = { Text(emblemLabel(e)) },
                                            leadingIcon = { Icon(emblemIcon(e), contentDescription = null) }
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("خاصة بالدعوة")
                                    Switch(checked = privateKingdom, onCheckedChange = { privateKingdom = it })
                                }
                                PulsePrimaryButton(
                                    onClick = { kingdom("create") { editing = false; title = ""; body = "" } },
                                    enabled = !paused && !busy && !error && title.trim().length >= 3,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("إنشاء") }
                            }
                        }
                        items(rows, key = { "k_${it.value("id")}" }) { row ->
                            val id = row.value("id")
                            val roleLabel = when {
                                other.any { it.value("kingdom_id") == id } -> "عضو"
                                third.any { it.value("kingdom_id") == id } -> "دعوة واردة"
                                row.value("private") == "true" -> "خاصة"
                                else -> "عامة"
                            }
                            PulseSurfaceCard(onClick = { selected = id; editing = false; body = ""; title = "" }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(emblemIcon(row.value("emblem")), contentDescription = null, tint = colors.gold)
                                    Text(row.value("name"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    PulseStatusPill(roleLabel, colors.primary)
                                }
                                Text(row.value("description"), color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (!loading && !error && rows.isEmpty()) item(key = "k_empty") {
                            Text("لا توجد ممالك متاحة بعد.", color = colors.onSurfaceMuted)
                        }
                    } else if (k != null) {
                        val leader = k.value("owner_id") == uid
                        val member = other.any { it.value("kingdom_id") == selected }
                        item(key = "k_detail") {
                            PulseHeroCard(accent = colors.gold) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(emblemIcon(k.value("emblem")), contentDescription = null, tint = colors.gold)
                                    Text(k.value("name"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(k.value("description"), color = colors.onSurfaceMuted)
                                PulseStatusPill(
                                    if (leader) "أنت قائد المملكة" else if (member) "أنت عضو" else "لست عضوًا",
                                    colors.primary
                                )
                                if (!member) {
                                    PulsePrimaryButton(
                                        onClick = { kingdom("join", selected) },
                                        enabled = !paused && !busy && !error,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("الانضمام / قبول الدعوة") }
                                }
                                if (!member && k.value("private") == "true") {
                                    TextButton(onClick = { kingdom("decline", selected) { selected = "" } }, enabled = !busy) {
                                        Text("رفض الدعوة")
                                    }
                                }
                                if (member && !leader) {
                                    TextButton(onClick = { confirmAction = "leave"; actionId = selected }, enabled = !busy) {
                                        Text("مغادرة المملكة", color = colors.danger)
                                    }
                                }
                                if (leader) {
                                    TextButton(onClick = {
                                        editing = !editing
                                        title = k.value("name")
                                        body = k.value("description")
                                        emblem = k.value("emblem")
                                        privateKingdom = k.value("private") == "true"
                                    }) { Text("تعديل المملكة") }
                                }
                                if (member) {
                                    TextButton(onClick = { onOpen("team") }) { Text("تحديات الفرق العامة") }
                                }
                            }
                        }
                        if (leader && editing) item(key = "k_edit") {
                            PulseSurfaceCard {
                                OutlinedTextField(title, { title = it.take(60) }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(body, { body = it.take(500) }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("crown", "star", "shield", "flame")) { e ->
                                        FilterChip(selected = emblem == e, onClick = { emblem = e }, label = { Text(emblemLabel(e)) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text("خاصة")
                                    Switch(privateKingdom, { privateKingdom = it })
                                }
                                PulsePrimaryButton(
                                    onClick = { kingdom("edit", selected) { editing = false } },
                                    enabled = !busy && title.trim().length >= 3,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("حفظ التعديلات") }
                            }
                        }
                        if (member) {
                            item(key = "k_members_title") { Text("الأعضاء (${third.size})", fontWeight = FontWeight.Bold) }
                            items(third, key = { "km_${it.value("user_id")}" }) { m ->
                                PulseSurfaceCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(m.value("display_name"), fontWeight = FontWeight.Bold)
                                            Text(if (m.value("role") == "leader") "قائد" else "عضو", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceMuted)
                                        }
                                        if (leader && m.value("user_id") != uid) {
                                            TextButton(onClick = { confirmAction = "remove"; actionId = m.value("user_id") }, enabled = !busy) {
                                                Text("إزالة", color = colors.danger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (leader) item(key = "k_invite") {
                            PulseSurfaceCard {
                                Text("دعوة الأصدقاء", fontWeight = FontWeight.Bold)
                                friends.filter { f -> third.none { it.value("user_id") == f.id } }.forEach { f ->
                                    TextButton(onClick = { kingdom("invite", selected, f.id) }, enabled = !paused && !busy) {
                                        Text(f.displayName)
                                    }
                                }
                            }
                        }
                    }
                }
                "academy" -> {
                    val lesson = rows.firstOrNull { it.value("id") == selected }
                    if (lesson == null) {
                        item(key = "ac_header") {
                            PulseHeroCard(accent = colors.secondary) {
                                Text("أكاديمية النبض", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("أكمل الدروس بالتدرج. يمكن إعادة محاولة الاختبار للتعلم.", color = colors.onSurfaceMuted)
                                Text("أكملت ${other.size} من ${rows.size} درسًا", style = MaterialTheme.typography.labelLarge)
                                if (rows.isNotEmpty()) {
                                    LinearProgressIndicator(
                                        progress = { other.size.toFloat() / rows.size },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        item(key = "ac_tracks") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("") + rows.map { it.value("track") }.distinct()) { name ->
                                    FilterChip(
                                        selected = track == name,
                                        onClick = { track = name },
                                        label = { Text(name.ifBlank { "الكل" }) }
                                    )
                                }
                            }
                        }
                        items(rows.filter { track.isBlank() || it.value("track") == track }, key = { "ac_${it.value("id")}" }) { l ->
                            val passed = other.any { it.value("lesson_id") == l.value("id") }
                            val locked = rows.any {
                                it.value("track") == l.value("track") &&
                                    (it.value("level").toIntOrNull() ?: 0) < (l.value("level").toIntOrNull() ?: 0) &&
                                    other.none { p -> p.value("lesson_id") == it.value("id") }
                            }
                            PulseSurfaceCard(
                                accent = if (passed) colors.success else null,
                                onClick = if (locked || paused) null else ({ selected = l.value("id"); choice = -1 })
                            ) {
                                Text(l.value("title"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("${l.value("track")} • المستوى ${l.value("level")}", color = colors.onSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                                PulseStatusPill(
                                    label = if (passed) "مكتمل" else if (locked) "أكمل المستوى السابق" else "ابدأ الدرس",
                                    color = if (passed) colors.success else if (locked) colors.onSurfaceMuted else colors.primary
                                )
                            }
                        }
                    } else item(key = "ac_lesson") {
                        PulseSurfaceCard(accent = colors.primary) {
                            Text(lesson.value("title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(lesson.value("lesson"), color = colors.onSurface)
                            Text(lesson.value("question"), fontWeight = FontWeight.Bold)
                            val choices = runCatching { lesson.getAsJsonArray("options").map { it.asString } }.getOrDefault(emptyList())
                            choices.forEachIndexed { i, label ->
                                OutlinedButton(onClick = { choice = i }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                    Text((if (choice == i) "✓  " else "") + label)
                                }
                            }
                            val r = repo
                            PulsePrimaryButton(
                                onClick = {
                                    if (r != null && !busy) {
                                        busy = true
                                        scope.launch {
                                            val result = runCatching {
                                                r.pulseModuleRpc(
                                                    "pulse_academy_answer",
                                                    params("p_lesson" to selected).apply { addProperty("p_choice", choice) }
                                                )?.asJsonObject?.get("correct")?.asBoolean
                                            }.getOrNull()
                                            busy = false
                                            message = when (result) {
                                                true -> "إجابة صحيحة؛ تم حفظ تقدمك."
                                                false -> "إجابة غير صحيحة، حاول مجددًا."
                                                null -> "تعذر التحقق من الإجابة."
                                            }
                                            if (result == true) revision++
                                        }
                                    }
                                },
                                enabled = choice >= 0 && !paused && !busy && !error,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("تأكيد الإجابة") }
                        }
                    }
                }
                "justice" -> {
                    item(key = "ju_form") {
                        PulseHeroCard(accent = colors.gold) {
                            Text("مراجعة عادلة للنتائج", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("يمكن للمشاركين تقديم اعتراض واحد خلال 14 يومًا من انتهاء المنافسة. القرار يراجعه المالك.", color = colors.onSurfaceMuted)
                            val eligible = other.filter { r ->
                                val e = runCatching { r.getAsJsonObject("pulse_league_events") }.getOrNull()
                                val end = runCatching { Instant.parse(e?.value("ends_at")) }.getOrNull()
                                end != null && end <= Instant.now() && end > Instant.now().minusSeconds(14 * 86_400) &&
                                    rows.none { it.value("event_id") == r.value("event_id") }
                            }
                            eligible.forEach { r ->
                                FilterChip(
                                    selected = selected == r.value("event_id"),
                                    onClick = { selected = r.value("event_id") },
                                    label = { Text(runCatching { r.getAsJsonObject("pulse_league_events").value("title") }.getOrDefault("منافسة")) }
                                )
                            }
                            if (eligible.isEmpty()) Text("لا توجد منافسات مؤهلة للاعتراض حاليًا.", color = colors.onSurfaceMuted)
                            OutlinedTextField(body, { body = it.take(500) }, label = { Text("سبب الاعتراض") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                            PulsePrimaryButton(
                                onClick = { write("appeal", selected, body) { selected = ""; body = "" } },
                                enabled = selected.isNotBlank() && body.trim().length >= 10 && !busy && !error,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("إرسال الاعتراض") }
                        }
                    }
                    items(rows, key = { "ju_${it.value("id")}" }) { a ->
                        PulseSurfaceCard {
                            Text(a.value("reason"))
                            PulseStatusPill(
                                label = when (a.value("status")) {
                                    "accepted" -> "مقبول"
                                    "rejected" -> "مرفوض"
                                    else -> "قيد المراجعة"
                                },
                                color = when (a.value("status")) {
                                    "accepted" -> colors.success
                                    "rejected" -> colors.danger
                                    else -> colors.gold
                                }
                            )
                            if (a.value("decision").isNotBlank()) Text(a.value("decision"), color = colors.onSurfaceMuted)
                        }
                    }
                }
                "pulse_notices" -> {
                    item(key = "nt_prefs") {
                        PulseSurfaceCard {
                            Text("تفضيلات التنبيهات داخل التطبيق", fontWeight = FontWeight.Bold)
                            listOf(
                                "reminders" to "مواعيد الفعاليات",
                                "invites" to "الدعوات",
                                "gifts" to "الهدايا",
                                "results" to "النتائج والاعتراضات"
                            ).forEach { (key, label) ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(label)
                                    Switch(
                                        checked = other.firstOrNull()?.value(key) != "false",
                                        onCheckedChange = { write("preference", key, it.toString()) },
                                        enabled = !busy && !error
                                    )
                                }
                            }
                        }
                    }
                    items(rows, key = { "nt_${it.value("id")}" }) { n ->
                        val unread = n.value("read_at").isBlank()
                        PulseSurfaceCard(accent = if (unread) colors.primary else null) {
                            Text(n.value("title"), fontWeight = FontWeight.Bold)
                            Text(n.value("body"), color = colors.onSurfaceMuted)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(n.value("created_at").take(10), color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = { write("notice_read", n.value("id")) { onOpen(n.value("route")) } }, enabled = !busy) {
                                    Text("فتح")
                                }
                            }
                        }
                    }
                    if (!loading && !error && rows.isEmpty()) item(key = "nt_empty") {
                        Text("لا توجد إشعارات جديدة.", color = colors.onSurfaceMuted)
                    }
                    item(key = "nt_global") {
                        TextButton(onClick = { onOpen("global_notifications") }) { Text("إشعارات نيكسا العامة") }
                    }
                }
                "projects" -> {
                    val project = rows.firstOrNull { it.value("id") == selected }
                    if (project == null) {
                        item(key = "pr_create") {
                            PulseHeroCard(accent = colors.primary) {
                                Text("مشاريع وقصص مشتركة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("أضف مساهمات متتابعة في مشروع عام.", color = colors.onSurfaceMuted)
                                OutlinedTextField(title, { title = it.take(100) }, label = { Text("اسم المشروع") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(body, { body = it.take(500) }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                                PulsePrimaryButton(
                                    onClick = { write("project", v = title, extra = body) { title = ""; body = "" } },
                                    enabled = !paused && !busy && !error && title.trim().length >= 3 && body.trim().length >= 3,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("إنشاء مشروع") }
                                TextButton(onClick = { onOpen("collab") }) { Text("تحديات التعاون") }
                            }
                        }
                        items(rows, key = { "pr_${it.value("id")}" }) { p ->
                            PulseSurfaceCard(onClick = { selected = p.value("id"); body = "" }) {
                                Text(p.value("title"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(p.value("description"), color = colors.onSurfaceMuted)
                                PulseStatusPill(
                                    if (p.value("closed") == "true") "مغلق" else "مفتوح للمساهمات",
                                    if (p.value("closed") == "true") colors.onSurfaceMuted else colors.success
                                )
                            }
                        }
                    } else {
                        item(key = "pr_detail") {
                            PulseHeroCard(accent = colors.primary) {
                                Text(project.value("title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(project.value("description"), color = colors.onSurfaceMuted)
                                if (project.value("owner_id") == uid && project.value("closed") != "true") {
                                    TextButton(onClick = { confirmAction = "close"; actionId = selected }) {
                                        Text("إغلاق المشروع", color = colors.danger)
                                    }
                                }
                            }
                        }
                        items(other, key = { "part_${it.value("id")}" }) { part ->
                            PulseSurfaceCard {
                                Text(part.value("display_name"), fontWeight = FontWeight.Bold)
                                Text(part.value("body"))
                                Text(part.value("created_at").take(10), color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (project.value("closed") != "true") item(key = "pr_add_part") {
                            PulseSurfaceCard {
                                OutlinedTextField(body, { body = it.take(1000) }, label = { Text("أضف مساهمتك") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                                PulsePrimaryButton(
                                    onClick = { write("part", selected, body) { body = "" } },
                                    enabled = !paused && !busy && !error && body.trim().length >= 3,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("إضافة مساهمة") }
                            }
                        }
                    }
                }
                "pulse_admin" -> {
                    val data = owner
                    if (data != null) {
                        item(key = "adm_header") {
                            PulseHeroCard(accent = colors.gold) {
                                Text("لوحة المالك", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "المنافسات: ${data.value("events")} • المشاركات: ${data.value("entries")} • الممالك: ${data.value("kingdoms")} • الطلاب: ${data.value("students")}",
                                    color = colors.onSurfaceMuted
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(
                                        listOf(
                                            "reports" to "البلاغات",
                                            "appeals" to "الاعتراضات",
                                            "catalog" to "المتجر",
                                            "flags" to "الميزات",
                                            "events" to "الفعاليات",
                                            "streams" to "البث",
                                            "audit" to "السجل"
                                        )
                                    ) { (key, label) ->
                                        FilterChip(selected = ownerTab == key, onClick = { ownerTab = key }, label = { Text(label) })
                                    }
                                }
                            }
                        }
                        when (ownerTab) {
                            "reports" -> items(data.list("reports"), key = { "rep_${it.value("post_id")}_${it.value("reporter_id")}" }) { r ->
                                PulseSurfaceCard {
                                    Text(r.value("body"))
                                    Text("البلاغ: ${r.value("reason")}", color = colors.onSurfaceMuted)
                                    PulseStatusPill(r.value("status"), colors.gold)
                                    if (r.value("status") == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { confirmAction = "hide_anon"; actionId = r.value("post_id") }) {
                                                Text("إخفاء المنشور", color = colors.danger)
                                            }
                                            TextButton(onClick = { admin("dismiss_anon", r.value("post_id"), r.value("reporter_id")) }, enabled = !busy) {
                                                Text("رفض البلاغ")
                                            }
                                        }
                                    }
                                }
                            }
                            "appeals" -> items(data.list("appeals"), key = { "app_${it.value("id")}" }) { a ->
                                PulseSurfaceCard {
                                    Text(a.value("reason"))
                                    PulseStatusPill(a.value("status"), colors.gold)
                                    if (a.value("status") == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = {
                                                confirmAction = "resolve_appeal"
                                                actionId = a.value("id")
                                                actionValue = "accepted"
                                                appealDecisionInput = ""
                                            }) { Text("قبول", color = colors.success) }
                                            TextButton(onClick = {
                                                confirmAction = "resolve_appeal"
                                                actionId = a.value("id")
                                                actionValue = "rejected"
                                                appealDecisionInput = ""
                                            }) { Text("رفض", color = colors.danger) }
                                        }
                                    }
                                }
                            }
                            "catalog" -> items(data.list("catalog"), key = { "cat_${it.value("id")}" }) { c ->
                                PulseSurfaceCard {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(c.value("title"), fontWeight = FontWeight.Bold)
                                            Text("${c.value("price")} عملة", color = colors.gold)
                                        }
                                        Switch(
                                            checked = c.value("active") == "true",
                                            onCheckedChange = { admin("catalog_toggle", c.value("id"), it.toString()) },
                                            enabled = !busy
                                        )
                                    }
                                    TextButton(onClick = {
                                        confirmAction = "catalog_price"
                                        actionId = c.value("id")
                                        catalogPriceInput = c.value("price")
                                    }) { Text("تعديل السعر") }
                                }
                            }
                            "flags" -> items(data.list("flags"), key = { "flg_${it.value("key")}" }) { f ->
                                PulseSurfaceCard {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(f.value("key"), fontWeight = FontWeight.SemiBold)
                                        Switch(
                                            checked = f.value("enabled") == "true",
                                            onCheckedChange = { admin("feature", f.value("key"), it.toString()) },
                                            enabled = !busy
                                        )
                                    }
                                }
                            }
                            "events" -> {
                                item(key = "adm_ev_form") {
                                    PulseSurfaceCard {
                                        Text("جدولة منافسة رسمية", fontWeight = FontWeight.Bold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(
                                                listOf(
                                                    "custom" to "عام", "world" to "عوالم", "team" to "فرق",
                                                    "creative" to "إبداع", "live" to "تفاعلي", "lightning" to "برق",
                                                    "talent" to "مواهب", "opinion" to "رأي", "country" to "دول",
                                                    "collab" to "تعاون", "charity" to "مبادرة"
                                                )
                                            ) { (key, label) ->
                                                FilterChip(
                                                    selected = eventKind == key,
                                                    onClick = { eventKind = key; eventDuration = if (key == "lightning") 15 else 1440 },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                        OutlinedTextField(title, { title = it.take(100) }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(body, { body = it.take(500) }, label = { Text("الوصف") }, modifier = Modifier.fillMaxWidth())
                                        Text("وقت بدء المنافسة", style = MaterialTheme.typography.labelLarge)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            items(listOf(0 to "الآن", 15 to "بعد 15 دقيقة", 60 to "بعد ساعة", 1440 to "غدًا", 10080 to "بعد أسبوع")) { (value, label) ->
                                                FilterChip(selected = eventDelay == value, onClick = { eventDelay = value }, label = { Text(label) })
                                            }
                                        }
                                        Text("مدة المنافسة", style = MaterialTheme.typography.labelLarge)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            items(
                                                if (eventKind == "lightning") listOf(5 to "5 دقائق", 15 to "15 دقيقة", 30 to "30 دقيقة")
                                                else listOf(60 to "ساعة", 1440 to "يوم", 10080 to "أسبوع", 43200 to "30 يومًا")
                                            ) { (value, label) ->
                                                FilterChip(selected = eventDuration == value, onClick = { eventDuration = value }, label = { Text(label) })
                                            }
                                        }
                                        PulsePrimaryButton(
                                            onClick = {
                                                val r = repo
                                                if (r != null) {
                                                    run({
                                                        runCatching {
                                                            r.pulseModuleRpc(
                                                                "pulse_owner_schedule_event",
                                                                params("p_kind" to eventKind, "p_title" to title.trim(), "p_description" to body.trim()).apply {
                                                                    addProperty("p_delay_minutes", eventDelay)
                                                                    addProperty("p_duration_minutes", eventDuration)
                                                                }
                                                            )?.asBoolean == true
                                                        }.getOrDefault(false)
                                                    }) { title = ""; body = "" }
                                                }
                                            },
                                            enabled = !busy && title.trim().length >= 3 && body.trim().length >= 3,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(if (eventDelay == 0) "نشر الفعالية" else "جدولة الفعالية") }
                                    }
                                }
                                item(key = "adm_ev_list_title") { Text("الفعاليات الحالية والقادمة", fontWeight = FontWeight.Bold) }
                                if (upcoming.isEmpty()) item(key = "adm_ev_empty") {
                                    Text("لا توجد فعاليات مجدولة متاحة", color = colors.onSurfaceMuted)
                                }
                                items(upcoming, key = { "upc_${it.value("id")}" }) { e ->
                                    PulseSurfaceCard {
                                        Text(e.value("title"), fontWeight = FontWeight.Bold)
                                        Text("النوع: ${challengeKind(e.value("kind"))}", color = colors.onSurfaceMuted)
                                        val start = runCatching { Instant.parse(e.value("starts_at")) }.getOrNull()
                                        val end = runCatching { Instant.parse(e.value("ends_at")) }.getOrNull()
                                        val format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                                        PulseStatusPill(if (start?.isAfter(Instant.now()) == true) "مجدولة" else "نشطة", colors.primary)
                                        Text("البدء: ${start?.let { format.format(it) } ?: e.value("starts_at")}", style = MaterialTheme.typography.bodySmall)
                                        Text("الانتهاء: ${end?.let { format.format(it) } ?: e.value("ends_at")}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            "streams" -> {
                                item(key = "adm_str_info") {
                                    PulseSurfaceCard {
                                        Text("مصدر بث خارجي HLS", fontWeight = FontWeight.Bold)
                                        Text("أدخل رابط مشاهدة HTTPS ينتهي بامتداد m3u8 من مزود بث موثوق. لا تدخل مفاتيح النشر أو كلمات المرور.", color = colors.onSurfaceMuted)
                                    }
                                }
                                items(rows, key = { "str_${it.value("id")}" }) { e ->
                                    val stream = other.firstOrNull { it.value("event_id") == e.value("id") }
                                    PulseSurfaceCard {
                                        Text(e.value("title"), fontWeight = FontWeight.Bold)
                                        PulseStatusPill(
                                            if (stream?.value("enabled") == "true") "مصدر مفعّل" else "لا يوجد مصدر مفعّل",
                                            if (stream?.value("enabled") == "true") colors.success else colors.onSurfaceMuted
                                        )
                                        if (actionId == e.value("id")) {
                                            OutlinedTextField(
                                                value = streamUrlInput,
                                                onValueChange = { streamUrlInput = it.take(1000) },
                                                label = { Text("رابط HLS للمشاهدة") },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            TextButton(
                                                onClick = {
                                                    val r = repo
                                                    if (r != null) {
                                                        run({
                                                            runCatching {
                                                                r.pulseModuleRpc(
                                                                    "pulse_set_live_stream",
                                                                    params("p_event" to e.value("id"), "p_url" to streamUrlInput.trim()).apply {
                                                                        addProperty("p_enabled", true)
                                                                    }
                                                                )?.asBoolean == true
                                                            }.getOrDefault(false)
                                                        }) { streamUrlInput = ""; actionId = "" }
                                                    }
                                                },
                                                enabled = !busy && streamUrlInput.startsWith("https://") && streamUrlInput.contains(".m3u8")
                                            ) { Text("حفظ المصدر") }
                                        } else {
                                            TextButton(onClick = {
                                                actionId = e.value("id")
                                                streamUrlInput = stream?.value("stream_url").orEmpty()
                                            }) { Text("ضبط المصدر") }
                                        }
                                        if (stream?.value("enabled") == "true") {
                                            TextButton(onClick = {
                                                val r = repo
                                                if (r != null) {
                                                    run({
                                                        runCatching {
                                                            r.pulseModuleRpc(
                                                                "pulse_set_live_stream",
                                                                params("p_event" to e.value("id")).apply { addProperty("p_enabled", false) }
                                                            )?.asBoolean == true
                                                        }.getOrDefault(false)
                                                    })
                                                }
                                            }, enabled = !busy) { Text("إيقاف المشاهدة", color = colors.danger) }
                                        }
                                    }
                                }
                            }
                            "audit" -> items(data.list("audit"), key = { "aud_${it.value("action")}_${it.value("created_at")}" }) { a ->
                                PulseSurfaceCard {
                                    Text(a.value("action"), fontWeight = FontWeight.Bold)
                                    Text(a.value("created_at"), color = colors.onSurfaceMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmAction.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { confirmAction = "" },
            title = { Text("تأكيد العملية") },
            text = {
                when (confirmAction) {
                    "resolve_appeal" -> OutlinedTextField(
                        value = appealDecisionInput,
                        onValueChange = { appealDecisionInput = it.take(500) },
                        label = { Text("قرار المراجعة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    "catalog_price" -> OutlinedTextField(
                        value = catalogPriceInput,
                        onValueChange = { catalogPriceInput = it.filter(Char::isDigit).take(6) },
                        label = { Text("السعر الجديد") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    else -> Text("هل تريد متابعة هذه العملية؟")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = confirmAction
                        confirmAction = ""
                        when (action) {
                            "leave" -> kingdom("leave", actionId) { selected = "" }
                            "remove" -> kingdom("remove", selected, actionId)
                            "close" -> write("close", actionId)
                            "resolve_appeal" -> admin(action, actionId, actionValue, appealDecisionInput) { appealDecisionInput = "" }
                            "catalog_price" -> admin(action, actionId, catalogPriceInput) { catalogPriceInput = "" }
                            "hide_anon" -> admin(action, actionId)
                        }
                    },
                    enabled = !busy &&
                        (confirmAction != "resolve_appeal" || appealDecisionInput.trim().length >= 5) &&
                        (confirmAction != "catalog_price" || (catalogPriceInput.toIntOrNull() ?: 0) in 1..10_000)
                ) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = "" }) { Text("إلغاء") }
            }
        )
    }
}
