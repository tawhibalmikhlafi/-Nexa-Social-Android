package com.nexa.social.feature.messages

import android.Manifest
import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.widget.MediaController
import android.widget.VideoView
import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.domain.model.Message
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.ui.components.AccountRequiredBanner
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaBottomSheet
import com.nexa.social.ui.components.NexaOptionRow
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.OnlineAvatar
import com.nexa.social.ui.components.SheetTitle
import com.nexa.social.ui.components.initialsOf
import com.nexa.social.ui.components.rememberImagePicker
import com.nexa.social.ui.theme.NexaRadius
import com.nexa.social.ui.theme.NexaSpacing
import java.util.Calendar

private val reactionChoices = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/** Consecutive messages from the same sender within this window share a bubble group. */
private const val MESSAGE_GROUP_WINDOW_MS = 5 * 60_000L

@Composable
private fun ConversationTopBar(
    peer: UserSummary,
    presenceViewModel: PresenceViewModel,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onInfo: () -> Unit,
    onExtras: (() -> Unit)? = null
) {
    NexaTopBar(
        title = peer.displayName,
        onBack = onBack,
        titleContent = { Box(Modifier.clickable(onClick = onInfo)) { ConversationHeader(peer, presenceViewModel) } },
        actions = {
            if (onExtras != null) {
                Surface(
                    onClick = onExtras,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "الاستطلاعات والرسائل المؤقتة", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            Surface(
                onClick = onSearch,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.chat_search_title), modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = onInfo,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "معلومات المحادثة", modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
    )
}

internal fun formatChatLastSeen(timestamp:Long,now:java.time.Instant,zone:java.time.ZoneId=java.time.ZoneId.systemDefault()):String {
    val local=java.time.Instant.ofEpochMilli(timestamp).atZone(zone)
    val today=now.atZone(zone).toLocalDate()
    val time=local.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a",java.util.Locale.forLanguageTag("ar")))
    return when(local.toLocalDate()){
        today->"آخر ظهور اليوم، $time"
        today.minusDays(1)->"آخر ظهور أمس، $time"
        else->"آخر ظهور "+local.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy",java.util.Locale.US))+"، "+time
    }
}

@Composable
private fun ConversationHeader(peer: UserSummary, presenceViewModel: PresenceViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OnlineAvatar(
            userId = peer.id,
            imageUrl = peer.avatarUri,
            size = 36.dp,
            fallbackInitials = initialsOf(peer.displayName),
            presenceViewModel = presenceViewModel
        )
        Spacer(Modifier.width(NexaSpacing.sm))
        Column {
            Text(
                text = peer.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val presenceFlow=remember(peer.id,presenceViewModel){presenceViewModel.lastSeenFor(peer.id)}
            val presence by presenceFlow.collectAsStateWithLifecycle(initialValue=com.nexa.social.domain.repository.ChatPresence())
            var clock by remember { mutableStateOf(java.time.Instant.now()) }
            LaunchedEffect(Unit){while(true){kotlinx.coroutines.delay(30_000);clock=java.time.Instant.now()}}
            val lastSeen=presence.lastSeen?.let{formatChatLastSeen(it,clock)}
            if(presence.online||lastSeen!=null){
                Text(text=if(presence.online)"متصل الآن" else lastSeen.orEmpty(),
                    style=MaterialTheme.typography.labelSmall,
                    maxLines=1,overflow=TextOverflow.Ellipsis,
                    color=if(presence.online)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ConversationScreen(
    conversationId: String,
    onBack: () -> Unit,
    viewModel: ConversationViewModel = viewModel(
        factory = ConversationViewModel.factory(conversationId),
        key = conversationId
    ),
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory)
) {
    val lockAccount by viewModel.accountId.collectAsStateWithLifecycle()
    val lockContext=LocalContext.current
    val lockPrefs=remember(lockContext.applicationContext){ChatLocalPreferences(lockContext.applicationContext)}
    var locked by remember(lockAccount,conversationId){mutableStateOf(lockAccount?.let{lockPrefs.isLocked(it,conversationId)}?:false)}
    var unlocked by remember(lockAccount,conversationId){mutableStateOf(false)}
    var lockAction by remember{mutableStateOf(false)}
    val authenticate=rememberChatAuthentication {
        lockAccount?.let{uid->if(lockAction){locked=!locked;lockPrefs.setLocked(uid,conversationId,locked);unlocked=!locked}else unlocked=true}
        lockAction=false
    }
    val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner,locked){val observer=androidx.lifecycle.LifecycleEventObserver{_,event->if(event==androidx.lifecycle.Lifecycle.Event.ON_STOP&&locked)unlocked=false};lifecycleOwner.lifecycle.addObserver(observer);onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}}
    if(lockAccount==null){Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){NexaTopBar(title="المحادثة",onBack=onBack);CircularProgressIndicator()};return}
    if(locked&&!unlocked){Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){NexaTopBar(title="محادثة مقفلة",onBack=onBack);Spacer(Modifier.height(32.dp));Text("🔒",fontSize=40.sp);Text("تحقق من هويتك لعرض المحادثة");TextButton(onClick={lockAction=false;authenticate()}){Text("فتح المحادثة")}};return}
    ConversationContent(conversationId,onBack,viewModel,presenceViewModel,locked,onToggleLock={lockAction=true;authenticate()})
}

@Composable private fun ConversationContent(conversationId:String,onBack:()->Unit,viewModel:ConversationViewModel,presenceViewModel:PresenceViewModel,locked:Boolean,onToggleLock:()->Unit){
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val accountCanSend by viewModel.canSend.collectAsStateWithLifecycle()
    val safety = com.nexa.social.core.ui.rememberAppContainer().safetyRepository
    val blockedIds by remember(safety){safety.observeBlockedIds()}.collectAsStateWithLifecycle(initialValue=emptySet())
    val isBlocked = conversation?.participant?.id?.let { it in blockedIds } == true
    val canSend = accountCanSend && !isBlocked
    val isRemote by viewModel.isRemote.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val accountId by viewModel.accountId.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val attachmentUrls by viewModel.attachmentUrls.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle(initialValue=true)
    val peerActivity by viewModel.peerActivity.collectAsStateWithLifecycle()
    val loadingOlder by viewModel.loadingOlder.collectAsStateWithLifecycle()
    val hasOlder by viewModel.hasOlder.collectAsStateWithLifecycle()
    var input by rememberSaveable(conversationId,accountId) { mutableStateOf("") }
    var attachmentUri by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var attachmentKind by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable(conversationId) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(conversationId) { mutableStateOf("") }
    var activeMatchId by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var draftBeforeEdit by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var mediaViewerId by remember(conversationId,accountId) { mutableStateOf<String?>(null) }
    val mediaLoading by viewModel.attachmentLoading.collectAsStateWithLifecycle()
    val mediaFailed by viewModel.attachmentFailed.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<Message?>(null) }
    var editingId by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var replyId by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var showInfo by remember { mutableStateOf(false) }
    var showSchedule by remember{mutableStateOf(false)}
    var showExtras by remember{mutableStateOf(false)}
    var translateText by remember{mutableStateOf<String?>(null)}
    var transcriptionMessage by remember{mutableStateOf<Message?>(null)}
    var showStickerPicker by remember{mutableStateOf(false)}
    var shareKind by remember{mutableStateOf<String?>(null)}
    var selectedIds by remember{mutableStateOf<Set<String>>(emptySet())}
    var selectBusy by remember{mutableStateOf(false)}
    var confirmSelectionDelete by remember{mutableStateOf(false)}
    BackHandler(enabled=selectedIds.isNotEmpty()){if(!selectBusy)selectedIds=emptySet()}
    var forwardMessage by remember{mutableStateOf<Message?>(null)}
    var forwardBusy by remember{mutableStateOf(false)}
    var forwardError by remember{mutableStateOf("")}
    val forwardTargets by viewModel.forwardTargets.collectAsStateWithLifecycle()
    var pinnedId by rememberSaveable(conversationId,accountId) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    fun finishEditing() {
        editingId = null
        input = draftBeforeEdit.orEmpty()
        draftBeforeEdit = null
    }

    fun closeSearch() {
        searchOpen = false
        searchQuery = ""
        activeMatchId = null
    }

    BackHandler(enabled = searchOpen) { closeSearch() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val chatAudio = rememberChatAudio()
    val localPrefs = remember(context.applicationContext){ChatLocalPreferences(context.applicationContext)}
    val accountKey = accountId
    var chatTheme by rememberSaveable(conversationId,accountId){mutableStateOf("BLUE")}
    val darkChat=MaterialTheme.colorScheme.background.luminance()<0.5f
    val palette=chatPalette(chatTheme,darkChat)
    var draftLoaded by remember(conversationId,accountKey){mutableStateOf(false)}
    LaunchedEffect(accountKey,conversationId){
        if(accountKey!=null){if(input.isBlank())input=localPrefs.read(accountKey,conversationId);pinnedId=localPrefs.pinned(accountKey,conversationId);chatTheme=localPrefs.theme(accountKey,conversationId);draftLoaded=true}
    }
    LaunchedEffect(accountKey,conversationId,input,editingId,draftLoaded){if(accountKey!=null&&draftLoaded&&editingId==null){localPrefs.write(accountKey,conversationId,input)}}
    LaunchedEffect(accountKey,conversationId,pinnedId,draftLoaded){if(accountKey!=null&&draftLoaded)localPrefs.setPinned(accountKey,conversationId,pinnedId)}
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var shareActivity by rememberSaveable(conversationId,accountId){mutableStateOf(false)}
    LaunchedEffect(accountId){accountId?.let{shareActivity=localPrefs.shareActivity(it,conversationId)}}
    var lastInputAt by remember(conversationId){mutableStateOf(0L)}
    LaunchedEffect(isRemote,online,shareActivity,conversationId){
        if(isRemote&&online){while(true){val state=when{!shareActivity->"idle";isRecording&&!isRecordingPaused->"recording";input.isNotBlank()&&android.os.SystemClock.elapsedRealtime()-lastInputAt<5000->"typing";else->"idle"};viewModel.activity(state);delay(3500)}}
    }
    DisposableEffect(conversationId){onDispose{viewModel.clearActivity()}}
    var recordingSeconds by remember { mutableStateOf(0) }
    val recorderState = remember { mutableStateOf<MediaRecorder?>(null) }
    val recordingFile = remember { mutableStateOf<File?>(null) }

    // Do not retain an active microphone session across navigation or process recreation.
    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorderState.value?.stop() }
            runCatching { recorderState.value?.release() }
            recordingFile.value?.delete()
        }
    }

    fun startVoiceRecording() {
        // Private persistent storage keeps queued audio available after cache eviction.
        val directory = File(context.filesDir, "message_voice").apply { mkdirs() }
        val file = File(directory, "nexa-voice-${System.currentTimeMillis()}.m4a")
        runCatching {
            MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        }.onSuccess { recorder ->
            recorderState.value = recorder
            recordingFile.value = file
            recordingSeconds = 0
            isRecordingPaused = false
            isRecording = true
        }.onFailure { file.delete() }
    }

    fun finishVoiceRecording(send: Boolean) {
        val file = recordingFile.value
        runCatching { recorderState.value?.stop() }
        runCatching { recorderState.value?.release() }
        recorderState.value = null
        recordingFile.value = null
        isRecording = false
        isRecordingPaused = false
        recordingSeconds = 0
        if (send && file != null && file.exists() && file.length() > 0L) {
            attachmentUri=Uri.fromFile(file).toString()
            attachmentKind="audio"
        } else file?.delete()
    }

    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecording()
        else Toast.makeText(context, R.string.chat_voice_needs_permission, Toast.LENGTH_SHORT).show()
    }
    val pickAttachment = rememberImagePicker { uri ->
        if (uri != null) {
            attachmentUri = uri.toString()
            attachmentKind = "image"
        }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            attachmentUri = uri.toString()
            attachmentKind = "video"
        }
    }

    val pickGif=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){attachmentUri=uri.toString();attachmentKind="image"}}
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){attachmentUri=uri.toString();attachmentKind="file"}}
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){attachmentUri=uri.toString();attachmentKind="audio"}}
    val messages = conversation?.messages.orEmpty()
    val byId = remember(messages){messages.associateBy{it.id}}
    val replyTarget = replyId?.let{byId[it]}
    val pinnedMessage = pinnedId?.let{byId[it]}
    var unreadBoundary by rememberSaveable(conversationId){mutableStateOf<String?>(null)}
    LaunchedEffect(messages){if(unreadBoundary==null)unreadBoundary=messages.firstOrNull{!it.isMine&&!it.isRead}?.id}
    val showOlder = isRemote && messages.isNotEmpty() && hasOlder
    val messageOffset = if (showOlder) 1 else 0
    val computedSearch by produceState<Pair<String, List<String>>?>(null, messages, searchQuery, searchOpen) {
        if (!searchOpen || searchQuery.isBlank()) {
            value = null
        } else {
            val ids = withContext(Dispatchers.Default) {
                conversationMatchIds(
                    messages.asSequence().filterNot { it.isDeleted }.map { it.id to it.text }.toList(),
                    searchQuery,
                )
            }
            value = searchQuery to ids
        }
    }
    val searchPending = searchOpen && searchQuery.isNotBlank() && computedSearch?.first != searchQuery
    val matchIds = computedSearch?.takeIf { searchOpen && it.first == searchQuery }?.second.orEmpty()
    val matchPositions = remember(matchIds) { matchIds.withIndex().associate { it.value to it.index } }
    val selectedIndex = activeMatchId?.let { matchPositions[it] } ?: -1
    val farFromLatest by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last < layout.totalItemsCount - 2
        }
    }

    LaunchedEffect(searchOpen, matchIds, activeMatchId) {
        val active = activeMatchId
        if (searchOpen && (active == null || active !in matchPositions)) activeMatchId = matchIds.lastOrNull()
    }
    LaunchedEffect(searchOpen, activeMatchId) {
        val target = activeMatchId
        if (searchOpen && target != null) {
            val position = messages.indexOfFirst { it.id == target }
            if (position >= 0) listState.animateScrollToItem(position + messageOffset)
        }
    }

    LaunchedEffect(isRecording, isRecordingPaused) {
        while (isRecording && !isRecordingPaused) {
            delay(1_000)
            recordingSeconds += 1
        }
    }

    var lastVisibleMessageId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(messages.lastOrNull()?.id) {
        val newest = messages.lastOrNull()
        if (newest != null && newest.id != lastVisibleMessageId) {
            val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val nearBottom = lastVisibleIndex >= listState.layoutInfo.totalItemsCount - 3
            if (!searchOpen && (lastVisibleMessageId == null || nearBottom || newest.isMine)) {
                listState.animateScrollToItem(messages.lastIndex + messageOffset)
            }
        }
        lastVisibleMessageId = newest?.id
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding()
    ) {
        val peer = conversation?.participant
        if (peer != null) {
            ConversationTopBar(
                peer = peer,
                presenceViewModel = presenceViewModel,
                onBack = onBack,
                onSearch = { searchOpen = true },
                onInfo = { showInfo = true },
                onExtras = if (isRemote) ({ showExtras = true }) else null
            )
        } else {
            NexaTopBar(title = stringResource(R.string.chat_screen_title), onBack = onBack)
        }

        if(isBlocked) Text("هذا الحساب محظور. يمكنك إلغاء الحظر من معلومات المحادثة.", color=MaterialTheme.colorScheme.error, modifier=Modifier.padding(12.dp))
        if(selectedIds.isNotEmpty()){Surface(color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){Text("المحدد: "+selectedIds.size,modifier=Modifier.weight(1f));TextButton(enabled=!selectBusy,onClick={clipboard.setText(AnnotatedString(messages.filter{it.id in selectedIds}.joinToString("\n"){it.text}));selectedIds=emptySet()}){Text("نسخ")};TextButton(enabled=!selectBusy,onClick={confirmSelectionDelete=true}){Text("حذف")};IconButton(enabled=!selectBusy,onClick={selectedIds=emptySet()}){Icon(Icons.Filled.Close,contentDescription="إلغاء التحديد")}}}}
        if(online&&(peerActivity=="typing"||peerActivity=="recording")){Text(if(peerActivity=="typing")conversation?.participant?.displayName.orEmpty()+" يكتب الآن…" else conversation?.participant?.displayName.orEmpty()+" يسجل رسالة صوتية…",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium,modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp))}
        pinnedMessage?.let{p -> Surface(color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth()) { Row(Modifier.padding(horizontal=12.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable{val index=messages.indexOfFirst{it.id==p.id};if(index>=0)scope.launch{listState.animateScrollToItem(index+messageOffset)}}){Text("📌 رسالة مثبتة على هذا الجهاز",color=androidx.compose.ui.graphics.Color(0xFF80ACFF),style=MaterialTheme.typography.labelSmall);Text(p.text.ifBlank{p.attachmentName?:"مرفق"},maxLines=1,overflow=TextOverflow.Ellipsis)};IconButton(onClick={pinnedId=null}){Icon(Icons.Filled.Close,contentDescription="إلغاء التثبيت")}} } }
        if (searchOpen) {
            ConversationSearchPanel(
                query = searchQuery,
                onQueryChanged = { searchQuery = it; activeMatchId = null },
                onClose = ::closeSearch,
                selectedIndex = selectedIndex,
                count = matchIds.size,
                searching = searchPending,
                hasOlder = showOlder,
                loadingOlder = loadingOlder,
                onLoadOlder = viewModel::loadOlder,
                onPrevious = { activeMatchId = adjacentConversationMatch(matchIds, activeMatchId, -1) },
                onNext = { activeMatchId = adjacentConversationMatch(matchIds, activeMatchId, 1) },
            )
        }

        if(isRemote&&!online){Surface(color=MaterialTheme.colorScheme.surfaceVariant,modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(horizontal=12.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Text("دون اتصال • الرسائل المحمّلة متاحة والإرسال في قائمة الانتظار",modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelSmall);TextButton(onClick=viewModel::retrySync){Text("إعادة المحاولة")}}}}
        if (!isRemote) {
            LocalDataBanner(
                text = stringResource(R.string.conversation_local_notice),
                modifier = Modifier.padding(horizontal = NexaSpacing.lg)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = NexaSpacing.md,
                    end = NexaSpacing.md,
                    top = NexaSpacing.sm,
                    bottom = NexaSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showOlder) {
                    item(key = "load_older") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = viewModel::loadOlder, enabled = !loadingOlder) {
                                if (loadingOlder) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(stringResource(R.string.chat_load_older))
                                }
                            }
                        }
                    }
                }
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    val previous = messages.getOrNull(index - 1)
                    val next = messages.getOrNull(index + 1)
                    val newDay = previous == null || !sameDay(previous.timestamp, message.timestamp)
                    if (newDay) {
                        DateSeparator(timestamp = message.timestamp)
                    }
                    val joinsPrevious = previous != null &&
                        previous.senderId == message.senderId &&
                        !newDay &&
                        message.timestamp - previous.timestamp <= MESSAGE_GROUP_WINDOW_MS
                    val joinsNext = next != null &&
                        next.senderId == message.senderId &&
                        sameDay(next.timestamp, message.timestamp) &&
                        next.timestamp - message.timestamp <= MESSAGE_GROUP_WINDOW_MS
                    if(message.id==unreadBoundary) { Text("الرسائل الجديدة",modifier=Modifier.fillMaxWidth().padding(8.dp),color=MaterialTheme.colorScheme.primary,textAlign=androidx.compose.ui.text.style.TextAlign.Center,style=MaterialTheme.typography.labelMedium) }
                    MessageBubble(
                        message = message,
                        checked = message.id in selectedIds,
                        selecting = selectedIds.isNotEmpty(),
                        onSelect = {selectedIds=if(message.id in selectedIds)selectedIds-message.id else selectedIds+message.id},
                        quotedMessage = message.replyToMessageId?.let{byId[it]},
                        audio = chatAudio,
                        palette = palette,
                        onReply = { if(!message.isDeleted&&!message.isLocal){editingId?.let{finishEditing()};replyId=message.id} },
                        onJumpReply = { val index=messages.indexOfFirst{it.id==message.replyToMessageId};if(index>=0)scope.launch{listState.animateScrollToItem(index+messageOffset)}else if(showOlder)viewModel.loadOlder() },
                        attachmentUrl = attachmentUrls[message.id],
                        senderAvatarUrl = if (message.isMine) null else conversation?.participant?.avatarUri,
                        senderDisplayName = conversation?.participant?.displayName.orEmpty(),
                        currentUserId = currentUserId,
                        onOpenMedia = { chatAudio.player.pause();mediaViewerId = message.id },
                        mediaLoading = message.id in mediaLoading,
                        mediaFailed = message.id in mediaFailed,
                        onRetryMedia = { viewModel.retryMedia(message.id) },
                        isFirstInGroup = !joinsPrevious,
                        isSearchMatch = searchOpen && message.id in matchPositions,
                        isActiveMatch = searchOpen && activeMatchId == message.id,
                        isLastInGroup = !joinsNext,
                        onOpenActions = { if(selectedIds.isNotEmpty())selectedIds=selectedIds+message.id else selected = message },
                        onToggleReaction = { emoji -> viewModel.toggleReaction(message.id, emoji) },
                        onToggleStar = { viewModel.toggleStar(message.id, !message.isStarred) }
                    )
                }
            }

            if (conversation != null && messages.isEmpty() && !searchOpen) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(NexaSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(stringResource(R.string.chat_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.chat_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (farFromLatest && messages.isNotEmpty() && !searchOpen) {
                FloatingActionButton(
                    onClick = { scope.launch { listState.animateScrollToItem(messages.lastIndex + messageOffset) } },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(NexaSpacing.md),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.chat_jump_latest))
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm)
            ) {
                val failureText = failureMessage(failure)
                if (failureText != null) {
                    AccountRequiredBanner(text = failureText)
                    Spacer(Modifier.height(NexaSpacing.xs))
                }
                if (!canSend) {
                    AccountRequiredBanner(text = stringResource(R.string.messages_send_requires_account))
                    Spacer(Modifier.height(NexaSpacing.sm))
                }
                if (isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = NexaSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(if (isRecordingPaused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error))
                        Spacer(Modifier.width(NexaSpacing.sm))
                        Text(String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (isRecordingPaused) { runCatching { recorderState.value?.resume() }; isRecordingPaused = false } else { runCatching { recorderState.value?.pause() }; isRecordingPaused = true } }) {
                            Icon(if (isRecordingPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = stringResource(if (isRecordingPaused) R.string.chat_voice_resume else R.string.chat_voice_pause))
                        }
                        IconButton(onClick = { finishVoiceRecording(false) }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel)) }
                        FilledIconButton(onClick = { finishVoiceRecording(true) }) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.action_send)) }
                    }
                }
                if(replyId!=null && editingId==null){Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(10.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(start=10.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(if(replyTarget?.isMine==true)"رد على رسالتك" else "رد على "+conversation?.participant?.displayName.orEmpty(),color=androidx.compose.ui.graphics.Color(0xFF80ACFF),style=MaterialTheme.typography.labelMedium);Text(replyTarget?.text?.ifBlank{replyTarget.attachmentName?:"مرفق"}?:"رسالة سابقة",maxLines=1,overflow=TextOverflow.Ellipsis)};IconButton(onClick={replyId=null}){Icon(Icons.Filled.Close,contentDescription="إلغاء الرد")}}}}
                if(attachmentKind=="audio"&&attachmentUri!=null&&!isRecording){CompactChatAudio("voice-preview",attachmentUri,chatAudio,MaterialTheme.colorScheme.onSurface)}
                if (editingId != null || attachmentUri != null) {
                    val isEditing = editingId != null
                    val attachmentType = when (attachmentKind) {
                        "image" -> R.string.chat_attachment_photo
                        "video" -> R.string.chat_attachment_video
                        "audio" -> R.string.chat_attachment_audio
                        else -> R.string.message_attachment_selected
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(bottom = NexaSpacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = NexaSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!isEditing && attachmentKind == "image") {
                                AsyncImage(
                                    model = attachmentUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                                )
                                Spacer(Modifier.width(NexaSpacing.sm))
                            } else {
                                Icon(
                                    when {
                                        isEditing -> Icons.Filled.Edit
                                        attachmentKind == "video" -> Icons.Filled.VideoLibrary
                                        attachmentKind == "audio" -> Icons.Filled.Mic
                                        else -> Icons.Filled.AttachFile
                                    },
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(NexaSpacing.sm))
                            }
                            Text(
                                stringResource(if (isEditing) R.string.message_editing else attachmentType),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    if (isEditing) finishEditing() else {
                                        if(attachmentKind=="audio"){
                                            if(chatAudio.selected=="voice-preview"){chatAudio.player.stop();chatAudio.player.clearMediaItems();chatAudio.selected=null}
                                            runCatching{val f=File(Uri.parse(attachmentUri).path.orEmpty()).canonicalFile;val dir=File(context.filesDir,"message_voice").canonicalFile;if(f.parentFile==dir)f.delete()}
                                        }
                                        attachmentUri = null
                                        attachmentKind = null
                                    }
                                },
                                enabled = !sending,
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(
                                        if (isEditing) R.string.message_edit_cancel else R.string.chat_attachment_remove,
                                    ),
                                )
                            }
                        }
                    }
                }
                val quickEmojis = remember { listOf("😊", "😂", "❤️", "🔥", "👍", "😍", "🎉", "🙏", "🤍", "🌹", "🤝", "💯", "👏", "✨") }
                var showQuickEmoji by remember { mutableStateOf(false) }
                androidx.compose.animation.AnimatedVisibility(visible = showQuickEmoji && !isRecording) {
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(bottom = NexaSpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        items(quickEmojis.size) { i ->
                            val emoji = quickEmojis[i]
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                                    .clickable {
                                        input = (input + emoji).take(8000)
                                        lastInputAt = android.os.SystemClock.elapsedRealtime()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 19.sp)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    if (editingId == null) {
                        Box {
                            IconButton(
                                onClick = { showAttachmentMenu = true },
                                enabled = canSend && !sending && !isRecording,
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = stringResource(R.string.message_attachment_add))
                            }
                            DropdownMenu(expanded = showAttachmentMenu, onDismissRequest = { showAttachmentMenu = false }) {
                                DropdownMenuItem(text={Text("صورة GIF من الجهاز")},onClick={showAttachmentMenu=false;pickGif.launch("image/gif")})
                                DropdownMenuItem(text={Text("رموز وملصقات نصية")},onClick={showAttachmentMenu=false;showStickerPicker=true})
                                DropdownMenuItem(text={Text("مشاركة رابط موقع")},onClick={showAttachmentMenu=false;shareKind="location"})
                                DropdownMenuItem(text={Text("مشاركة جهة اتصال")},onClick={showAttachmentMenu=false;shareKind="contact"})
                                if(isRemote)DropdownMenuItem(text={Text("استطلاعات ورسائل مؤقتة")},onClick={showAttachmentMenu=false;showExtras=true})
                                DropdownMenuItem(text={Text("مستند PDF")},leadingIcon={Icon(Icons.Filled.AttachFile,contentDescription=null)},onClick={showAttachmentMenu=false;pickFile.launch("application/pdf")})
                                DropdownMenuItem(text={Text("ملف صوتي")},leadingIcon={Icon(Icons.Filled.Mic,contentDescription=null)},onClick={showAttachmentMenu=false;pickAudio.launch("audio/*")})
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_attachment_photo)) },
                                    leadingIcon = { Icon(Icons.Filled.Photo, contentDescription = null) },
                                    onClick = { showAttachmentMenu = false; pickAttachment() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_attachment_video)) },
                                    leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                                    onClick = { showAttachmentMenu = false; pickVideo.launch("video/*") },
                                )
                            }
                        }
                        IconButton(
                            onClick = { showQuickEmoji = !showQuickEmoji },
                            enabled = canSend && !isRecording,
                        ) {
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.Mood,
                                contentDescription = "الرموز التعبيرية",
                                tint = if (showQuickEmoji) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startVoiceRecording()
                                else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            enabled = canSend && !sending && !isRecording && attachmentUri == null,
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.chat_voice_record))
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it;lastInputAt=android.os.SystemClock.elapsedRealtime() },
                        placeholder = { Text(stringResource(R.string.conversation_hint_send)) },
                        enabled = canSend && !isRecording && (editingId == null || !sending),
                        maxLines = 5,
                        shape = RoundedCornerShape(NexaRadius.pill),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(NexaSpacing.xs))
                    FilledIconButton(
                        onClick = {
                            val target = editingId
                            val textToSubmit = input
                            val attachmentToSubmit = attachmentUri
                            if (target != null) {
                                viewModel.edit(target, textToSubmit) { succeeded ->
                                    if (succeeded && editingId == target) finishEditing()
                                }
                            } else {
                                viewModel.send(textToSubmit, attachmentToSubmit, replyId) { succeeded ->
                                    if (succeeded) {
                                        replyId = null
                                        if (input == textToSubmit) input = ""
                                        if (attachmentUri == attachmentToSubmit) {
                                            attachmentUri = null
                                            attachmentKind = null
                                        }
                                        // A retried voice recording must not leave its source file behind.
                                        val sentUri = attachmentToSubmit?.let(Uri::parse)
                                        if (sentUri?.scheme == "file") {
                                            runCatching {
                                                val source = File(sentUri.path.orEmpty()).canonicalFile
                                                val voiceDirectory = File(context.filesDir, "message_voice").canonicalFile
                                                if (source.parentFile == voiceDirectory) source.delete()
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        enabled = canSend && !sending && !isRecording &&
                            (input.isNotBlank() || (editingId == null && attachmentUri != null)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (editingId != null) {
                                Icons.Filled.Check
                            } else {
                                Icons.AutoMirrored.Filled.Send
                            },
                            contentDescription = stringResource(
                                if (editingId != null) R.string.message_edit_save else R.string.action_send
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    mediaViewerId?.let { id ->
        ChatMediaViewer(messages=messages,selectedId=id,onSelect={mediaViewerId=it},onResolve=viewModel::refreshMedia,
            onClose={mediaViewerId=null},onOpenMessage={target->mediaViewerId=null;showInfo=false;val idx=messages.indexOfFirst{it.id==target};if(idx>=0)scope.launch{listState.animateScrollToItem(idx+messageOffset)}},
            hasOlder=showOlder,loadingOlder=loadingOlder,onLoadOlder=viewModel::loadOlder)
    }

    translateText?.let{ChatTranslationDialog(it,onDismiss={translateText=null})}
    transcriptionMessage?.let{m->ChatTranscriptionDialog(attachmentUrls[m.id],m.attachmentMime,onDismiss={transcriptionMessage=null})}
    if(showStickerPicker){ChatStickerDialog(onDismiss={showStickerPicker=false},onPick={input=(input+it).take(8000);showStickerPicker=false})}
    shareKind?.let{kind->ChatShareDialog(kind,onDismiss={shareKind=null},onShare={input=(input+if(input.isBlank())it else "\n"+it).take(8000);shareKind=null})}
    if(showExtras){ChatExtrasPanel(conversationId,viewModel::chatExtended,onDismiss={showExtras=false})}
    if(showSchedule){ChatSchedulePanel(viewModel,input,onDismiss={showSchedule=false},onScheduled={if(input==it)input=""})}
    if(confirmSelectionDelete){AlertDialog(onDismissRequest={if(!selectBusy)confirmSelectionDelete=false},title={Text("حذف الرسائل المحددة؟")},text={Text("حذف لدي فقط يزيلها من عرضك. حذف لدى الجميع متاح فقط لرسائلك.")},confirmButton={TextButton(enabled=!selectBusy&&messages.filter{it.id in selectedIds}.all{it.isMine},onClick={selectBusy=true;viewModel.deleteSelected(selectedIds,true){ok,total->selectBusy=false;confirmSelectionDelete=false;selectedIds=emptySet();Toast.makeText(context,"تم حذف "+ok+" من "+total,Toast.LENGTH_SHORT).show()}}){Text("لدى الجميع")}},dismissButton={Row{TextButton(enabled=!selectBusy,onClick={selectBusy=true;viewModel.deleteSelected(selectedIds,false){ok,total->selectBusy=false;confirmSelectionDelete=false;selectedIds=emptySet();Toast.makeText(context,"تم حذف "+ok+" من "+total,Toast.LENGTH_SHORT).show()}}){Text("لدي فقط")};TextButton(enabled=!selectBusy,onClick={confirmSelectionDelete=false}){Text("إلغاء")}}})}
    if(showInfo && conversation!=null){ConversationInfoPanel(conversation!!,messages,attachmentUrls,shareActivity=shareActivity,onToggleActivity={shareActivity=!shareActivity;accountId?.let{localPrefs.setShareActivity(it,conversationId,shareActivity)}},theme=chatTheme,onTheme={style->chatTheme=style;accountId?.let{localPrefs.setTheme(it,conversationId,style)}},locked=locked,onToggleLock={showInfo=false;onToggleLock()},onSchedule=if(isRemote) ({showInfo=false;showSchedule=true}) else null,onDismiss={showInfo=false},onSearch={showInfo=false;searchOpen=true},onPin={viewModel.setPinned(!conversation!!.pinnedLocally)},onMute={viewModel.setMuted(!conversation!!.mutedLocally)},onOpenMessage={id->showInfo=false;val idx=messages.indexOfFirst{it.id==id};if(idx>=0)scope.launch{listState.animateScrollToItem(idx+messageOffset)}},hasOlder=showOlder,loadingOlder=loadingOlder,onLoadOlder=viewModel::loadOlder,onOpenMedia={id->showInfo=false;chatAudio.player.pause();mediaViewerId=id})}
    forwardMessage?.let{m->AlertDialog(onDismissRequest={if(!forwardBusy)forwardMessage=null},title={Text("إعادة توجيه النص")},text={Column{Text("سيتم إرسال النص فقط إلى المحادثة التي تختارها.");if(forwardError.isNotBlank())Text(forwardError,color=MaterialTheme.colorScheme.error);LazyColumn(Modifier.heightIn(max=320.dp)){itemsIndexed(forwardTargets,key={_,c->c.id}){_,c->TextButton(enabled=!forwardBusy,onClick={forwardBusy=true;viewModel.forwardText(c.id,m.text){ok->forwardBusy=false;if(ok){forwardMessage=null;Toast.makeText(context,"تم قبول الرسالة للإرسال",Toast.LENGTH_SHORT).show()}else forwardError="تعذر إرسال الرسالة"}}){Text(c.participant.displayName)}}}}},confirmButton={TextButton(enabled=!forwardBusy,onClick={forwardMessage=null}){Text("إغلاق")}})}
    selected?.let { message ->
        MessageActionSheet(
            message = message,
            onDismiss = { selected = null },
            onReply = { editingId?.let{finishEditing()};replyId=message.id;selected=null },
            onPin = { pinnedId=if(pinnedId==message.id)null else message.id;selected=null },
            onForward = { forwardMessage=message;forwardError="";selected=null },
            onTranslate={translateText=message.text;selected=null},
            onTranscribe={transcriptionMessage=message;selected=null},
            onSelect = {selectedIds=setOf(message.id);selected=null},
            onRetry = {viewModel.retryMessage(message.id);selected=null},
            onCopy = {
                if (message.text.isNotBlank()) {
                    clipboard.setText(AnnotatedString(message.text))
                }
                selected = null
            },
            onReact = { emoji ->
                viewModel.toggleReaction(message.id, emoji)
                selected = null
            },
            onEdit = {
                if (editingId == null) draftBeforeEdit = input
                editingId = message.id
                input = message.text
                selected = null
            },
            onToggleStar = {
                viewModel.toggleStar(message.id, !message.isStarred)
                selected = null
            },
            onDeleteForMe = {
                viewModel.deleteForMe(message.id)
                if (editingId == message.id) finishEditing()
                selected = null
            },
            onDeleteForEveryone = {
                viewModel.deleteForEveryone(message.id)
                if (editingId == message.id) finishEditing()
                selected = null
            },
            onBlock = {
                conversation?.participant?.let { viewModel.blockUser(it) }
                selected = null
            }
        )
    }
}

@Composable
private fun ConversationSearchPanel(
    query: String,
    onQueryChanged: (String) -> Unit,
    onClose: () -> Unit,
    selectedIndex: Int,
    count: Int,
    searching: Boolean,
    hasOlder: Boolean,
    loadingOlder: Boolean,
    onLoadOlder: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chat_search_title), style=MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(18.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                )
                IconButton(onClick = onClose,modifier=Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close),modifier=Modifier.size(18.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val status = when {
                    query.isBlank() -> stringResource(R.string.chat_search_scope)
                    searching -> stringResource(R.string.chat_search_pending)
                    count == 0 -> stringResource(R.string.chat_search_no_results)
                    else -> stringResource(R.string.chat_search_result_position, (selectedIndex + 1).coerceAtLeast(1), count)
                }
                Text(status, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = onPrevious, enabled = count > 1) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.chat_search_older_result))
                }
                IconButton(onClick = onNext, enabled = count > 1) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.chat_search_newer_result))
                }
            }
            if (hasOlder) {
                TextButton(onClick = onLoadOlder, enabled = !loadingOlder) {
                    Text(stringResource(if (loadingOlder) R.string.chat_loading_older else R.string.chat_load_older))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    checked: Boolean,
    selecting: Boolean,
    onSelect: () -> Unit,
    quotedMessage: Message?,
    audio: ChatAudioController,
    palette: ChatPalette,
    onReply: () -> Unit,
    onJumpReply: () -> Unit,
    attachmentUrl: String?,
    senderAvatarUrl: String?,
    senderDisplayName: String,
    currentUserId: String?,
    onOpenMedia: () -> Unit,
    mediaLoading: Boolean,
    mediaFailed: Boolean,
    onRetryMedia: () -> Unit,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    isSearchMatch: Boolean,
    isActiveMatch: Boolean,
    onOpenActions: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onToggleStar: () -> Unit
) {
    val contextForMessageSave = LocalContext.current
    val mine = message.isMine
    val bubbleColor = if(mine)palette.outgoing else palette.incoming
    val contentColor = if(mine)Color.White else palette.incomingText
    val mutedColor = contentColor.copy(alpha=0.83f)
    val currentReply by rememberUpdatedState(onReply)
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (mine) 18.dp else if (isLastInGroup) 6.dp else 18.dp,
        bottomEnd = if (mine) if (isLastInGroup) 6.dp else 18.dp else 18.dp
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) NexaSpacing.xs else 0.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!mine) {
            if (isLastInGroup) {
                Box(
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (!senderAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = senderAvatarUrl,
                            contentDescription = senderDisplayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(initialsOf(senderDisplayName), style = MaterialTheme.typography.labelSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.width(36.dp))
            }
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(shape)
                    .then(
                        if (mine) Modifier.background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(palette.outgoing, palette.outgoingEnd)
                            )
                        ) else Modifier.background(bubbleColor)
                    )
                    .then(
                        if(checked) Modifier.border(2.dp,MaterialTheme.colorScheme.primary,shape) else if (isSearchMatch) {
                            Modifier.border(
                                if (isActiveMatch) 3.dp else 1.dp,
                                if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                shape,
                            )
                        } else if (mine) {
                            Modifier
                        } else {
                            Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                                shape
                            )
                        }
                    )
                    .combinedClickable(
                        onClick = {if(selecting)onSelect()},
                        onDoubleClick = {if(!selecting)onReply()},
                        onLongClick = onOpenActions,
                        onLongClickLabel = stringResource(R.string.chat_message_actions),
                    )
                    .pointerInput(message.id,selecting){var drag=0f;detectHorizontalDragGestures(onDragStart={drag=0f},onHorizontalDrag={change,amount->drag+=amount;if(kotlin.math.abs(drag)>24f)change.consume()},onDragEnd={if(!selecting&&kotlin.math.abs(drag)>72.dp.toPx())currentReply()},onDragCancel={drag=0f})}
                    .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm)
            ) {
                if(message.replyToMessageId!=null){Column(Modifier.clip(RoundedCornerShape(8.dp)).background(contentColor.copy(alpha=0.12f)).clickable(onClick=onJumpReply).padding(horizontal=8.dp,vertical=5.dp)){Text(if(quotedMessage?.isMine==true)"أنت" else if(quotedMessage!=null)senderDisplayName else "رسالة سابقة",color=if(mine)Color(0xFFC5E0FF) else palette.reply,style=MaterialTheme.typography.labelMedium);Text(quotedMessage?.text?.ifBlank{quotedMessage.attachmentName?:"مرفق"}?:"اضغط لتحميل الرسالة إن كانت متاحة",color=contentColor,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall)};Spacer(Modifier.height(5.dp))}
                if (message.replyToStoryId != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(NexaRadius.chip))
                            .background(
                                if (mine) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                }
                            )
                            .padding(horizontal = NexaSpacing.sm, vertical = NexaSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (mine) contentColor else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(NexaSpacing.xxs))
                        Text(
                            text = stringResource(R.string.message_replied_to_story),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mine) contentColor else MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(NexaSpacing.xs))
                }
                if(message.hasChatMedia()){
                    when(message.chatMediaKind()){
                        ChatMediaKind.AUDIO -> {
                            CompactChatAudio(message.id,attachmentUrl,audio,contentColor)
                            Row(verticalAlignment=Alignment.CenterVertically){
                                TextButton(onClick=onOpenMedia){Text("فتح الصوت",color=contentColor)}
                                if(mediaFailed)TextButton(onClick=onRetryMedia){Text("إعادة المحاولة",color=contentColor)}
                            }
                        }
                        ChatMediaKind.IMAGE,ChatMediaKind.VIDEO -> {
                            Box(Modifier.fillMaxWidth().aspectRatio(4f/3f).clip(RoundedCornerShape(14.dp)).clickable(onClick=onOpenMedia)){
                                ChatMediaThumbnail(message,attachmentUrl,Modifier.fillMaxSize())
                                if(mediaLoading)CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp),color=Color.White)
                                if(mediaFailed)TextButton(onClick=onRetryMedia,modifier=Modifier.align(Alignment.BottomCenter)){Text("إعادة المحاولة",color=Color.White)}
                                if(message.chatMediaKind()==ChatMediaKind.VIDEO)Surface(color=Color.Black.copy(alpha=.7f),shape=RoundedCornerShape(8.dp),modifier=Modifier.align(Alignment.BottomEnd).padding(8.dp)){Text("فيديو",color=Color.White,modifier=Modifier.padding(6.dp))}
                            }
                        }
                        ChatMediaKind.FILE -> Row(Modifier.fillMaxWidth().clickable(onClick=onOpenMedia).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Icon(Icons.Filled.AttachFile,null,tint=contentColor)
                            Text(message.attachmentName?:"ملف مرفق",color=contentColor,modifier=Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                            IconButton(onClick=onOpenMedia){Icon(Icons.Filled.Download,"عرض وحفظ الملف",tint=contentColor)}
                        }
                    }
                    if(message.text.isNotBlank())Spacer(Modifier.height(NexaSpacing.xs))
                }
                if (message.text.isNotBlank()) {
                    val sharedPost = message.text.trim().takeIf { it.startsWith("nexasocial://post/") && !it.contains(' ') && !it.contains('\n') }
                    if (sharedPost != null) {
                        TextButton(onClick = { com.nexa.social.core.navigation.DeepLinkRouter.handle(android.net.Uri.parse(sharedPost)) }) {
                            Text("فتح المنشور المشترك", color = contentColor, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    } else Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = NexaSpacing.xxs),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.isStarred) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = if (mine) contentColor else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (message.editedAt != null) {
                        Text(
                            text = stringResource(R.string.message_edited),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                        Spacer(Modifier.width(NexaSpacing.xs))
                    }
                    Text(
                        text = TimeUtils.relativeFromNow(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                    if (message.isLocal && mine) {
                        Spacer(Modifier.width(4.dp))
                        Text(if(message.deliveryFailed)"تعذر رفع المرفق" else if(message.attachmentPath!=null)"بانتظار الرفع والإرسال" else "بانتظار الإرسال", style = MaterialTheme.typography.labelSmall, color = mutedColor)
                    }
                    if (mine && !message.isLocal) {
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = if (message.isRead) {
                                Icons.Filled.DoneAll
                            } else {
                                Icons.Filled.Done
                            },
                            contentDescription = stringResource(
                                if (message.isRead) R.string.message_status_read
                                else R.string.message_status_sent
                            ),
                            tint = if (message.isRead) Color(0xFFB9EFFF) else mutedColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (message.reactionList.isNotEmpty()) {
                Spacer(Modifier.height(NexaSpacing.xxs))
                ReactionRow(
                    message = message,
                    currentUserId = currentUserId,
                    onToggleReaction = onToggleReaction,
                    onAddReaction = onOpenActions
                )
            }
        }
    }
}

@Composable
private fun ReactionRow(
    message: Message,
    currentUserId: String?,
    onToggleReaction: (String) -> Unit,
    onAddReaction: () -> Unit
) {
    Row(
        modifier = Modifier.offset(y = (-2).dp),
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        message.reactionList.groupBy { it.emoji }.forEach { (emoji, reactions) ->
            val mine = reactions.any { it.userId == currentUserId }
            Surface(
                shape = RoundedCornerShape(NexaRadius.pill),
                color = if (mine) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (mine) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    }
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(NexaRadius.pill))
                    .clickable { onToggleReaction(emoji) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = emoji, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = reactions.size.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mine) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(NexaRadius.pill),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier
                .clip(RoundedCornerShape(NexaRadius.pill))
                .clickable(onClick = onAddReaction)
        ) {
            Icon(
                imageVector = Icons.Outlined.AddReaction,
                contentDescription = stringResource(R.string.message_action_react),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 7.dp, vertical = 4.dp)
                    .size(14.dp)
            )
        }
    }
}

@Composable
private fun DateSeparator(timestamp: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = NexaSpacing.sm),
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(NexaRadius.pill))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.xxs)
        ) {
            Text(
                text = TimeUtils.date(timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun sameDay(first: Long, second: Long): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = first }
    val b = Calendar.getInstance().apply { timeInMillis = second }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}


@Composable
private fun MessageActionSheet(
    message: Message,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onPin: () -> Unit,
    onForward: () -> Unit,
    onTranslate: () -> Unit,
    onTranscribe: () -> Unit,
    onSelect: () -> Unit,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onReact: (String) -> Unit,
    onEdit: () -> Unit,
    onToggleStar: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onBlock: () -> Unit
) {
    if (message.isLocal) {
        NexaBottomSheet(onDismiss = onDismiss) {
            SheetTitle(if(message.deliveryFailed)"تعذر رفع المرفق" else "رسالة بانتظار الإرسال")
            NexaOptionRow(icon=Icons.Filled.Check,label="إعادة محاولة الإرسال",onClick=onRetry)
            NexaOptionRow(
                icon = Icons.Filled.Delete,
                label = "إلغاء الرسالة المعلقة",
                destructive = true,
                onClick = onDeleteForMe
            )
        }
        return
    }
    NexaBottomSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.message_actions_title))
        Surface(
            shape = RoundedCornerShape(NexaRadius.pill),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = NexaSpacing.sm)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.xs, vertical = NexaSpacing.xs),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                reactionChoices.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onReact(emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 26.sp)
                    }
                }
            }
        }
        HorizontalDivider()
        if(message.attachmentMime?.startsWith("audio/")==true)NexaOptionRow(icon=Icons.Filled.Mic,label="تحويل الصوت إلى نص (تجريبي)",onClick=onTranscribe)
        NexaOptionRow(icon=Icons.Filled.Reply,label="رد على الرسالة",onClick=onReply)
        NexaOptionRow(icon=Icons.Filled.Check,label="تحديد عدة رسائل",onClick=onSelect)
        NexaOptionRow(icon=Icons.Filled.Star,label="تثبيت / إلغاء التثبيت على هذا الجهاز",onClick=onPin)

        if (message.text.isNotBlank()) {
            NexaOptionRow(icon=Icons.Filled.Reply,label="إعادة توجيه النص",onClick=onForward)
            NexaOptionRow(icon=Icons.Filled.ContentCopy,label="ترجمة الرسالة",onClick=onTranslate)
            NexaOptionRow(
                icon = Icons.Filled.ContentCopy,
                label = stringResource(R.string.message_action_copy),
                onClick = onCopy
            )
        }
        NexaOptionRow(
            icon = Icons.Filled.Star,
            label = if (message.isStarred) "إلغاء التمييز بنجمة" else "تمييز بنجمة",
            onClick = onToggleStar
        )
        if (message.canEdit) {
            NexaOptionRow(
                icon = Icons.Filled.Edit,
                label = stringResource(R.string.message_action_edit),
                onClick = onEdit
            )
        }
        NexaOptionRow(
            icon = Icons.Filled.Delete,
            label = stringResource(R.string.message_action_delete_for_me),
            onClick = onDeleteForMe
        )
        if (message.isMine) {
            NexaOptionRow(
                icon = Icons.Filled.DeleteForever,
                label = stringResource(R.string.message_action_delete_for_everyone),
                destructive = true,
                onClick = onDeleteForEveryone
            )
        }
        NexaOptionRow(
            icon = Icons.Filled.Block,
            label = stringResource(R.string.message_action_block),
            destructive = true,
            onClick = onBlock
        )
    }
}


// Removed MessageActionButton as it was replaced by NexaOptionRow
