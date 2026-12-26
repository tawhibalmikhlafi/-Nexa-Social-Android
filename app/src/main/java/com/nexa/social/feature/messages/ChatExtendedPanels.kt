package com.nexa.social.feature.messages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.gson.*
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.domain.model.Conversation
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.nexaGradient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime

internal typealias ChatExtension = suspend (String, JsonObject) -> JsonElement?
private fun args(vararg pairs: Pair<String, String>) = JsonObject().apply { pairs.forEach { addProperty(it.first, it.second) } }
private fun JsonObject.str(k: String) = runCatching { get(k)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonElement?.rows(): List<JsonObject>? = runCatching { this?.asJsonArray?.map { it.asJsonObject } }.getOrNull()
private fun JsonElement?.ok() = this != null && !isJsonNull && (!isJsonPrimitive || !asJsonPrimitive.isBoolean || asBoolean)

private fun parseRoomTime(raw: String): String {
    if (raw.isBlank()) return ""
    val millis = runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
        ?: return ""
    return TimeUtils.relativeFromNow(millis)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChatExtrasPanel(conversation:String,call:ChatExtension,onDismiss:()->Unit){
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var mode by remember{mutableStateOf("TEMP")}
    var body by remember{mutableStateOf("")}
    var choices by remember{mutableStateOf(listOf("",""))}
    var ttl by remember{mutableStateOf(3600)}
    var now by remember{mutableStateOf(Instant.now())}
    suspend fun refresh(){val r=call("extras",args("conversation" to conversation)).rows();rows=r.orEmpty();error=if(r==null)"تعذر الاتصال؛ لا تُعرض الرسائل المؤقتة دون اتصال" else ""}
    LaunchedEffect(conversation){while(true){if(!busy)refresh();delay(3000)}}
    LaunchedEffect(Unit){while(true){now=Instant.now();delay(1000)}}
    fun action(op:String,a:JsonObject){if(busy)return;busy=true;scope.launch{try{if(call(op,a).ok()){if(op in listOf("temp","poll")){body="";choices=listOf("","")};refresh()}else error="تعذر تنفيذ العملية"}finally{busy=false}}}
    ModalBottomSheet(onDismissRequest=onDismiss){
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=640.dp).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)){
            item{Text("استطلاعات ورسائل مؤقتة",style=MaterialTheme.typography.titleLarge);Text("قسم مباشر مشترك بين طرفي المحادثة. لا تُحفظ الرسائل المؤقتة للتصفح دون اتصال، وقد يستطيع الطرف الآخر نسخها.",style=MaterialTheme.typography.bodySmall)}
            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=mode=="TEMP",onClick={mode="TEMP"},label={Text("رسالة مؤقتة")});FilterChip(selected=mode=="POLL",onClick={mode="POLL"},label={Text("استطلاع")})}}
            item{OutlinedTextField(body,{body=it.take(if(mode=="POLL")240 else 8000)},Modifier.fillMaxWidth(),label={Text(if(mode=="POLL")"السؤال" else "نص الرسالة")},maxLines=3)}
            if(mode=="TEMP")item{Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf(60 to "دقيقة",3600 to "ساعة",86400 to "يوم",604800 to "أسبوع").forEach{(v,l)->FilterChip(selected=ttl==v,onClick={ttl=v},label={Text(l)})}}}
            else {
                itemsIndexed(choices){i,_->OutlinedTextField(choices[i],{v->choices=choices.mapIndexed{j,s->if(i==j)v.take(100) else s}},Modifier.fillMaxWidth(),label={Text("خيار "+(i+1))})}
                item{TextButton(enabled=choices.size<6,onClick={choices=choices+""}){Text("إضافة خيار")}}
            }
            item{Button(enabled=!busy&&body.isNotBlank()&&(mode=="TEMP"||choices.all{it.isNotBlank()}),onClick={val a=args("conversation" to conversation,"body" to body);if(mode=="TEMP")a.addProperty("ttl",ttl)else a.add("options",JsonArray().apply{choices.forEach{add(it.trim())}});action(if(mode=="TEMP")"temp" else "poll",a)},modifier=Modifier.fillMaxWidth()){Text("إرسال")};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}
            items(rows.filter{it.str("expires_at").isBlank()||runCatching{Instant.parse(it.str("expires_at")).isAfter(now)}.getOrDefault(false)},key={it.str("id")}){r->
                Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(if(r.str("kind")=="TEMP")"رسالة مؤقتة" else "استطلاع",color=MaterialTheme.colorScheme.primary);Text(r.str("body"))
                    if(r.str("kind")=="TEMP")Text("تنتهي: "+r.str("expires_at"),style=MaterialTheme.typography.labelSmall)
                    else r.getAsJsonArray("options")?.forEachIndexed{i,o->val n=r.getAsJsonObject("counts")?.str(i.toString()).orEmpty().ifBlank{"0"};OutlinedButton(enabled=!busy,onClick={action("vote",args("conversation" to conversation,"id" to r.str("id")).apply{addProperty("choice",i)})},modifier=Modifier.fillMaxWidth()){Text((if(r.str("my_vote")==i.toString())"✓ " else "")+o.asString+"  · "+n)}}
                    if(r.str("mine")=="true")TextButton(enabled=!busy,onClick={action("extra_delete",args("conversation" to conversation,"id" to r.str("id")))}){Text("حذف",color=MaterialTheme.colorScheme.error)}
                }}
            }
        }
    }
}

/**
 * Full-screen Facebook Messenger-grade Group Chats directory & live conversation screen.
 */
@Composable
internal fun ChatRoomsPanel(
    call: ChatExtension,
    contacts: List<Conversation>,
    onDismiss: () -> Unit,
    initialRoom: JsonObject? = null,
    startCreating: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var messages by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var members by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var selected by remember(initialRoom) { mutableStateOf<JsonObject?>(initialRoom?.takeIf { it.str("status") == "ACTIVE" }) }
    var input by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var contactSearch by remember { mutableStateOf("") }
    var creatingRoom by remember(startCreating) { mutableStateOf(startCreating) }
    var showRoomInfo by remember { mutableStateOf(false) }
    var inviteIds by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val listState = rememberLazyListState()

    suspend fun refresh() {
        val room = selected
        if (room == null) {
            val r = call("rooms", JsonObject()).rows()
            rooms = r.orEmpty()
            error = if (r == null) "تعذر تحميل الدردشات الجماعية" else ""
        } else {
            val a = args("room" to room.str("id"))
            val r = call("room_read", a).rows()
            messages = r.orEmpty()
            members = call("room_members", a).rows().orEmpty()
            error = if (r == null) "تعذر تحميل الرسائل" else ""
        }
    }

    LaunchedEffect(selected?.str("id")) {
        messages = emptyList()
        members = emptyList()
        showRoomInfo = false
        while (true) {
            if (!busy) refresh()
            delay(4000)
        }
    }

    LaunchedEffect(messages.size, selected?.str("id")) {
        if (selected != null && messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    fun action(op: String, a: JsonObject, after: () -> Unit = {}) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                if (call(op, a).ok()) {
                    after()
                    refresh()
                } else {
                    error = "تعذر تنفيذ العملية"
                }
            } finally {
                busy = false
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (showRoomInfo) showRoomInfo = false
            else if (selected != null && initialRoom == null) {
                selected = null
                input = ""
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val colors = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                color = colors.background
            ) {
                val activeRoom = selected
                if (activeRoom == null) {
                    // Messenger-style Groups Directory & Creation View
                    Column(Modifier.fillMaxSize()) {
                        Surface(color = colors.surface, shadowElevation = 1.dp) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = {
                                        if (creatingRoom && !startCreating) creatingRoom = false
                                        else onDismiss()
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = colors.onSurface)
                                    }
                                    Text(
                                        text = if (creatingRoom) "مجموعة جديدة" else "الدردشات الجماعية",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!creatingRoom) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.primary.copy(alpha = 0.14f))
                                                .clickable(enabled = !busy) { creatingRoom = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.GroupAdd, contentDescription = "مجموعة جديدة", tint = colors.primary, modifier = Modifier.size(21.dp))
                                        }
                                        Spacer(Modifier.width(8.dp))
                                    }
                                }
                                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.4f))
                            }
                        }

                        if (error.isNotBlank()) {
                            Surface(
                                color = colors.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                            }
                        }

                        if (creatingRoom) {
                            val filteredContacts = remember(contacts, contactSearch) {
                                contacts.distinctBy { it.participant.id }.filter {
                                    contactSearch.isBlank() ||
                                        it.participant.displayName.contains(contactSearch, true) ||
                                        it.participant.username.contains(contactSearch, true)
                                }
                            }
                            Column(Modifier.fillMaxSize()) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = title,
                                        onValueChange = { title = it.take(80) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        singleLine = true,
                                        placeholder = { Text("اسم المجموعة (مثال: أصدقاء الجامعة)") },
                                        leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, tint = colors.primary) },
                                        enabled = !busy
                                    )
                                    OutlinedTextField(
                                        value = contactSearch,
                                        onValueChange = { contactSearch = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(50),
                                        singleLine = true,
                                        placeholder = { Text("ابحث عن أصدقاء لدعوتهم…") },
                                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                                            focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                                            unfocusedBorderColor = Color.Transparent,
                                            focusedBorderColor = colors.primary.copy(alpha = 0.45f)
                                        )
                                    )
                                    Text(
                                        text = if (inviteIds.isEmpty()) "اختر أعضاء من محادثاتك الحالية" else "المحددون للدعوة: ${inviteIds.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LazyColumn(Modifier.weight(1f)) {
                                    items(filteredContacts, key = { "invite:" + it.participant.id }) { contact ->
                                        val id = contact.participant.id
                                        val checked = id in inviteIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !busy && (checked || inviteIds.size < 49)) {
                                                    inviteIds = if (checked) inviteIds - id else inviteIds + id
                                                }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            NexaAvatar(
                                                displayName = contact.participant.displayName,
                                                avatarUri = contact.participant.avatarUri,
                                                size = 44.dp
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(contact.participant.displayName, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("@${contact.participant.username}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                                            }
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = null,
                                                enabled = !busy && (checked || inviteIds.size < 49)
                                            )
                                        }
                                        HorizontalDivider(Modifier.padding(start = 72.dp, end = 16.dp), color = colors.outlineVariant.copy(alpha = 0.3f))
                                    }
                                }
                                Surface(color = colors.surface, shadowElevation = 4.dp) {
                                    Button(
                                        enabled = !busy && title.isNotBlank(),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth().padding(16.dp).height(50.dp),
                                        onClick = {
                                            busy = true
                                            scope.launch {
                                                try {
                                                    val created = call("room_create", args("body" to title.trim()))
                                                    val id = runCatching { created?.asString }.getOrNull()
                                                    if (id.isNullOrBlank() || id == "false") {
                                                        error = "تعذر إنشاء المجموعة"
                                                        return@launch
                                                    }
                                                    var failed = 0
                                                    inviteIds.forEach { peer ->
                                                        if (!call("room_invite", args("room" to id, "user" to peer)).ok()) failed++
                                                    }
                                                    selected = JsonObject().apply {
                                                        addProperty("id", id)
                                                        addProperty("title", title.trim())
                                                        addProperty("status", "ACTIVE")
                                                        addProperty("owner", true)
                                                    }
                                                    title = ""
                                                    inviteIds = emptySet()
                                                    creatingRoom = false
                                                    refresh()
                                                    if (failed > 0) error = "تم إنشاء المجموعة؛ تعذر إرسال $failed دعوة"
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (inviteIds.isEmpty()) "إنشاء المجموعة" else "إنشاء ودعوة (${inviteIds.size})",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            if (rooms.isEmpty() && !busy) {
                                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(
                                            Modifier.size(72.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Groups, contentDescription = null, tint = colors.primary, modifier = Modifier.size(36.dp))
                                        }
                                        Text("لا توجد دردشات جماعية بعد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("أنشئ مجموعة واجمع أصدقاءك في مكان واحد.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                        Button(onClick = { creatingRoom = true }, shape = RoundedCornerShape(50)) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("إنشاء مجموعة")
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
                                    items(rooms, key = { it.str("id") }) { r ->
                                        val isInvited = r.str("status") == "INVITED"
                                        val roomTitle = r.str("title").ifBlank { "مجموعة" }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !isInvited) { selected = r }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(CircleShape)
                                                    .background(nexaGradient(roomTitle.hashCode().toLong())),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                            }
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(roomTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    text = if (isInvited) "دعوة للانضمام إلى المجموعة" else r.str("last_message").ifBlank { "اضغط لفتح الدردشة" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isInvited) colors.primary else colors.onSurfaceVariant,
                                                    fontWeight = if (isInvited) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isInvited) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Button(
                                                        enabled = !busy,
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(50),
                                                        modifier = Modifier.height(34.dp),
                                                        onClick = { action("room_accept", args("room" to r.str("id"))) }
                                                    ) {
                                                        Text("قبول", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    }
                                                    OutlinedButton(
                                                        enabled = !busy,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(50),
                                                        modifier = Modifier.height(34.dp),
                                                        onClick = { action("room_leave", args("room" to r.str("id"))) }
                                                    ) {
                                                        Text("رفض", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                            } else {
                                                val timeLabel = parseRoomTime(r.str("last_at"))
                                                if (timeLabel.isNotBlank()) {
                                                    Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                                }
                                            }
                                        }
                                        HorizontalDivider(Modifier.padding(start = 82.dp, end = 16.dp), color = colors.outlineVariant.copy(alpha = 0.35f))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // FULL-SCREEN MESSENGER GROUP CHAT VIEW
                    val roomTitle = activeRoom.str("title").ifBlank { "مجموعة" }
                    val activeCount = members.count { it.str("status") != "INVITED" }
                    val invitedCount = members.count { it.str("status") == "INVITED" }
                    val isOwner = activeRoom.str("owner") == "true"

                    val memberSubtitle = buildString {
                        if (activeCount > 0) append("$activeCount أعضاء")
                        if (invitedCount > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("$invitedCount دعوة معلّقة")
                        }
                        if (isEmpty()) append("دردشة جماعية")
                    }

                    val outgoingGradient = Brush.linearGradient(
                        listOf(Color(0xFF5B6AF0), Color(0xFF8B5CF6))
                    )

                    Column(Modifier.fillMaxSize()) {
                        // Messenger Top App Bar
                        Surface(color = colors.surface, shadowElevation = 1.dp) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(onClick = {
                                        if (initialRoom != null) onDismiss()
                                        else {
                                            selected = null
                                            input = ""
                                        }
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = colors.onSurface)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showRoomInfo = true }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(nexaGradient(roomTitle.hashCode().toLong())),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = roomTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = memberSubtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceVariant.copy(alpha = 0.7f))
                                            .clickable { showRoomInfo = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (isOwner) Icons.Filled.GroupAdd else Icons.Filled.Info,
                                            contentDescription = "تفاصيل المجموعة والأعضاء",
                                            tint = colors.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.35f))
                            }
                        }

                        if (error.isNotBlank()) {
                            Surface(
                                color = colors.errorContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }

                        // Messenger Chat Messages List
                        if (messages.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(nexaGradient(roomTitle.hashCode().toLong())),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                                    }
                                    Text(roomTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("ابدأ المحادثة مع أعضاء المجموعة!", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                itemsIndexed(messages, key = { _, m -> m.str("id") }) { index, m ->
                                    val mine = m.str("mine") == "true"
                                    val senderName = m.str("name").ifBlank { "عضو" }
                                    val prev = messages.getOrNull(index - 1)
                                    val next = messages.getOrNull(index + 1)
                                    val sameAsPrev = prev != null && (prev.str("mine") == "true") == mine && (mine || prev.str("name") == m.str("name"))
                                    val sameAsNext = next != null && (next.str("mine") == "true") == mine && (mine || next.str("name") == m.str("name"))
                                    val body = m.str("body")
                                    val timeLabel = parseRoomTime(m.str("created_at"))
                                    val bubbleShape = RoundedCornerShape(
                                        topStart = if (!mine && sameAsPrev) 8.dp else 20.dp,
                                        topEnd = if (mine && sameAsPrev) 8.dp else 20.dp,
                                        bottomStart = if (!mine && sameAsNext) 8.dp else if (!mine) 6.dp else 20.dp,
                                        bottomEnd = if (mine && sameAsNext) 8.dp else if (mine) 6.dp else 20.dp
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = if (!sameAsPrev) 10.dp else 1.dp)
                                    ) {
                                        if (!mine && !sameAsPrev) {
                                            Text(
                                                text = senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 42.dp, bottom = 3.dp)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            if (!mine) {
                                                if (!sameAsNext) {
                                                    NexaAvatar(displayName = senderName, avatarUri = null, size = 30.dp)
                                                } else {
                                                    Spacer(Modifier.width(30.dp))
                                                }
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            val isSharedPost = body.startsWith("nexasocial://post/") && !body.contains(' ') && !body.contains('\n')
                                            if (isSharedPost) {
                                                Surface(
                                                    onClick = {
                                                        onDismiss()
                                                        DeepLinkRouter.handle(android.net.Uri.parse(body))
                                                    },
                                                    shape = bubbleShape,
                                                    color = if (mine) colors.primaryContainer else colors.surfaceVariant,
                                                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                                                    modifier = Modifier.widthIn(max = 260.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Article, contentDescription = null, tint = colors.primary)
                                                        Column {
                                                            Text("منشور مشترك", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                                            Text("اضغط للفتح", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .widthIn(max = 285.dp)
                                                        .clip(bubbleShape)
                                                        .then(
                                                            if (mine) Modifier.background(outgoingGradient)
                                                            else Modifier.background(colors.surfaceVariant.copy(alpha = 0.85f))
                                                        )
                                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                                ) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = body,
                                                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                                                            color = if (mine) Color.White else colors.onSurface
                                                        )
                                                        if (!sameAsNext && timeLabel.isNotBlank()) {
                                                            Text(
                                                                text = timeLabel,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                color = if (mine) Color.White.copy(alpha = 0.78f) else colors.onSurfaceVariant,
                                                                modifier = Modifier.align(if (mine) Alignment.End else Alignment.Start)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Sticky Messenger Floating Pill Composer
                        Surface(
                            color = colors.surface,
                            shadowElevation = 2.dp
                        ) {
                            Column {
                                HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = input,
                                        onValueChange = { input = it.take(8000) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(24.dp),
                                        placeholder = { Text("اكتب رسالة…", maxLines = 1) },
                                        minLines = 1,
                                        maxLines = 4,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = colors.primary.copy(alpha = 0.45f),
                                            unfocusedBorderColor = Color.Transparent,
                                            focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                                            unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.65f)
                                        )
                                    )
                                    val canSend = !busy && input.isNotBlank()
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (canSend) outgoingGradient
                                                else Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                                            )
                                            .clickable(enabled = canSend) {
                                                action("room_send", args("room" to activeRoom.str("id"), "body" to input.trim())) {
                                                    input = ""
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (busy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "إرسال",
                                                tint = if (canSend) Color.White else colors.onSurfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Group Info & Invite Sheet/Dialog
                    if (showRoomInfo) {
                        val inviteCandidates = contacts.distinctBy { it.participant.id }.filter { c ->
                            members.none { it.str("id") == c.participant.id }
                        }.take(25)
                        AlertDialog(
                            onDismissRequest = { showRoomInfo = false },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        Modifier.size(42.dp).clip(CircleShape).background(nexaGradient(roomTitle.hashCode().toLong())),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(roomTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(memberSubtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            },
                            text = {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 380.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        Text("الأعضاء", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary)
                                    }
                                    items(members, key = { "mem:" + it.str("id") + it.str("name") }) { member ->
                                        val mName = member.str("name").ifBlank { "عضو" }
                                        val invited = member.str("status") == "INVITED"
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            NexaAvatar(displayName = mName, avatarUri = null, size = 36.dp)
                                            Text(mName, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (invited) colors.secondaryContainer else colors.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    if (invited) "دعوة معلّقة" else "عضو",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (invited) colors.onSecondaryContainer else colors.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isOwner && inviteCandidates.isNotEmpty()) {
                                        item {
                                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                            Text("دعوة من محادثاتك", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary)
                                        }
                                        items(inviteCandidates, key = { "add:" + it.participant.id }) { c ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                NexaAvatar(displayName = c.participant.displayName, avatarUri = c.participant.avatarUri, size = 36.dp)
                                                Text(c.participant.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                TextButton(
                                                    enabled = !busy,
                                                    onClick = { action("room_invite", args("room" to activeRoom.str("id"), "user" to c.participant.id)) }
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("دعوة")
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                        Text(
                                            "دردشة جماعية نصية مباشرة • آخر 100 رسالة، تتطلب اتصالاً.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    if (!isOwner) {
                                        item {
                                            TextButton(
                                                enabled = !busy,
                                                onClick = {
                                                    showRoomInfo = false
                                                    action("room_leave", args("room" to activeRoom.str("id"))) {
                                                        selected = null
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = colors.error)
                                                Spacer(Modifier.width(6.dp))
                                                Text("مغادرة المجموعة", color = colors.error, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showRoomInfo = false }) {
                                    Text("إغلاق")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
