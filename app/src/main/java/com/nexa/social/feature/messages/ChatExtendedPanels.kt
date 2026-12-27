package com.nexa.social.feature.messages

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.*
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.domain.model.Conversation
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.nexaGradient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

private val ROOM_QUICK_EMOJIS = listOf(
    "😊", "😂", "❤️", "🔥", "👍", "😍", "🎉", "🙏",
    "🤍", "🌹", "🤝", "💯", "👏", "✨", "🤣", "🥳"
)

private val ROOM_ICEBREAKERS = listOf(
    "السلام عليكم 👋",
    "أهلاً بالجميع 😊",
    "كيف حالكم اليوم؟"
)

private val ROOM_SENDER_PALETTE = listOf(
    Color(0xFF7C8CFF),
    Color(0xFF34D399),
    Color(0xFFFBBF24),
    Color(0xFFF472B6),
    Color(0xFF38BDF8),
    Color(0xFFA78BFA),
    Color(0xFFFB923C),
    Color(0xFF4ADE80)
)

private const val QUOTE_PREFIX = "↪ "

private fun roomMemberColor(name: String): Color {
    val idx = (name.hashCode() and 0x7FFFFFFF) % ROOM_SENDER_PALETTE.size
    return ROOM_SENDER_PALETTE[idx]
}

private fun roomMessageMillis(raw: String): Long? {
    if (raw.isBlank()) return null
    return runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
}

private fun formatRoomDayLabel(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "اليوم"
        today.minusDays(1) -> "أمس"
        else -> date.format(DateTimeFormatter.ofPattern("d MMMM", Locale("ar")))
    }
}

private fun roomLocalDate(raw: String): LocalDate? {
    val millis = roomMessageMillis(raw) ?: return null
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
}

private fun formatQuotedMessage(senderName: String, snippet: String, replyBody: String): String {
    val cleanSnippet = snippet.replace('\n', ' ').trim().take(70)
    return "$QUOTE_PREFIX$senderName: $cleanSnippet\n\n${replyBody.trim()}"
}

private fun parseQuotedMessage(body: String): Pair<Pair<String, String>?, String> {
    if (!body.startsWith(QUOTE_PREFIX)) return null to body
    val splitIdx = body.indexOf("\n\n")
    if (splitIdx <= QUOTE_PREFIX.length) return null to body
    val header = body.substring(QUOTE_PREFIX.length, splitIdx).trim()
    val colonIdx = header.indexOf(':')
    if (colonIdx <= 0) return null to body
    val sender = header.substring(0, colonIdx).trim()
    val snippet = header.substring(colonIdx + 1).trim()
    val rest = body.substring(splitIdx + 2).trim()
    return if (sender.isNotBlank() && rest.isNotBlank()) (sender to snippet) to rest else null to body
}

private fun isSharedPostLink(text: String): Boolean =
    text.startsWith("nexasocial://post/") && !text.contains(' ') && !text.contains('\n')

private fun isWebUrl(text: String): Boolean =
    (text.startsWith("https://") || text.startsWith("http://")) && !text.contains(' ') && !text.contains('\n')

/**
 * In-window full-screen Facebook Messenger-grade Group Chats directory & live conversation screen.
 * Uses Scaffold + BackHandler directly inside the Activity window (never a Dialog) so the composer
 * bar and keyboard insets behave reliably across every Android version and navigation mode.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun ChatRoomsPanel(
    call: ChatExtension,
    contacts: List<Conversation>,
    onDismiss: () -> Unit,
    initialRoom: JsonObject? = null,
    startCreating: Boolean = false
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember(context) { context.getSharedPreferences("nexa_room_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var rooms by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var messages by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var members by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var selected by remember(initialRoom) { mutableStateOf<JsonObject?>(initialRoom?.takeIf { it.str("status") == "ACTIVE" }) }
    var input by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var contactSearch by remember { mutableStateOf("") }
    var memberSearch by remember { mutableStateOf("") }
    var creatingRoom by remember(startCreating) { mutableStateOf(startCreating) }
    var showRoomInfo by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchPos by remember { mutableStateOf(-1) }
    var replyTarget by remember { mutableStateOf<JsonObject?>(null) }
    var actionTarget by remember { mutableStateOf<JsonObject?>(null) }
    var pinnedMessageId by remember { mutableStateOf<String?>(null) }
    var inviteIds by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val activeRoomId = selected?.str("id").orEmpty()

    // Load saved draft & pinned message when switching rooms
    LaunchedEffect(activeRoomId) {
        replyTarget = null
        actionTarget = null
        showEmojiBar = false
        searchOpen = false
        searchQuery = ""
        activeMatchPos = -1
        memberSearch = ""
        if (activeRoomId.isNotBlank()) {
            input = prefs.getString("draft_$activeRoomId", "").orEmpty()
            pinnedMessageId = prefs.getString("pin_$activeRoomId", null)
        } else {
            input = ""
            pinnedMessageId = null
        }
    }

    // Persist draft automatically
    LaunchedEffect(activeRoomId, input) {
        if (activeRoomId.isNotBlank()) {
            prefs.edit().putString("draft_$activeRoomId", input).apply()
        }
    }

    suspend fun refresh(manual: Boolean = false) {
        if (manual) refreshing = true
        try {
            val room = selected
            if (room == null) {
                val r = call("rooms", JsonObject()).rows()
                rooms = r.orEmpty()
                error = if (r == null) "تعذر تحميل الدردشات الجماعية" else ""
            } else {
                val a = args("room" to room.str("id"))
                val r = call("room_read", a).rows()
                if (r != null) {
                    messages = r
                    error = ""
                } else {
                    error = "تعذر تحميل الرسائل"
                }
                call("room_members", a).rows()?.let { members = it }
            }
        } finally {
            if (manual) refreshing = false
        }
    }

    LaunchedEffect(activeRoomId) {
        messages = emptyList()
        members = emptyList()
        showRoomInfo = false
        while (true) {
            if (!busy) refresh()
            delay(3500)
        }
    }

    var lastSeenMsgId by remember(activeRoomId) { mutableStateOf<String?>(null) }
    val farFromBottom by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last < info.totalItemsCount - 2
        }
    }

    LaunchedEffect(messages.lastOrNull()?.str("id"), activeRoomId) {
        val newest = messages.lastOrNull() ?: return@LaunchedEffect
        val newestId = newest.str("id")
        if (selected != null && newestId != lastSeenMsgId && !searchOpen) {
            if (lastSeenMsgId == null || !farFromBottom || newest.str("mine") == "true") {
                runCatching { listState.animateScrollToItem(messages.lastIndex) }
            }
        }
        lastSeenMsgId = newestId
    }

    val matchIndices = remember(messages, searchOpen, searchQuery) {
        if (!searchOpen || searchQuery.isBlank()) emptyList()
        else messages.mapIndexedNotNull { idx, m ->
            if (m.str("body").contains(searchQuery, ignoreCase = true) || m.str("name").contains(searchQuery, ignoreCase = true)) idx else null
        }
    }

    LaunchedEffect(matchIndices, searchOpen) {
        if (!searchOpen || matchIndices.isEmpty()) {
            activeMatchPos = -1
        } else if (activeMatchPos !in matchIndices.indices) {
            activeMatchPos = matchIndices.lastIndex
        }
    }

    LaunchedEffect(activeMatchPos, matchIndices) {
        val targetIndex = matchIndices.getOrNull(activeMatchPos) ?: return@LaunchedEffect
        runCatching { listState.animateScrollToItem(targetIndex) }
    }

    fun handleBack() {
        when {
            showRoomInfo -> showRoomInfo = false
            actionTarget != null -> actionTarget = null
            searchOpen -> { searchOpen = false; searchQuery = "" }
            showEmojiBar -> showEmojiBar = false
            selected != null && initialRoom == null -> {
                selected = null
            }
            creatingRoom && !startCreating -> creatingRoom = false
            else -> onDismiss()
        }
    }

    BackHandler(enabled = true) { handleBack() }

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

    fun sendText(rawText: String) {
        val room = selected ?: return
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || busy) return
        val reply = replyTarget
        val payload = if (reply != null) {
            val senderLabel = if (reply.str("mine") == "true") "أنت" else reply.str("name").ifBlank { "عضو" }
            val (_, plainSnippet) = parseQuotedMessage(reply.str("body"))
            formatQuotedMessage(senderLabel, plainSnippet, trimmed)
        } else {
            trimmed
        }
        action("room_send", args("room" to room.str("id"), "body" to payload.take(8000))) {
            input = ""
            replyTarget = null
            showEmojiBar = false
            prefs.edit().remove("draft_${room.str("id")}").apply()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val colors = MaterialTheme.colorScheme
        val activeRoom = selected
        var roomThemeKey by remember(activeRoomId) {
            mutableStateOf(
                if (activeRoomId.isNotBlank()) prefs.getString("theme_$activeRoomId", "VIOLET") ?: "VIOLET"
                else "VIOLET"
            )
        }
        val activePalette = remember(roomThemeKey) { chatPalette(roomThemeKey, dark = true) }
        val outgoingGradient = Brush.linearGradient(listOf(activePalette.outgoing, activePalette.outgoingEnd))

        if (activeRoom == null) {
            // MESSENGER-STYLE GROUPS DIRECTORY & CREATION VIEW
            Scaffold(
                modifier = Modifier.fillMaxSize().imePadding(),
                containerColor = colors.background,
                topBar = {
                    Surface(color = colors.surface, shadowElevation = 1.dp) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = ::handleBack) {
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
                                    IconButton(onClick = { scope.launch { refresh(manual = true) } }, enabled = !refreshing) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث", tint = colors.onSurfaceVariant)
                                    }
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
                            if (busy || refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                            HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                },
                bottomBar = {
                    if (creatingRoom) {
                        Surface(color = colors.surface, shadowElevation = 4.dp) {
                            Column {
                                HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.35f))
                                Button(
                                    enabled = !busy && title.isNotBlank(),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(50.dp),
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
                    }
                }
            ) { innerPadding ->
                Column(Modifier.fillMaxSize().padding(innerPadding)) {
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
                    } else if (rooms.isEmpty() && !busy) {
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
            // FULL-SCREEN IN-WINDOW MESSENGER GROUP CHAT VIEW (GUARANTEED VISIBLE COMPOSER!)
            val roomTitle = activeRoom.str("title").ifBlank { "مجموعة" }
            val activeCount = members.count { it.str("status") != "INVITED" }
            val invitedCount = members.count { it.str("status") == "INVITED" }
            val isOwner = activeRoom.str("owner") == "true"
            val pinnedMessage = remember(pinnedMessageId, messages) {
                pinnedMessageId?.let { id -> messages.firstOrNull { it.str("id") == id } }
            }

            val memberSubtitle = buildString {
                if (activeCount > 0) append("$activeCount أعضاء")
                if (invitedCount > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("$invitedCount دعوة معلّقة")
                }
                if (isEmpty()) append("دردشة جماعية مباشرة")
            }

            Scaffold(
                modifier = Modifier.fillMaxSize().imePadding(),
                containerColor = colors.background,
                topBar = {
                    Surface(color = colors.surface, shadowElevation = 2.dp) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(onClick = ::handleBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = colors.onSurface)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showRoomInfo = true }
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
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
                                IconButton(
                                    onClick = {
                                        searchOpen = !searchOpen
                                        if (!searchOpen) searchQuery = ""
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                        contentDescription = "بحث في المحادثة",
                                        tint = if (searchOpen) colors.primary else colors.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.14f))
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

                            // In-Chat Search Bar
                            AnimatedVisibility(visible = searchOpen) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(50),
                                        singleLine = true,
                                        placeholder = { Text("ابحث في الرسائل أو الأعضاء…", fontSize = 13.sp) },
                                        leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                                            focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                                            unfocusedBorderColor = Color.Transparent,
                                            focusedBorderColor = colors.primary.copy(alpha = 0.5f)
                                        )
                                    )
                                    if (searchQuery.isNotBlank()) {
                                        Text(
                                            if (matchIndices.isEmpty()) "0" else "${activeMatchPos + 1}/${matchIndices.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                        IconButton(
                                            enabled = matchIndices.isNotEmpty(),
                                            modifier = Modifier.size(32.dp),
                                            onClick = {
                                                activeMatchPos = if (activeMatchPos <= 0) matchIndices.lastIndex else activeMatchPos - 1
                                            }
                                        ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "السابق") }
                                        IconButton(
                                            enabled = matchIndices.isNotEmpty(),
                                            modifier = Modifier.size(32.dp),
                                            onClick = {
                                                activeMatchPos = if (activeMatchPos >= matchIndices.lastIndex) 0 else activeMatchPos + 1
                                            }
                                        ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "التالي") }
                                    }
                                }
                            }

                            // Pinned Message Banner
                            AnimatedVisibility(visible = pinnedMessage != null) {
                                pinnedMessage?.let { pm ->
                                    val (_, pinPreview) = parseQuotedMessage(pm.str("body"))
                                    Surface(
                                        color = colors.primary.copy(alpha = 0.10f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val idx = messages.indexOfFirst { it.str("id") == pm.str("id") }
                                                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("رسالة مثبتة", style = MaterialTheme.typography.labelSmall, color = colors.primary, fontWeight = FontWeight.Bold)
                                                Text(pinPreview, style = MaterialTheme.typography.bodySmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(
                                                modifier = Modifier.size(28.dp),
                                                onClick = {
                                                    pinnedMessageId = null
                                                    prefs.edit().remove("pin_$activeRoomId").apply()
                                                }
                                            ) { Icon(Icons.Filled.Close, contentDescription = "إلغاء التثبيت", modifier = Modifier.size(16.dp)) }
                                        }
                                    }
                                }
                            }

                            if (busy || refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                            HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                },
                bottomBar = {
                    // GUARANTEED ALWAYS-VISIBLE MESSENGER COMPOSER BAR
                    Surface(
                        color = colors.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))

                            // Reply Preview Bar
                            AnimatedVisibility(visible = replyTarget != null) {
                                replyTarget?.let { rt ->
                                    val rSender = if (rt.str("mine") == "true") "أنت" else rt.str("name").ifBlank { "عضو" }
                                    val (_, rSnippet) = parseQuotedMessage(rt.str("body"))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.surfaceVariant.copy(alpha = 0.55f))
                                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .width(3.dp)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(colors.primary)
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text("رد على $rSender", style = MaterialTheme.typography.labelSmall, color = colors.primary, fontWeight = FontWeight.Bold)
                                            Text(rSnippet, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            // Quick Emoji Bar
                            AnimatedVisibility(visible = showEmojiBar) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.surfaceVariant.copy(alpha = 0.35f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(ROOM_QUICK_EMOJIS) { emoji ->
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(colors.surface.copy(alpha = 0.7f))
                                                .clickable { input = (input + emoji).take(8000) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(emoji, fontSize = 20.sp)
                                        }
                                    }
                                }
                            }

                            // Input Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { showEmojiBar = !showEmojiBar },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (showEmojiBar) colors.primary.copy(alpha = 0.16f)
                                            else colors.surfaceVariant.copy(alpha = 0.6f)
                                        )
                                ) {
                                    Icon(
                                        Icons.Filled.Mood,
                                        contentDescription = "الرموز التعبيرية",
                                        tint = if (showEmojiBar) colors.primary else colors.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = input,
                                    onValueChange = { input = it.take(8000) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(24.dp),
                                    placeholder = { Text("اكتب رسالة للمجموعة…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    minLines = 1,
                                    maxLines = 4,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = colors.primary.copy(alpha = 0.55f),
                                        unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.35f),
                                        focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.78f),
                                        unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.60f)
                                    )
                                )
                                val canSend = !busy && input.isNotBlank()
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (canSend) outgoingGradient
                                            else Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                                        )
                                        .clickable(enabled = canSend) { sendText(input) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (busy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(19.dp),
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
            ) { innerPadding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (error.isNotBlank()) {
                            Surface(
                                color = colors.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { scope.launch { refresh(manual = true) } }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                        Text("إعادة")
                                    }
                                }
                            }
                        }

                        if (messages.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(nexaGradient(roomTitle.hashCode().toLong())),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                                    }
                                    Text(roomTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("ابدأ المحادثة مع أعضاء المجموعة!", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ROOM_ICEBREAKERS.forEach { greeting ->
                                            SuggestionChip(
                                                onClick = { sendText(greeting) },
                                                shape = RoundedCornerShape(50),
                                                label = { Text(greeting, fontSize = 12.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                itemsIndexed(messages, key = { _, m -> m.str("id") }) { index, m ->
                                    val mine = m.str("mine") == "true"
                                    val senderName = m.str("name").ifBlank { "عضو" }
                                    val prev = messages.getOrNull(index - 1)
                                    val next = messages.getOrNull(index + 1)

                                    val curDay = roomLocalDate(m.str("created_at"))
                                    val prevDay = prev?.let { roomLocalDate(it.str("created_at")) }
                                    val showDayHeader = curDay != null && curDay != prevDay

                                    val sameAsPrev = !showDayHeader && prev != null && (prev.str("mine") == "true") == mine && (mine || prev.str("name") == m.str("name"))
                                    val sameAsNext = next != null && roomLocalDate(next.str("created_at")) == curDay && (next.str("mine") == "true") == mine && (mine || next.str("name") == m.str("name"))

                                    val rawBody = m.str("body")
                                    val (quoteInfo, mainBody) = parseQuotedMessage(rawBody)
                                    val timeLabel = parseRoomTime(m.str("created_at"))
                                    val isMatch = searchOpen && searchQuery.isNotBlank() && index in matchIndices
                                    val isActiveMatch = isMatch && matchIndices.getOrNull(activeMatchPos) == index
                                    val isPinned = pinnedMessageId == m.str("id")

                                    val bubbleShape = RoundedCornerShape(
                                        topStart = if (!mine && sameAsPrev) 8.dp else 20.dp,
                                        topEnd = if (mine && sameAsPrev) 8.dp else 20.dp,
                                        bottomStart = if (!mine && sameAsNext) 8.dp else if (!mine) 6.dp else 20.dp,
                                        bottomEnd = if (mine && sameAsNext) 8.dp else if (mine) 6.dp else 20.dp
                                    )

                                    if (showDayHeader) {
                                        val millis = roomMessageMillis(m.str("created_at"))
                                        if (millis != null) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = colors.surfaceVariant.copy(alpha = 0.65f)
                                                ) {
                                                    Text(
                                                        text = formatRoomDayLabel(millis),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.onSurfaceVariant,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = if (!sameAsPrev) 8.dp else 1.dp)
                                    ) {
                                        if (!mine && !sameAsPrev) {
                                            Text(
                                                text = senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = roomMemberColor(senderName),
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

                                            val borderModifier = when {
                                                isActiveMatch -> BorderStroke(2.dp, colors.primary)
                                                isMatch -> BorderStroke(1.dp, colors.primary.copy(alpha = 0.55f))
                                                isPinned -> BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.7f))
                                                else -> null
                                            }

                                            when {
                                                isSharedPostLink(mainBody) -> {
                                                    Surface(
                                                        onClick = {
                                                            onDismiss()
                                                            DeepLinkRouter.handle(android.net.Uri.parse(mainBody))
                                                        },
                                                        shape = bubbleShape,
                                                        color = if (mine) colors.primaryContainer else colors.surfaceVariant,
                                                        border = borderModifier ?: BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                                                        modifier = Modifier.widthIn(max = 270.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = colors.primary)
                                                            Column {
                                                                Text("منشور مشترك", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                                                Text("اضغط للفتح", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                                            }
                                                        }
                                                    }
                                                }

                                                isWebUrl(mainBody) -> {
                                                    Surface(
                                                        onClick = {
                                                            runCatching {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(mainBody)))
                                                            }
                                                        },
                                                        shape = bubbleShape,
                                                        color = if (mine) colors.primaryContainer else colors.surfaceVariant,
                                                        border = borderModifier ?: BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                                                        modifier = Modifier.widthIn(max = 280.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Icon(Icons.Filled.Link, contentDescription = null, tint = colors.primary)
                                                            Column(Modifier.weight(1f)) {
                                                                Text("رابط خارجي", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                                                Text(mainBody, style = MaterialTheme.typography.labelSmall, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            }
                                                        }
                                                    }
                                                }

                                                else -> {
                                                    Surface(
                                                        shape = bubbleShape,
                                                        color = Color.Transparent,
                                                        border = borderModifier,
                                                        modifier = Modifier
                                                            .widthIn(max = 290.dp)
                                                            .clip(bubbleShape)
                                                            .combinedClickable(
                                                                onClick = { actionTarget = m },
                                                                onLongClick = { actionTarget = m }
                                                            )
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .then(
                                                                    if (mine) Modifier.background(outgoingGradient)
                                                                    else Modifier.background(colors.surfaceVariant.copy(alpha = 0.88f))
                                                                )
                                                                .padding(horizontal = 13.dp, vertical = 9.dp)
                                                        ) {
                                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                                if (quoteInfo != null) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(10.dp))
                                                                            .background(
                                                                                if (mine) Color.Black.copy(alpha = 0.22f)
                                                                                else colors.background.copy(alpha = 0.45f)
                                                                            )
                                                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                    ) {
                                                                        Box(
                                                                            Modifier
                                                                                .width(3.dp)
                                                                                .height(26.dp)
                                                                                .clip(RoundedCornerShape(2.dp))
                                                                                .background(if (mine) Color.White.copy(alpha = 0.85f) else colors.primary)
                                                                        )
                                                                        Column {
                                                                            Text(
                                                                                quoteInfo.first,
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = if (mine) Color.White else roomMemberColor(quoteInfo.first),
                                                                                maxLines = 1
                                                                            )
                                                                            Text(
                                                                                quoteInfo.second,
                                                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                                                color = if (mine) Color.White.copy(alpha = 0.82f) else colors.onSurfaceVariant,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                                Text(
                                                                    text = mainBody,
                                                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                                                                    color = if (mine) Color.White else colors.onSurface
                                                                )
                                                                Row(
                                                                    modifier = Modifier.align(if (mine) Alignment.End else Alignment.Start),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    if (isPinned) {
                                                                        Icon(
                                                                            Icons.Filled.PushPin,
                                                                            contentDescription = "مثبتة",
                                                                            tint = if (mine) Color.White.copy(alpha = 0.82f) else Color(0xFFFBBF24),
                                                                            modifier = Modifier.size(11.dp)
                                                                        )
                                                                    }
                                                                    if (!sameAsNext && timeLabel.isNotBlank()) {
                                                                        Text(
                                                                            text = timeLabel,
                                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                            color = if (mine) Color.White.copy(alpha = 0.78f) else colors.onSurfaceVariant
                                                                        )
                                                                    }
                                                                    if (mine && !sameAsNext) {
                                                                        Icon(
                                                                            Icons.Filled.Check,
                                                                            contentDescription = "مُرسلة",
                                                                            tint = Color.White.copy(alpha = 0.82f),
                                                                            modifier = Modifier.size(13.dp)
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
                                }
                            }
                        }
                    }

                    // Jump-to-Latest Button
                    if (farFromBottom && messages.isNotEmpty() && !searchOpen) {
                        SmallFloatingActionButton(
                            onClick = { scope.launch { listState.animateScrollToItem(messages.lastIndex) } },
                            containerColor = colors.surfaceVariant,
                            contentColor = colors.primary,
                            shape = CircleShape,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "الانتقال لآخر رسالة")
                        }
                    }
                }
            }

            // MESSAGE ACTIONS BOTTOM SHEET (Reply, Copy, Pin, Share)
            actionTarget?.let { target ->
                val targetId = target.str("id")
                val (_, plainText) = parseQuotedMessage(target.str("body"))
                val isCurrentlyPinned = pinnedMessageId == targetId
                ModalBottomSheet(onDismissRequest = { actionTarget = null }) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = plainText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        ListItem(
                            headlineContent = { Text("رد على الرسالة", fontWeight = FontWeight.SemiBold) },
                            leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, null, tint = colors.primary) },
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                replyTarget = target
                                actionTarget = null
                            }
                        )
                        ListItem(
                            headlineContent = { Text("نسخ النص", fontWeight = FontWeight.SemiBold) },
                            leadingContent = { Icon(Icons.Filled.ContentCopy, null, tint = colors.onSurfaceVariant) },
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                clipboard.setText(AnnotatedString(plainText))
                                Toast.makeText(context, "تم نسخ الرسالة", Toast.LENGTH_SHORT).show()
                                actionTarget = null
                            }
                        )
                        ListItem(
                            headlineContent = { Text(if (isCurrentlyPinned) "إلغاء تثبيت الرسالة" else "تثبيت الرسالة في الدردشة", fontWeight = FontWeight.SemiBold) },
                            leadingContent = { Icon(Icons.Filled.PushPin, null, tint = Color(0xFFFBBF24)) },
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                if (isCurrentlyPinned) {
                                    pinnedMessageId = null
                                    prefs.edit().remove("pin_$activeRoomId").apply()
                                } else {
                                    pinnedMessageId = targetId
                                    prefs.edit().putString("pin_$activeRoomId", targetId).apply()
                                }
                                actionTarget = null
                            }
                        )
                        ListItem(
                            headlineContent = { Text("مشاركة خارجية", fontWeight = FontWeight.SemiBold) },
                            leadingContent = { Icon(Icons.Filled.Share, null, tint = colors.onSurfaceVariant) },
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, plainText)
                                }
                                runCatching { context.startActivity(Intent.createChooser(sendIntent, "مشاركة الرسالة")) }
                                actionTarget = null
                            }
                        )
                    }
                }
            }

            // RICH GROUP INFO & INVITES BOTTOM SHEET
            if (showRoomInfo) {
                val filteredMembers = remember(members, memberSearch) {
                    members.filter {
                        memberSearch.isBlank() || it.str("name").contains(memberSearch, ignoreCase = true)
                    }
                }
                val inviteCandidates = contacts.distinctBy { it.participant.id }.filter { c ->
                    members.none { it.str("id") == c.participant.id }
                }.take(25)

                ModalBottomSheet(onDismissRequest = { showRoomInfo = false }) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier.size(56.dp).clip(CircleShape).background(nexaGradient(roomTitle.hashCode().toLong())),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(roomTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(memberSubtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(roomTitle))
                                    Toast.makeText(context, "تم نسخ اسم المجموعة", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ اسم المجموعة")
                                }
                                IconButton(onClick = { scope.launch { refresh(manual = true) } }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "تحديث")
                                }
                            }
                        }

                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${activeCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                                        Text("أعضاء نشطون", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${messages.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                                        Text("الرسائل المحمّلة", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${invitedCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = colors.primary)
                                        Text("دعوات معلّقة", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "سمة وألوان المجموعة",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CHAT_THEME_OPTIONS.forEach { (key, label) ->
                                            val p = chatPalette(key, dark = true)
                                            val selectedTheme = roomThemeKey == key
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        roomThemeKey = key
                                                        if (activeRoomId.isNotBlank()) {
                                                            prefs.edit().putString("theme_$activeRoomId", key).apply()
                                                        }
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(Brush.linearGradient(listOf(p.outgoing, p.outgoingEnd)))
                                                        .then(
                                                            if (selectedTheme) Modifier.border(2.5.dp, colors.onSurface, CircleShape)
                                                            else Modifier
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (selectedTheme) {
                                                        Icon(
                                                            Icons.Filled.Check,
                                                            contentDescription = label,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selectedTheme) colors.primary else colors.onSurfaceVariant,
                                                    fontWeight = if (selectedTheme) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (members.size > 4) {
                            item {
                                OutlinedTextField(
                                    value = memberSearch,
                                    onValueChange = { memberSearch = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50),
                                    singleLine = true,
                                    placeholder = { Text("ابحث بين الأعضاء…") },
                                    leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) }
                                )
                            }
                        }

                        item {
                            Text("الأعضاء", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.primary, modifier = Modifier.padding(top = 6.dp))
                        }

                        items(filteredMembers, key = { "mem:" + it.str("id") + it.str("name") }) { member ->
                            val mName = member.str("name").ifBlank { "عضو" }
                            val invited = member.str("status") == "INVITED"
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NexaAvatar(displayName = mName, avatarUri = null, size = 38.dp)
                                Text(mName, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = roomMemberColor(mName), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (invited) colors.secondaryContainer else colors.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        if (invited) "دعوة معلّقة" else "عضو",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (invited) colors.onSecondaryContainer else colors.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
                                    NexaAvatar(displayName = c.participant.displayName, avatarUri = c.participant.avatarUri, size = 38.dp)
                                    Text(c.participant.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    FilledTonalButton(
                                        enabled = !busy,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.height(34.dp),
                                        onClick = { action("room_invite", args("room" to activeRoom.str("id"), "user" to c.participant.id)) }
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("دعوة", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        item {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Text(
                                "دردشة جماعية نصية مباشرة • آخر 100 رسالة، تتطلب اتصالاً بالإنترنت.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        if (!isOwner) {
                            item {
                                OutlinedButton(
                                    enabled = !busy,
                                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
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
                }
            }
        }
    }
}
