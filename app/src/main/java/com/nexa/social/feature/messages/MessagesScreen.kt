package com.nexa.social.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.domain.model.Conversation
import com.nexa.social.data.remote.UserNote
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.ui.components.OnlineAvatar
import com.nexa.social.ui.components.initialsOf

val DarkBackground = Color(0xFF0B0E14)
val SurfaceDark = Color(0xFF161A23)
val PrimaryPurple = Color(0xFF7B61FF)
val DarkPurpleBanner = Color(0xFF1E1B3A)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF8B8E98)
val OnlineGreen = Color(0xFF00C853)
val BadgeRed = Color(0xFFFF5252)

data class QuickAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconColor: Color,
    val bgColor: Color,
    val hasBadge: Boolean = false,
    val onClick: () -> Unit = {}
)

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun MessagesScreen(
    onOpenConversation: (String) -> Unit,
    onOpenProfile: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onNotificationSettings: () -> Unit = {},
    onSearch: () -> Unit = {},
    onOpenGroups: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
    onNewMessage: () -> Unit = {},
    viewModel: MessagesViewModel = viewModel(factory = MessagesViewModel.Factory),
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory)
) {
    val search by viewModel.search.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val myNote by viewModel.myNote.collectAsStateWithLifecycle()
    val noteSaving by viewModel.noteSaving.collectAsStateWithLifecycle()
    val noteError by viewModel.noteError.collectAsStateWithLifecycle()
    var showNotesEditor by rememberSaveable { mutableStateOf(false) }
    var showChatRooms by rememberSaveable { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showRestricted by rememberSaveable { mutableStateOf(false) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    val requestCount by viewModel.requestCount.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val pullRefreshState=rememberPullRefreshState(refreshing,viewModel::refreshInbox)
    val online by viewModel.online.collectAsStateWithLifecycle(initialValue=true)
    val accountId by viewModel.accountId.collectAsStateWithLifecycle()
    val context=androidx.compose.ui.platform.LocalContext.current
    val draftStore=remember(context.applicationContext){ChatLocalPreferences(context.applicationContext)}
    val drafts by androidx.compose.runtime.produceState<Map<String,String>>(emptyMap(),accountId,conversations){value=emptyMap();val uid=accountId;if(uid!=null)value=conversations.take(150).mapNotNull{c->draftStore.read(uid,c.id).takeIf{it.isNotBlank()}?.let{c.id to it}}.toMap()}
    var selectedConversationIds by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(emptySet<String>()) }
    var bulkActionMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showDeleteChoice by rememberSaveable { mutableStateOf(false) }
    var showConversationActions by rememberSaveable { mutableStateOf(false) }
    var actionConversationId by rememberSaveable { mutableStateOf<String?>(null) }
    var noteDraft by rememberSaveable { mutableStateOf("") }
    var noteVisibility by rememberSaveable { mutableStateOf("FOLLOWING") }
    var noteDuration by rememberSaveable { mutableStateOf(24) }
    var selectedNote by remember { mutableStateOf<UserNote?>(null) }
    var noteReply by rememberSaveable { mutableStateOf("") }
    val roomSource = com.nexa.social.core.ui.rememberAppContainer().ownerAdminDataSource
    var restrictedIds by remember(accountId) { mutableStateOf(emptySet<String>()) }
    androidx.compose.runtime.LaunchedEffect(accountId,online,roomSource,refreshing) {
        if(accountId==null || !online || roomSource==null)return@LaunchedEffect
        while(true){roomSource.restrictedChatIds()?.let{restrictedIds=it};kotlinx.coroutines.delay(3000)}
    }
    val displayedConversations = conversations.filter { ((it.participant.id in restrictedIds) == showRestricted) && (showRestricted || it.archivedLocally == showArchived) && (!unreadOnly || it.unreadCount > 0) && (!pinnedOnly || it.pinnedLocally) }.distinctBy { it.id }.sortedWith(compareByDescending<Conversation> { it.pinnedLocally }.thenByDescending { it.lastTimestamp })

    var inboxRooms by remember(accountId) { mutableStateOf(emptyList<com.google.gson.JsonObject>()) }
    var selectedRoom by remember(accountId) { mutableStateOf<com.google.gson.JsonObject?>(null) }
    androidx.compose.runtime.LaunchedEffect(accountId, online, roomSource, refreshing, showChatRooms) {
        if (accountId == null || !online || roomSource == null) return@LaunchedEffect
        while (true) {
            roomSource.inboxRooms()?.let { inboxRooms = it }
            kotlinx.coroutines.delay(5000)
        }
    }
    fun roomValue(room: com.google.gson.JsonObject, key: String): String =
        room.get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    val visibleRooms = if (showRestricted || showArchived || unreadOnly || pinnedOnly || selectionMode) emptyList() else
        inboxRooms.filter { search.isBlank() || roomValue(it, "title").contains(search, true) || roomValue(it, "last_message").contains(search, true) }
    val inbox = (displayedConversations.map { Triple(it.lastTimestamp, it, null as com.google.gson.JsonObject?) } +
        visibleRooms.map { room -> Triple(runCatching { java.time.OffsetDateTime.parse(roomValue(room, "last_at")).toInstant().toEpochMilli() }.getOrDefault(0L), null as Conversation?, room) })
        .sortedWith(compareByDescending<Triple<Long, Conversation?, com.google.gson.JsonObject?>> { it.second?.pinnedLocally == true }.thenByDescending { it.first })

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        if(showChatRooms)ChatRoomsPanel(viewModel::chatExtended,conversations,onDismiss={showChatRooms=false;selectedRoom=null},initialRoom=selectedRoom)
        if (showConversationActions && actionConversationId != null) {
            val target = conversations.firstOrNull { it.id == actionConversationId }
            if (target != null) {
                fun closeActions() { showConversationActions = false; actionConversationId = null }
                AlertDialog(onDismissRequest = ::closeActions, title = { Text(target.participant.displayName) },
                    text = { Column(Modifier.fillMaxWidth()) {
                        TextButton(onClick = { viewModel.setPinned(target.id,!target.pinnedLocally); closeActions() }) { Text(if(target.pinnedLocally) "إلغاء التثبيت" else "تثبيت المحادثة") }
                        TextButton(onClick = { viewModel.setMuted(target.id,!target.mutedLocally); closeActions() }) { Text(if(target.mutedLocally) "إلغاء الكتم" else "كتم المحادثة") }
                        TextButton(onClick = { viewModel.markRead(target.id); closeActions() }) { Text("تحديد كمقروءة") }
                        TextButton(onClick = { viewModel.archiveConversations(setOf(target.id), !target.archivedLocally) { ok -> bulkActionMessage = if(ok) "تم تحديث الأرشفة" else "تعذرت الأرشفة" }; closeActions() }) { Text(if(target.archivedLocally) "استعادة من الأرشيف" else "أرشفة") }
                        TextButton(onClick = { selectedConversationIds=setOf(target.id);selectionMode=true;closeActions();showDeleteChoice=true }) { Text("حذف المحادثة",color=MaterialTheme.colorScheme.error) }
                    } }, confirmButton = { TextButton(onClick=::closeActions){Text("إغلاق")} })
            }
        }
        if (showDeleteChoice) {
            AlertDialog(
                onDismissRequest = { showDeleteChoice = false },
                title = { Text("حذف الدردشات المحددة") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اختر طريقة الحذف:")
                        Text("لدي فقط: تختفي المحادثات من حسابك، وتبقى لدى الطرف الآخر.")
                        Text("لدى الجميع: تُحذف رسائلك التي أرسلتها من الطرفين، أما رسائل الطرف الآخر فتُخفى عنك فقط.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteChoice = false
                        viewModel.deleteConversations(selectedConversationIds, forEveryone = true) { ok ->
                            bulkActionMessage = if (ok) "تم تنفيذ الحذف لدى الجميع لرسائلك" else "تعذر حذف بعض الرسائل؛ تحقق من الاتصال"
                            if (ok) { selectionMode = false; selectedConversationIds = emptySet() }
                        }
                    }) { Text("حذف لدى الجميع", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            showDeleteChoice = false
                            viewModel.deleteConversations(selectedConversationIds, forEveryone = false) { ok ->
                                bulkActionMessage = if (ok) "حُذفت الدردشات لديك فقط" else "تعذر حذف بعض الدردشات"
                                if (ok) { selectionMode = false; selectedConversationIds = emptySet() }
                            }
                        }) { Text("لدي فقط") }
                        TextButton(onClick = { showDeleteChoice = false }) { Text("إلغاء") }
                    }
                }
            )
        }
        if (selectedNote != null) {
            val note = selectedNote!!
            AlertDialog(
                onDismissRequest = { selectedNote = null; noteReply = "" },
                title = { Text(note.displayName + " · @" + note.username) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(note.note, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("❤️", "😂", "🔥", "👏", "😍").forEach { emoji ->
                                TextButton(onClick = { viewModel.interactWithNote(note.userId, "REACTION", emoji) }) { Text(emoji, fontSize = 20.sp) }
                            }
                        }
                        OutlinedTextField(value = noteReply, onValueChange = { noteReply = it.take(200) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("اكتب رداً على الملاحظة") }, trailingIcon = {
                            TextButton(enabled = noteReply.isNotBlank(), onClick = { viewModel.interactWithNote(note.userId, "REPLY", noteReply) { if (it) { noteReply = ""; selectedNote = null } } }) { Text("إرسال") }
                        })
                    }
                },
                confirmButton = { TextButton(onClick = { selectedNote = null }) { Text("إغلاق") } }
            )
        }
        if (showNotesEditor) {
            AlertDialog(
                onDismissRequest = { if (!noteSaving) { showNotesEditor = false; viewModel.clearNoteError() } },
                title = { Text("ملاحظتك") },
                text = {
                    Column {
                        Text("شارك فكرة قصيرة تظهر لأصدقائك في شاشة الرسائل لمدة 24 ساعة.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text("من يمكنه مشاهدة الملاحظة؟", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("FOLLOWING" to "الذين تتابعهم", "FOLLOWERS" to "المتابعين", "EVERYONE" to "الجميع").forEach { (value, label) ->
                                TextButton(onClick = { noteVisibility = value }) { Text(if (noteVisibility == value) "✓ " + label else label, fontSize = 10.sp) }
                            }
                        }
                        Text("مدة ظهور الملاحظة", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(1, 6, 12, 24, 48).forEach { hours ->
                                TextButton(onClick = { noteDuration = hours }) { Text((if (noteDuration == hours) "✓ " else "") + hours + "س", fontSize = 10.sp) }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it.take(60) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("بماذا تفكر؟") },
                            supportingText = { Text("${noteDraft.length}/60") },
                            maxLines = 3,
                            enabled = !noteSaving
                        )
                        if (noteError != null) {
                            Text(noteError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !noteSaving,
                        onClick = {
                            viewModel.saveNote(noteDraft, noteVisibility, noteDuration) { success ->
                                if (success) showNotesEditor = false
                            }
                        }
                    ) { Text(if (noteSaving) "جارٍ الحفظ..." else "مشاركة") }
                },
                dismissButton = {
                    Row {
                        if (myNote.isNotBlank()) {
                            TextButton(enabled = !noteSaving, onClick = {
                                viewModel.saveNote("") { success -> if (success) { noteDraft = ""; showNotesEditor = false } }
                            }) { Text("حذف") }
                        }
                        TextButton(onClick = { showNotesEditor = false; viewModel.clearNoteError() }, enabled = !noteSaving) { Text("إلغاء") }
                    }
                }
            )
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onNewMessage,
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "رسالة جديدة", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        ) { paddingValues ->
            Box(Modifier.fillMaxSize().padding(paddingValues).pullRefresh(pullRefreshState)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item {
                    TopBarSection(
                        unreadCount = unreadNotifications,
                        onOpenProfile = onOpenProfile,
                        onNotifications = onNotifications,
                        onSettings = onNotificationSettings
                    )
                }
                if(!online)item{Text("دون اتصال • عرض المحادثات المحمّلة",color=MaterialTheme.colorScheme.onSurface,modifier=Modifier.padding(horizontal=16.dp,vertical=4.dp),fontSize=12.sp)}
                item {
                    SearchBarSection(
                        search = search,
                        onSearchChange = viewModel::setSearch,
                        onSearchClick = onSearch
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = !showRestricted && !showArchived && !unreadOnly && !pinnedOnly,
                                onClick = { showRestricted=false; showArchived = false; unreadOnly = false; pinnedOnly = false },
                                label = { Text("الكل") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = unreadOnly,
                                onClick = { showRestricted=false; showArchived = false; unreadOnly = true; pinnedOnly = false },
                                label = { Text("غير المقروءة") }
                            )
                        }
                        item { FilterChip(selected=showRestricted,onClick={showRestricted=true;showArchived=false;unreadOnly=false;pinnedOnly=false},label={Text("المقيّدة")}) }
                        item { FilterChip(selected=pinnedOnly,onClick={showRestricted=false;showArchived=false;unreadOnly=false;pinnedOnly=true},label={Text("المثبتة")}) }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showChatRooms=true },
                                label = { Text("دردشات جماعية") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = showArchived,
                                onClick = { showRestricted=false; showArchived = true; unreadOnly = false; pinnedOnly = false },
                                label = { Text("المؤرشفة") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = {
                            selectionMode = !selectionMode
                            selectedConversationIds = emptySet()
                            bulkActionMessage = null
                        }) { Text(if (selectionMode) "إلغاء التحديد" else "تحديد الدردشات") }
                        if (selectionMode && selectedConversationIds.isNotEmpty()) {
                            Text("${selectedConversationIds.size} محددة", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                viewModel.archiveConversations(selectedConversationIds, archived = !showArchived) { ok ->
                                    bulkActionMessage = if (ok) "تم تحديث الأرشفة" else "تعذرت أرشفة بعض الدردشات"
                                    if (ok) { selectionMode = false; selectedConversationIds = emptySet() }
                                }
                            }) { Text(if (showArchived) "استعادة" else "أرشفة") }
                            TextButton(onClick = { showDeleteChoice = true }) {
                                Text("حذف", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (bulkActionMessage != null) {
                        Text(bulkActionMessage.orEmpty(), modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                if (!showArchived && !unreadOnly && !pinnedOnly && search.isBlank()) item {
                    NotesSection(
                        notes = notes,
                        currentUserId = viewModel.currentUserId,
                        onMyNoteClick = {
                            noteDraft = myNote
                            notes.firstOrNull { it.userId == viewModel.currentUserId }?.let { noteVisibility = it.visibility; noteDuration = it.durationHours }
                            viewModel.clearNoteError()
                            showNotesEditor = true
                        },
                        onNoteClick = { selectedNote = it }
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick=onOpenFriends){Text(if(requestCount>0)"الطلبات ($requestCount)" else "الطلبات")}
                        TextButton(onClick=onOpenSaved){Text("المميزة")}
                        TextButton(onClick=viewModel::refreshInbox,enabled=!refreshing){Text(if(refreshing)"جارٍ التحديث…" else "تحديث")}
                    }
                    if(refreshing) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                if (inbox.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    search.isNotBlank() -> "لا توجد نتائج مطابقة"
                                    showRestricted -> "لا توجد محادثات مقيّدة"
                                    showArchived -> "لا توجد دردشات مؤرشفة"
                                    unreadOnly -> "لا توجد رسائل غير مقروءة"
                                    pinnedOnly -> "لا توجد محادثات مثبتة"
                                    else -> "لا توجد رسائل حالياً"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    items(inbox, key = { entry -> entry.second?.let { "dm:"+it.id } ?: "room:"+roomValue(entry.third!!,"id") }) { entry ->
                        val conversation = entry.second
                        val room = entry.third
                        if (conversation != null) ChatListItem(
                            conversation = if(accountId?.let{draftStore.isLocked(it,conversation.id)}==true)conversation.copy(lastMessagePreview="🔒 محادثة مقفلة") else conversation,
                            draft = if(accountId?.let{draftStore.isLocked(it,conversation.id)}==true)null else drafts[conversation.id],
                            onSwipe = { actionConversationId=conversation.id;showConversationActions=true },
                            presenceViewModel = presenceViewModel,
                            selectionMode = selectionMode,
                            selected = conversation.id in selectedConversationIds,
                            onClick = {
                                if (selectionMode) {
                                    selectedConversationIds = if (conversation.id in selectedConversationIds) selectedConversationIds - conversation.id else selectedConversationIds + conversation.id
                                } else onOpenConversation(conversation.id)
                            },
                            onLongClick = {
                                if (!selectionMode) {
                                    actionConversationId = conversation.id
                                    showConversationActions = true
                                } else {
                                    selectedConversationIds = selectedConversationIds + conversation.id
                                }
                            }
                        ) else if (room != null) {
                            Row(Modifier.fillMaxWidth().clickable { selectedRoom=room;showChatRooms=true }.padding(horizontal=16.dp,vertical=12.dp),
                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),contentAlignment=Alignment.Center) {
                                    Icon(Icons.Filled.People, "دردشة جماعية", tint=MaterialTheme.colorScheme.onPrimaryContainer, modifier=Modifier.size(27.dp))
                                }
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Text(roomValue(room,"title"), fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    Text(if(roomValue(room,"status")=="INVITED") "دعوة إلى دردشة جماعية" else roomValue(room,"last_message").ifBlank{"دردشة جماعية"},
                                        color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                                if(entry.first>0L) Text(TimeUtils.relativeFromNow(entry.first),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            PullRefreshIndicator(refreshing,pullRefreshState,Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
fun TopBarSection(
    unreadCount: Int,
    onOpenProfile: () -> Unit,
    onNotifications: () -> Unit,
    onSettings: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "المراسلات",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "إعدادات الرسائل والنشاط",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onNotifications) {
            Box {
                Icon(
                    Icons.Outlined.Notifications,
                    contentDescription = "الإشعارات",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(17.dp)
                            .background(BadgeRed, CircleShape)
                            .align(Alignment.TopEnd),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (unreadCount > 99) "99+" else unreadCount.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
fun SearchBarSection(
    search: String,
    onSearchChange: (String) -> Unit,
    onSearchClick: () -> Unit
) {
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text("ابحث عن محادثة أو محتوى رسالة...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث", tint = MaterialTheme.colorScheme.onSurface) },
        trailingIcon = { if(search.isNotEmpty()) IconButton(onClick={onSearchChange("")}){Icon(Icons.Default.Close,contentDescription="مسح البحث")} },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun NotificationBanner(
    onDismiss: () -> Unit,
    onEnable: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ابق على اتصال دائم", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("فعل إشعارات الرسائل لتصللك فوراً", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Button(
                onClick = onEnable,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("تفعيل الإشعارات", color = Color.White, fontSize = 12.sp)
            }
        }
        
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatListItem(
    conversation: Conversation,
    presenceViewModel: PresenceViewModel,
    onClick: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onLongClick: () -> Unit = {},
    draft: String? = null,
    onSwipe: ()->Unit = onLongClick
) {
    val participant = conversation.participant
    val muted = conversation.mutedLocally
    val currentSwipe by rememberUpdatedState(onSwipe)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .pointerInput(conversation.id,selectionMode){var drag=0f;detectHorizontalDragGestures(onDragStart={drag=0f},onHorizontalDrag={change,amount->drag+=amount;if(kotlin.math.abs(drag)>24f)change.consume()},onDragEnd={if(!selectionMode&&kotlin.math.abs(drag)>72.dp.toPx())currentSwipe()},onDragCancel={drag=0f})}
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            OnlineAvatar(
                userId = participant.id,
                imageUrl = participant.avatarUri,
                size = 48.dp,
                fallbackInitials = initialsOf(participant.displayName),
                presenceViewModel = presenceViewModel
            )
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(
                text = participant.displayName,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp, maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.weight(1f,fill=false)
            )
            if(conversation.pinnedLocally) Text("📌",fontSize=12.sp)
            if(muted) Text("🔕",fontSize=12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = draft?.let{"مسودة: "+it} ?: conversation.lastMessagePreview.ifBlank { "..." },
                    color = if(draft!=null)MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface.copy(alpha=if(conversation.unreadCount>0)1f else 0.82f),
                    fontWeight = if(conversation.unreadCount>0)FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = null)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = TimeUtils.relativeFromNow(conversation.lastTimestamp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (conversation.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}


@Composable
private fun NotesSection(
    notes: List<UserNote>,
    currentUserId: String?,
    onMyNoteClick: () -> Unit,
    onNoteClick: (UserNote) -> Unit
) {
    val ordered = notes.filterNot { it.userId == currentUserId } 
        .let { others -> listOfNotNull(notes.firstOrNull { it.userId == currentUserId }) + others }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("الملاحظات", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("ملاحظات مؤقتة", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "my-note") {
                NoteAvatar(
                    title = ordered.firstOrNull { it.userId == currentUserId }?.displayName ?: "ملاحظتك",
                    note = ordered.firstOrNull { it.userId == currentUserId }?.note.orEmpty(),
                    avatarUrl = ordered.firstOrNull { it.userId == currentUserId }?.avatarUrl,
                    isMine = true,
                    onClick = onMyNoteClick
                )
            }
            items(ordered.filterNot { it.userId == currentUserId }.distinctBy { it.userId }, key = { "note:${it.userId}" }) { entry ->
                NoteAvatar(
                    title = entry.displayName,
                    note = entry.note,
                    avatarUrl = entry.avatarUrl,
                    isMine = false,
                    onClick = { onNoteClick(entry) }
                )
            }
        }
    }
}

@Composable
private fun NoteAvatar(
    title: String,
    note: String,
    avatarUrl: String?,
    isMine: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.width(76.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.height(66.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (note.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(43.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = note,
                        color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (isMine) {
                Box(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(40.dp)
                        .clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+ اكتب ملاحظة", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(if (isMine) 2.dp else 1.dp, if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(model = avatarUrl, contentDescription = title, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Text(title.take(1).ifBlank { "N" }, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (isMine) "ملاحظتك" else title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
