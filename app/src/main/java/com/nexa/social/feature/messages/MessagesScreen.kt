package com.nexa.social.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.shadow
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
import com.nexa.social.ui.components.nexaGradient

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

@OptIn(ExperimentalMaterialApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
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
    onFullscreenOverlay: (Boolean) -> Unit = {},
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
    LaunchedEffect(showChatRooms) { onFullscreenOverlay(showChatRooms) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onFullscreenOverlay(false) } }
    var showComposeMenu by rememberSaveable { mutableStateOf(false) }
    var showNewChat by rememberSaveable { mutableStateOf(false) }
    var createRoomFirst by rememberSaveable { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showRestricted by rememberSaveable { mutableStateOf(false) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    val requestCount by viewModel.requestCount.collectAsStateWithLifecycle()
    val unreadChatsCount by viewModel.unreadConversationsCount.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val pullRefreshState=rememberPullRefreshState(refreshing,viewModel::refreshInbox)
    val online by viewModel.online.collectAsStateWithLifecycle(initialValue=true)
    val accountId by viewModel.accountId.collectAsStateWithLifecycle()
    var searchExpanded by rememberSaveable(accountId){mutableStateOf(false)}
    val context=androidx.compose.ui.platform.LocalContext.current
    val draftStore=remember(context.applicationContext){ChatLocalPreferences(context.applicationContext)}
    val lockedIds = remember(accountId, conversations) {
        val uid = accountId ?: return@remember emptySet<String>()
        conversations.filter { draftStore.isLocked(uid, it.id) }.map { it.id }.toSet()
    }
    val drafts by androidx.compose.runtime.produceState<Map<String,String>>(emptyMap(),accountId,conversations){value=emptyMap();val uid=accountId;if(uid!=null)value=conversations.take(150).mapNotNull{c->draftStore.read(uid,c.id).takeIf{it.isNotBlank()}?.let{c.id to it}}.toMap()}
    var selectedConversationIds by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(emptySet<String>()) }
    var bulkActionMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showDeleteChoice by rememberSaveable { mutableStateOf(false) }
    var showConversationActions by rememberSaveable { mutableStateOf(false) }
    var actionConversationId by rememberSaveable { mutableStateOf<String?>(null) }
    var noteDraft by rememberSaveable { mutableStateOf("") }
    var noteVisibility by rememberSaveable { mutableStateOf("FOLLOWING") }
    var noteDuration by rememberSaveable { mutableStateOf(24) }
    var selectedNote by remember(accountId) { mutableStateOf<UserNote?>(null) }
    var noteReply by rememberSaveable(accountId) { mutableStateOf("") }
    var noteInteractionBusy by remember(accountId){mutableStateOf(false)}
    var noteInteractionStatus by remember(accountId){mutableStateOf("")}
    LaunchedEffect(accountId){showNotesEditor=false;noteDraft="";viewModel.setSearch("")}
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
        if (showChatRooms) {
            ChatRoomsPanel(
                call = viewModel::chatExtended,
                contacts = conversations,
                onDismiss = { showChatRooms = false; selectedRoom = null; createRoomFirst = false },
                initialRoom = selectedRoom,
                startCreating = createRoomFirst
            )
            return@CompositionLocalProvider
        }
        if (showNewChat) NewDirectChatDialog(accountId, onDismiss = { showNewChat = false }, onOpen = { id -> showNewChat = false; onOpenConversation(id) })
        if (showComposeMenu) {
            androidx.compose.material3.ModalBottomSheet(onDismissRequest = { showComposeMenu = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("بدء محادثة جديدة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                    Surface(
                        onClick = { showComposeMenu = false; showNewChat = true },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape).background(nexaGradient(101L)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Edit, null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("محادثة فردية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("اختر صديقاً وابدأ المراسلة المباشرة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Surface(
                        onClick = { showComposeMenu = false; selectedRoom = null; createRoomFirst = true; showChatRooms = true },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape).background(nexaGradient(202L)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Groups, null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("دردشة جماعية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("أنشئ مجموعة وادعُ أعضاءك في مكان واحد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (showConversationActions && actionConversationId != null) {
            val target = conversations.firstOrNull { it.id == actionConversationId }
            if (target != null) {
                fun closeActions() { showConversationActions = false; actionConversationId = null }
                androidx.compose.material3.ModalBottomSheet(onDismissRequest = ::closeActions) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            com.nexa.social.ui.components.NexaAvatar(target.participant.displayName, target.participant.avatarUri, size = 46.dp)
                            Column(Modifier.weight(1f)) {
                                Text(target.participant.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${target.participant.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider(Modifier.padding(bottom = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        TextButton(onClick = { viewModel.setPinned(target.id, !target.pinnedLocally); closeActions() }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Filled.PushPin, null, tint = MaterialTheme.colorScheme.primary)
                                Text(if (target.pinnedLocally) "إلغاء التثبيت" else "تثبيت المحادثة", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(onClick = { viewModel.setMuted(target.id, !target.mutedLocally); closeActions() }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.AutoMirrored.Filled.VolumeOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (target.mutedLocally) "إلغاء الكتم" else "كتم المحادثة", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(onClick = { viewModel.markRead(target.id); closeActions() }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Filled.DoneAll, null, tint = MaterialTheme.colorScheme.primary)
                                Text("تحديد كمقروءة", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(onClick = { viewModel.archiveConversations(setOf(target.id), !target.archivedLocally) { ok -> bulkActionMessage = if (ok) "تم تحديث الأرشفة" else "تعذرت الأرشفة" }; closeActions() }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Outlined.Star, null, tint = MaterialTheme.colorScheme.secondary)
                                Text(if (target.archivedLocally) "استعادة من الأرشيف" else "أرشفة المحادثة", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(onClick = { selectedConversationIds = setOf(target.id); selectionMode = true; closeActions(); showDeleteChoice = true }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.error)
                                Text("حذف المحادثة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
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
        selectedNote?.let { note ->
            AlertDialog(onDismissRequest={if(!noteInteractionBusy){selectedNote=null;noteReply=""}},
                title={Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    NotePortrait(note.displayName,note.avatarUrl,44.dp)
                    Column(Modifier.weight(1f)){Text(note.displayName,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold);Text("@"+note.username,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                }},
                text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(note.note,style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurface)
                            Text(noteRemaining(note),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                        listOf("❤️","😂","🔥","👏","😍").forEach{emoji->
                            Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.size(43.dp).clip(CircleShape).clickable(enabled=!noteInteractionBusy){
                                noteInteractionBusy=true;noteInteractionStatus=""
                                viewModel.interactWithNote(note.userId,"REACTION",emoji){ok->noteInteractionBusy=false;noteInteractionStatus=if(ok)"تم إرسال التفاعل" else "تعذر إرسال التفاعل"}
                            }){Box(contentAlignment=Alignment.Center){Text(emoji,fontSize=21.sp)}}
                        }
                    }
                    OutlinedTextField(value=noteReply,onValueChange={noteReply=it.take(200)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),placeholder={Text("ردّ على الملاحظة")},maxLines=3,enabled=!noteInteractionBusy)
                    if(noteInteractionBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(noteInteractionStatus.isNotBlank())Text(noteInteractionStatus,color=MaterialTheme.colorScheme.onSurface)
                }},confirmButton={Button(enabled=noteReply.isNotBlank()&&!noteInteractionBusy,onClick={
                    noteInteractionBusy=true;viewModel.interactWithNote(note.userId,"REPLY",noteReply){ok->noteInteractionBusy=false;if(ok){noteReply="";selectedNote=null}else noteInteractionStatus="تعذر إرسال الرد"}
                }){Text("إرسال الرد")}},dismissButton={TextButton(enabled=!noteInteractionBusy,onClick={selectedNote=null;noteReply=""}){Text("إغلاق")}})
        }
        if(showNotesEditor){
            AlertDialog(onDismissRequest={if(!noteSaving){showNotesEditor=false;viewModel.clearNoteError()}},
                title={Text("ملاحظتك",fontWeight=FontWeight.Bold)},
                text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("شارك فكرة قصيرة مع الجمهور الذي تختاره.",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value=noteDraft,onValueChange={noteDraft=it.take(60)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),placeholder={Text("بماذا تفكر؟")},supportingText={Text("${noteDraft.length}/60")},maxLines=4,enabled=!noteSaving)
                    Text("الجمهور",fontWeight=FontWeight.SemiBold)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        listOf("FOLLOWING" to "من تتابعهم","FOLLOWERS" to "المتابعون","EVERYONE" to "الجميع").forEach{(code,label)->FilterChip(selected=noteVisibility==code,onClick={noteVisibility=code},label={Text(label)},enabled=!noteSaving)}
                    }
                    Text("مدة الظهور",fontWeight=FontWeight.SemiBold)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        listOf(1,6,12,24,48).forEach{hours->FilterChip(selected=noteDuration==hours,onClick={noteDuration=hours},label={Text("$hours س")},enabled=!noteSaving)}
                    }
                    if(noteSaving)LinearProgressIndicator(Modifier.fillMaxWidth())
                    noteError?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
                }},confirmButton={Button(enabled=!noteSaving&&noteDraft.isNotBlank(),onClick={viewModel.saveNote(noteDraft,noteVisibility,noteDuration){if(it)showNotesEditor=false}}){Text(if(noteSaving)"جارٍ الحفظ…" else "مشاركة")}},
                dismissButton={Row{if(myNote.isNotBlank())TextButton(enabled=!noteSaving,onClick={viewModel.saveNote(""){if(it){noteDraft="";showNotesEditor=false}}}){Text("حذف",color=MaterialTheme.colorScheme.error)};TextButton(enabled=!noteSaving,onClick={showNotesEditor=false;viewModel.clearNoteError()}){Text("إلغاء")}}})
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showComposeMenu=true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "إنشاء محادثة أو دردشة جماعية", tint = MaterialTheme.colorScheme.onPrimary)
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
                        onSettings = onNotificationSettings,
                        onSearchClick={searchExpanded=!searchExpanded;if(!searchExpanded)viewModel.setSearch("")}
                    )
                }
                if(!online)item{Text("دون اتصال • عرض المحادثات المحمّلة",color=MaterialTheme.colorScheme.onSurface,modifier=Modifier.padding(horizontal=16.dp,vertical=4.dp),fontSize=12.sp)}
                if(searchExpanded || search.isNotBlank()) item {
                    SearchBarSection(
                        search = search,
                        onSearchChange = viewModel::setSearch,
                        onSearchClick = {searchExpanded=false;viewModel.setSearch("")}
                    )
                }

                item {
                    val pillShape = RoundedCornerShape(20.dp)
                    val chipColors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    val chipBorder = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = false,
                        borderColor = Color.Transparent,
                        selectedBorderColor = Color.Transparent
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = !showRestricted && !showArchived && !unreadOnly && !pinnedOnly,
                                onClick = { showRestricted = false; showArchived = false; unreadOnly = false; pinnedOnly = false },
                                label = { Text("الكل", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = unreadOnly,
                                onClick = { showRestricted = false; showArchived = false; unreadOnly = true; pinnedOnly = false },
                                label = { Text(if (unreadChatsCount > 0) "غير مقروءة ($unreadChatsCount)" else "غير مقروءة", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showChatRooms = true },
                                leadingIcon = { Icon(Icons.Filled.Groups, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("المجموعات", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onOpenFriends,
                                label = { Text(if (requestCount > 0) "الطلبات ($requestCount)" else "الطلبات", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = pinnedOnly,
                                onClick = { showRestricted = false; showArchived = false; unreadOnly = false; pinnedOnly = true },
                                label = { Text("المثبتة", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onOpenSaved,
                                label = { Text("المميزة", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = showRestricted,
                                onClick = { showRestricted = true; showArchived = false; unreadOnly = false; pinnedOnly = false },
                                label = { Text("المقيّدة", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                        item {
                            FilterChip(
                                selected = showArchived,
                                onClick = { showRestricted = false; showArchived = true; unreadOnly = false; pinnedOnly = false },
                                label = { Text("المؤرشفة", fontWeight = FontWeight.Medium) },
                                shape = pillShape,
                                colors = chipColors,
                                border = chipBorder
                            )
                        }
                    }
                    if (selectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(onClick = {
                                selectionMode = false
                                selectedConversationIds = emptySet()
                                bulkActionMessage = null
                            }) { Text("إلغاء") }
                            if (displayedConversations.isNotEmpty()) {
                                val allIds = displayedConversations.map { it.id }.toSet()
                                val allSelected = selectedConversationIds.containsAll(allIds)
                                TextButton(onClick = {
                                    selectedConversationIds = if (allSelected) emptySet() else allIds
                                }) { Text(if (allSelected) "إلغاء الكل" else "تحديد الكل") }
                            }
                            if (selectedConversationIds.isNotEmpty()) {
                                Text("${selectedConversationIds.size} محددة", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                TextButton(onClick = {
                                    viewModel.markConversationsRead(selectedConversationIds) { ok ->
                                        bulkActionMessage = if (ok) "تم تحديد الدردشات كمقروءة" else "تعذر تحديث حالة القراءة"
                                        if (ok) { selectionMode = false; selectedConversationIds = emptySet() }
                                    }
                                }) { Text("مقروءة") }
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
                    }
                    if (bulkActionMessage != null) {
                        Text(bulkActionMessage.orEmpty(), modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                if (!showRestricted && !showArchived && !unreadOnly && !pinnedOnly && !selectionMode && search.isBlank() && !searchExpanded) item {
                    NotesSection(
                        notes = notes,
                        currentUserId = accountId,
                        onMyNoteClick = {
                            noteDraft = myNote
                            val own = notes.firstOrNull { it.userId == accountId }
                            noteVisibility = own?.visibility ?: "FOLLOWING"; noteDuration = own?.durationHours ?: 24
                            viewModel.clearNoteError()
                            showNotesEditor = true
                        },
                        onNoteClick = { noteReply = ""; noteInteractionStatus = ""; selectedNote = it }
                    )
                }
                if (refreshing) item {
                    androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (!selectionMode && inbox.isNotEmpty()) item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when {
                                showRestricted -> "المحادثات المقيّدة"
                                showArchived -> "المحادثات المؤرشفة"
                                unreadOnly -> "غير المقروءة"
                                pinnedOnly -> "المثبتة"
                                else -> "الدردشات"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (unreadChatsCount > 0 && !showRestricted && !showArchived) {
                                TextButton(
                                    onClick = {
                                        val unreadIds = conversations.filter { it.unreadCount > 0 }.map { it.id }.toSet()
                                        if (unreadIds.isNotEmpty()) {
                                            viewModel.markConversationsRead(unreadIds) { ok ->
                                                bulkActionMessage = if (ok) "تم تحديد الكل كمقروءة" else "تعذر تحديث حالة القراءة"
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("قراءة الكل", fontSize = 12.sp)
                                }
                            }
                            TextButton(
                                onClick = {
                                    selectionMode = true
                                    selectedConversationIds = emptySet()
                                    bulkActionMessage = null
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text("تحديد", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (inbox.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (search.isNotBlank()) Icons.Default.Search else Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = when {
                                    search.isNotBlank() -> "لا توجد نتائج مطابقة"
                                    showRestricted -> "لا توجد محادثات مقيّدة"
                                    showArchived -> "لا توجد دردشات مؤرشفة"
                                    unreadOnly -> "لا توجد رسائل غير مقروءة"
                                    pinnedOnly -> "لا توجد محادثات مثبتة"
                                    else -> "لا توجد رسائل حالياً"
                                },
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (search.isBlank() && !showRestricted && !showArchived && !unreadOnly && !pinnedOnly) {
                                Text(
                                    text = "ابدأ محادثة فردية أو أنشئ دردشة جماعية مع أصدقائك.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { showComposeMenu = true },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("بدء محادثة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(inbox, key = { entry -> entry.second?.let { "dm:"+it.id } ?: "room:"+roomValue(entry.third!!,"id") }) { entry ->
                        val conversation = entry.second
                        val room = entry.third
                        if (conversation != null) {
                            val isLocked = conversation.id in lockedIds
                            ChatListItem(
                                conversation = if (isLocked) conversation.copy(lastMessagePreview = "🔒 محادثة مقفلة") else conversation,
                                draft = if (isLocked) null else drafts[conversation.id],
                                onSwipe = { actionConversationId = conversation.id; showConversationActions = true },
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
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                            )
                        } else if (room != null) {
                            val roomTitle = roomValue(room, "title")
                            val isInvited = roomValue(room, "status") == "INVITED"
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedRoom = room; showChatRooms = true }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(nexaGradient(roomTitle.hashCode().toLong())),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Groups,
                                        contentDescription = "دردشة جماعية",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            roomTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                "مجموعة",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isInvited) "دعوة إلى دردشة جماعية" else roomValue(room, "last_message").ifBlank { "دردشة جماعية" },
                                        color = if (isInvited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isInvited) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (entry.first > 0L) {
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            TimeUtils.relativeFromNow(entry.first),
                                            fontSize = 11.sp,
                                            color = if (isInvited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isInvited) {
                                            Box(
                                                Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                            )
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
    onSettings: () -> Unit = {},
    onSearchClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "الدردشات",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                    .clickable(onClick = onSearchClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "بحث المحادثات",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Box(modifier = Modifier.size(40.dp)) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .clickable(onClick = onNotifications),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Notifications,
                        contentDescription = "الإشعارات",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-3).dp)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(BadgeRed)
                            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (unreadCount > 99) "99+" else unreadCount.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "إعدادات الرسائل والنشاط",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SearchBarSection(search:String,onSearchChange:(String)->Unit,onSearchClick:()->Unit){
    val focus=remember{FocusRequester()}
    LaunchedEffect(Unit){focus.requestFocus()}
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp).height(44.dp)
        .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .border(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.4f),RoundedCornerShape(16.dp))
        .padding(start=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Icon(Icons.Default.Search,null,modifier=Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurface)
        BasicTextField(value=search,onValueChange=onSearchChange,singleLine=true,modifier=Modifier.weight(1f).focusRequester(focus),
            textStyle=MaterialTheme.typography.bodyMedium.copy(color=MaterialTheme.colorScheme.onSurface),
            cursorBrush=SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox={inner->Box{if(search.isBlank())Text("ابحث عن محادثة أو رسالة",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);inner()}})
        IconButton(onClick=onSearchClick,modifier=Modifier.size(44.dp)){Icon(Icons.Default.Close,"إغلاق البحث",modifier=Modifier.size(18.dp))}
    }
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
                Text("تفعيل الإشعارات", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp)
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            OnlineAvatar(
                userId = participant.id,
                imageUrl = participant.avatarUri,
                size = 54.dp,
                fallbackInitials = initialsOf(participant.displayName),
                presenceViewModel = presenceViewModel
            )
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(
                    text = participant.displayName,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (conversation.unreadCount > 0) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 16.sp, maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.weight(1f,fill=false)
                )
                if (conversation.pinnedLocally) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = "مثبتة",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (muted) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "مكتومة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = draft?.let { "مسودة: $it" } ?: conversation.lastMessagePreview.ifBlank { "..." },
                    color = when {
                        draft != null -> MaterialTheme.colorScheme.tertiary
                        conversation.unreadCount > 0 -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = null)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = TimeUtils.relativeFromNow(conversation.lastTimestamp),
                color = if (conversation.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 12.sp
            )
            if (conversation.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 22.dp, minHeight = 20.dp)
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}


@Composable
private fun noteRemaining(note:UserNote):String{
    var now by remember(note.expiresAt){mutableStateOf(java.time.Instant.now())}
    LaunchedEffect(note.expiresAt){while(true){kotlinx.coroutines.delay(60000);now=java.time.Instant.now()}}
    val end=runCatching{java.time.Instant.parse(note.expiresAt.orEmpty())}.getOrNull()?:return "ملاحظة مؤقتة"
    val minutes=java.time.Duration.between(now,end).toMinutes()
    return when{end<=now->"انتهت";minutes<1->"أقل من دقيقة";minutes<60->"متبقي $minutes د";else->"متبقي ${minutes/60} س"}
}

@Composable
private fun NotePortrait(title: String, url: String?, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(nexaGradient(title.hashCode().toLong())),
        contentAlignment = Alignment.Center
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(url, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(
                initialsOf(title),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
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
    var now by remember { mutableStateOf(java.time.Instant.now()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60000); now = java.time.Instant.now() } }
    val active = notes.filter { note ->
        runCatching { java.time.Instant.parse(note.expiresAt.orEmpty()).isAfter(now) }.getOrDefault(true)
    }
    val own = active.firstOrNull { it.userId == currentUserId }
    val others = active.filterNot { it.userId == currentUserId }.distinctBy { it.userId }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (currentUserId != null) item(key = "my-note") { NoteAvatar(own, true, onMyNoteClick) }
        items(others, key = { "note:" + it.userId }) { note -> NoteAvatar(note, false) { onNoteClick(note) } }
    }
}

@Composable
private fun NoteAvatar(note: UserNote?, isMine: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val bubbleText = note?.note?.takeIf { it.isNotBlank() } ?: if (isMine) "ملاحظة؟" else ""
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(76.dp)
                .height(82.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .align(Alignment.BottomCenter)
                    .border(
                        width = if (note != null || isMine) 2.dp else 1.dp,
                        color = if (note != null && !isMine) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                NotePortrait(note?.displayName ?: "أنا", note?.avatarUrl, 58.dp)
            }
            if (isMine) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-1).dp)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (note == null) Icons.Default.Add else Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (bubbleText.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .heightIn(max = 32.dp)
                        .shadow(2.dp, RoundedCornerShape(12.dp), clip = false),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isMine && note == null) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp
                ) {
                    Text(
                        text = bubbleText,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = if (isMine && note == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (note != null) FontWeight.Medium else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (isMine) "ملاحظتك" else note?.displayName.orEmpty(),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
