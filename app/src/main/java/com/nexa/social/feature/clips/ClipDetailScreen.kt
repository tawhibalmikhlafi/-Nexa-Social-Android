package com.nexa.social.feature.clips

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.domain.model.ClipComment
import com.nexa.social.domain.model.ReportReason
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEngagementHeader
import com.nexa.social.ui.components.NexaEngagementSortChips
import com.nexa.social.ui.components.NexaEngagementQuickReplies
import com.nexa.social.ui.components.NexaEngagementBubble
import com.nexa.social.ui.components.NexaEngagementReactionButton
import com.nexa.social.ui.components.NexaEngagementColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ClipDetailScreen(
    clipId: String,
    onBack: () -> Unit,
    viewModel: ClipsViewModel = viewModel(factory = ClipsViewModel.Factory)
) {
    val clips by viewModel.clips.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHost = LocalSnackbarHostState.current
    val playbackController = remember { ReelPlaybackController(context) }
    DisposableEffect(playbackController) {
        onDispose { playbackController.release() }
    }
    val screenScope = rememberCoroutineScope()
    val autoplay by viewModel.videoAutoplay.collectAsStateWithLifecycle()
    val dataSaver by viewModel.dataSaver.collectAsStateWithLifecycle()
    val reduceMotion by viewModel.reduceMotion.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val commentsLoading by viewModel.commentsLoading.collectAsStateWithLifecycle()
    val commentError by viewModel.commentError.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val followStates by viewModel.followStates.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { clips.size.coerceAtLeast(1) })
    var positioned by remember(clipId) { mutableStateOf(false) }
    var linkLookupFailed by remember(clipId) { mutableStateOf(false) }
    LaunchedEffect(clipId) {
        viewModel.ensureClipLoaded(clipId) { linkLookupFailed = !it }
    }
    LaunchedEffect(clips, clipId) {
        if (!positioned && clips.isNotEmpty()) {
            val index = clips.indexOfFirst { it.id == clipId }
            if (index >= 0) {
                pagerState.scrollToPage(index)
                positioned = true
            }
        }
    }
    val clip = clips.getOrNull(pagerState.currentPage)
    LaunchedEffect(pagerState.currentPage, clips, dataSaver, reduceMotion) {
        playbackController.retain(
            clip?.videoUri,
            clips.getOrNull(pagerState.currentPage + 1)?.videoUri,
            enablePreload = !dataSaver && !reduceMotion
        )
    }
    var playing by remember(clipId) { mutableStateOf(autoplay && !dataSaver && !reduceMotion) }
    var showComments by remember(clipId) { mutableStateOf(false) }
    var resumeAfterComments by remember(clipId) { mutableStateOf(false) }
    var commentText by remember(clipId) { mutableStateOf("") }
    var replyingTo by remember(clipId) { mutableStateOf<ClipComment?>(null) }
    var newestCommentsFirst by remember(clipId) { mutableStateOf(true) }
    val orderedComments = remember(comments, newestCommentsFirst) {
        threadClipComments(comments, newestCommentsFirst)
    }
    var sendingComment by remember(clipId) { mutableStateOf(false) }
    var showEditCaption by remember(clipId) { mutableStateOf(false) }
    var showDeleteConfirm by remember(clipId) { mutableStateOf(false) }
    var editedCaption by remember(clipId) { mutableStateOf("") }
    var muted by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var chosenReason by remember { mutableStateOf(ReportReason.SPAM) }

    // Only refresh while the comments sheet is visible; Supabase remains the source of truth.
    LaunchedEffect(showComments, clip?.id) {
        val currentClipId = clip?.id
        if (showComments && currentClipId != null) {
            while (true) {
                delay(8_000L)
                viewModel.loadComments(currentClipId)
            }
        }
    }
    LaunchedEffect(clip?.id) {
        playing = autoplay && !dataSaver && !reduceMotion
        showComments = false
        commentText = ""
        sendingComment = false
        showMore = false
        showReportDialog = false
        showBlockDialog = false
    }
    LaunchedEffect(clip?.author?.id, currentUserId) {
        clip?.author?.id?.takeIf { it != currentUserId }?.let(viewModel::refreshAuthorFollowState)
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !showComments && !showEditCaption && !showDeleteConfirm,
        key = { page -> clips.getOrNull(page)?.id ?: "empty" }
    ) { page ->
        if (page != pagerState.currentPage) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                clips.getOrNull(page)?.coverUrl?.let { cover ->
                    AsyncImage(model = cover, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            return@VerticalPager
        }
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (!positioned) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!linkLookupFailed) CircularProgressIndicator(color = Color.White)
                Text(
                    if (linkLookupFailed) "تعذر العثور على الريلز أو تحميله" else "جارٍ تحميل الريلز...",
                    color = Color.White,
                    modifier = Modifier.padding(16.dp)
                )
                if (linkLookupFailed) {
                    TextButton(onClick = {
                        linkLookupFailed = false
                        viewModel.ensureClipLoaded(clipId) { linkLookupFailed = !it }
                    }) { Text("إعادة المحاولة", color = Color.White) }
                }
            }
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = Color.White)
            }
            return@Box
        }
        if (clip == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                Text(stringResource(R.string.state_empty_generic), color = Color.White)
                Text(stringResource(R.string.clips_local_notice), color = Color.LightGray)
            }
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            return@Box
        }

        val videoUri = clip.videoUri
        if (!videoUri.isNullOrBlank()) {
            ClipVideo(
                uri = videoUri,
                playbackController = playbackController,
                playing = playing && !showComments,
                muted = muted,
                onTogglePlayback = { playing = !playing },
                onQualifiedView = { viewModel.recordView(clip.id) }
            )
        } else Text(stringResource(R.string.clip_no_video), color = Color.White)

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .30f)).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = Color.White) }
                Text(stringResource(R.string.clips_title), color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { muted = !muted }) {
                    Icon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, if (muted) "تشغيل الصوت" else "كتم الصوت", tint = Color.White)
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .88f)))).padding(start = 16.dp, end = 10.dp, top = 24.dp, bottom = 24.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NexaAvatar(clip.author.displayName, clip.author.avatarUri, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(clip.author.displayName, color = Color.White, style = MaterialTheme.typography.titleSmall)
                            Text(TimeUtils.relativeFromNow(clip.createdAt),
                                color = Color.White.copy(alpha = 0.93f),
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (clip.author.id != currentUserId) {
                            val followState = followStates[clip.author.id] ?: "follow"
                            TextButton(
                                enabled = followState == "follow",
                                onClick = { viewModel.followAuthor(clip.author.id) }
                            ) {
                                Text(when (followState) { "following" -> "تتابعه"; "requested" -> "تم الطلب"; else -> "+ متابعة" }, color = Color.White)
                            }
                        }
                    }
                    if (clip.caption.isNotBlank()) Text(clip.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = { viewModel.toggleLike(clip.id) }) {
                        Icon(if (clip.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "إعجاب", tint = if (clip.likedByMe) Color(0xFFFF5277) else Color.White, modifier = Modifier.size(29.dp))
                    }
                    Text(clip.likeCount.toString(), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.size(8.dp))
                    IconButton(onClick = { viewModel.toggleSave(clip.id) }) {
                        Icon(if (clip.savedByMe) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "حفظ", tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    Icon(Icons.Filled.Visibility, "المشاهدات", tint = Color.White, modifier = Modifier.size(21.dp))
                    Text(clip.viewCount.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = {
                        resumeAfterComments = playing
                        playing = false
                        showComments = true
                        viewModel.loadComments(clip.id)
                    }) { Icon(Icons.Filled.Comment, "التعليقات", tint = Color.White) }
                    Text(clip.commentCount.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = {
                        val link = com.nexa.social.core.navigation.DeepLinkRouter.clipLink(clip.id)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, link)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "مشاركة الريلز")) }
                    }) { Icon(Icons.Filled.Share, "مشاركة الريلز", tint = Color.White) }
                    Box {
                        IconButton(onClick = { showMore = true }) {
                            Icon(Icons.Filled.MoreVert, "خيارات الريلز", tint = Color.White)
                        }
                        DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                            if (clip.author.id == currentUserId) {
                                DropdownMenuItem(text = { Text("تعديل الوصف") }, onClick = {
                                    showMore = false
                                    editedCaption = clip.caption
                                    showEditCaption = true
                                })
                                DropdownMenuItem(text = { Text("حذف الريلز") }, onClick = {
                                    showMore = false
                                    showDeleteConfirm = true
                                })
                            } else {
                                DropdownMenuItem(text = { Text("الإبلاغ عن الريلز") }, onClick = {
                                    showMore = false
                                    chosenReason = ReportReason.SPAM
                                    showReportDialog = true
                                })
                                DropdownMenuItem(text = { Text("حظر هذا الحساب") }, onClick = {
                                    showMore = false
                                    showBlockDialog = true
                                })
                            }
                        }
                    }
                }
            }
        }

        if (showReportDialog) AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن الريلز") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        ReportReason.SPAM to "محتوى مزعج",
                        ReportReason.HARASSMENT to "مضايقة",
                        ReportReason.HATE_SPEECH to "خطاب كراهية",
                        ReportReason.VIOLENCE to "عنف",
                        ReportReason.OTHER to "سبب آخر"
                    ).forEach { (reason, label) ->
                        FilterChip(
                            selected = chosenReason == reason,
                            onClick = { chosenReason = reason },
                            label = { Text(label) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showReportDialog = false
                    viewModel.reportClip(clip.id, chosenReason) { ok ->
                        screenScope.launch {
                            snackbarHost?.showSnackbar(if (ok) "تم إرسال البلاغ للمراجعة" else "تعذر إرسال البلاغ")
                        }
                    }
                }) { Text("إرسال البلاغ") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("إلغاء") } }
        )
        if (showBlockDialog) AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("حظر الحساب؟") },
            text = { Text("لن ترغب في مشاهدة محتوى هذا الحساب بعد حظره.") },
            confirmButton = {
                TextButton(onClick = {
                    showBlockDialog = false
                    viewModel.blockAuthor(clip.author) { ok ->
                        if (ok) onBack() else screenScope.launch {
                            snackbarHost?.showSnackbar("تعذر حظر الحساب")
                        }
                    }
                }) { Text("حظر") }
            },
            dismissButton = { TextButton(onClick = { showBlockDialog = false }) { Text("إلغاء") } }
        )

        if (showEditCaption) AlertDialog(
            onDismissRequest = { showEditCaption = false },
            title = { Text("تعديل وصف الريلز") },
            text = { OutlinedTextField(value = editedCaption, onValueChange = { editedCaption = it }, modifier = Modifier.fillMaxWidth(), maxLines = 5, label = { Text("الوصف") }) },
            confirmButton = { TextButton(onClick = { viewModel.updateCaption(clip.id, editedCaption) { if (it) showEditCaption = false } }) { Text("حفظ") } },
            dismissButton = { TextButton(onClick = { showEditCaption = false }) { Text("إلغاء") } }
        )
        if (showDeleteConfirm) AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف الريلز؟") },
            text = { Text("لن يتمكن الآخرون من مشاهدة هذا الفيديو بعد حذفه.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteClip(clip.id) { if (it) onBack() }; showDeleteConfirm = false }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") } }
        )

        if (showComments) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val scope = rememberCoroutineScope()
            ModalBottomSheet(
                onDismissRequest = {
                    showComments = false
                    if (resumeAfterComments) playing = true
                },
                sheetState = sheetState,
                windowInsets = WindowInsets.navigationBars,
                containerColor = NexaEngagementColors.Deep,
                contentColor = MaterialTheme.colorScheme.onSurface,
                dragHandle = {
                    Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 38.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f), CircleShape))
                }
            ) {
                Column(Modifier.fillMaxWidth().heightIn(min = 340.dp, max = 680.dp).imePadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(28.dp))
                        Text(
                            "التعليقات · ${if (commentsLoading && comments.isEmpty() || commentError && comments.isEmpty()) clip.commentCount else comments.size}",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        IconButton(onClick = {
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                showComments = false
                                if (resumeAfterComments) playing = true
                            }
                        }) { Icon(Icons.Filled.Close, "إغلاق التعليقات") }
                    }
                    NexaEngagementHeader(
                        title = "تعليقات الريلز",
                        detail = "نقاش مباشر على الفيديو · ردود وإيموجي",
                        count = if (commentsLoading && comments.isEmpty()) clip.commentCount else comments.size,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    NexaEngagementSortChips(
                        labels = listOf("الأحدث", "الأقدم"),
                        selectedIndex = if (newestCommentsFirst) 0 else 1,
                        onSelect = { newestCommentsFirst = it == 0 },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    HorizontalDivider(color = NexaEngagementColors.Aurora.copy(alpha = 0.22f))
                    when {
                        commentsLoading && comments.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        commentError && comments.isEmpty() -> Column(
                            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("تعذر تحميل التعليقات", color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { viewModel.loadComments(clip.id) }) { Text("إعادة المحاولة") }
                        }
                        comments.isEmpty() -> Column(
                            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Comment, null, modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text("ابدأ المحادثة", style = MaterialTheme.typography.titleMedium)
                            Text("كن أول من يعلّق على هذا الريلز",
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center)
                        }
                        else -> LazyColumn(
                            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(orderedComments, key = { it.comment.id }) { entry ->
                                val comment = entry.comment
                                Row(
                                    Modifier.fillMaxWidth().padding(start = (entry.depth.coerceAtMost(3) * 12).dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    NexaAvatar(comment.authorName, comment.authorAvatarUrl, size = 38.dp)
                                    Spacer(Modifier.width(10.dp))
                                    NexaEngagementBubble(modifier = Modifier.weight(1f), isReply = entry.depth > 0) {
                                        if (entry.depth > 0) {
                                            Text(
                                                "↳ رد على " + (comments.firstOrNull { it.id == comment.parentId }?.authorName ?: "تعليق سابق"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NexaEngagementColors.Aurora
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(comment.authorName, style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.width(8.dp))
                                            Text(TimeUtils.relativeFromNow(comment.createdAt),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(comment.content, style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface)
                                        if (comment.pendingSync) {
                                            Text("بانتظار إرسال التعليق", style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary)
                                        }
                                        Spacer(Modifier.height(7.dp))
                                        NexaEngagementReactionButton(
                                            count = comment.reactionCount,
                                            myReaction = comment.myReaction,
                                            onReact = { emoji -> viewModel.reactToComment(comment.id, emoji) },
                                            enabled = !comment.pendingSync
                                        )
                                        TextButton(
                                            enabled = !comment.pendingSync,
                                            onClick = { replyingTo = comment }
                                        ) { Text("رد", color = NexaEngagementColors.Aurora) }
                                        if (comment.isAuthor) TextButton(onClick = { viewModel.deleteComment(comment.id) }) {
                                            Text("حذف", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (commentError && comments.isNotEmpty()) {
                        Text("تعذر إرسال التعليق. تحقق من الاتصال وحاول مجددًا.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                    replyingTo?.let { parent ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("↳ ترد على ${parent.authorName}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaEngagementColors.Aurora)
                            TextButton(onClick = { replyingTo = null }) { Text("إلغاء") }
                        }
                    }
                    NexaEngagementQuickReplies(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onSelect = { emoji -> commentText = (commentText + if (commentText.isBlank()) emoji else " $emoji").take(2000) }
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it.take(2000) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("أضف تعليقًا...",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)) },
                            maxLines = 4,
                            shape = MaterialTheme.shapes.extraLarge
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            enabled = commentText.isNotBlank() && !sendingComment,
                            onClick = {
                                val text = commentText.trim()
                                if (text.isNotEmpty()) {
                                    sendingComment = true
                                    viewModel.addComment(clip.id, text, replyingTo?.id) { success ->
                                        sendingComment = false
                                        if (success) {
                                            commentText = ""
                                            replyingTo = null
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.size(46.dp).background(
                                if (commentText.isNotBlank() && !sendingComment) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape
                            )
                        ) {
                            if (sendingComment) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Filled.Send, "إرسال التعليق",
                                tint = if (commentText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        if (!videoUri.isNullOrBlank() && !showComments) {
            IconButton(
                onClick = { playing = !playing },
                modifier = Modifier.align(Alignment.Center).size(64.dp).background(Color.Black.copy(alpha = .35f), MaterialTheme.shapes.extraLarge)
            ) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "إيقاف الفيديو" else "تشغيل الفيديو", tint = Color.White, modifier = Modifier.size(38.dp))
            }
        }
        }
    }
}

@Composable
private fun ClipVideo(uri: String, playbackController: ReelPlaybackController, playing: Boolean, muted: Boolean, onTogglePlayback: () -> Unit, onQualifiedView: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shouldPlay by rememberUpdatedState(playing)
    var playbackError by remember(uri) { mutableStateOf(false) }
    var buffering by remember(uri) { mutableStateOf(true) }
    var qualified by remember(uri) { mutableStateOf(false) }
    var watchedMs by remember(uri) { mutableStateOf(0L) }
    val currentViewCallback by rememberUpdatedState(onQualifiedView)
    var positionMs by remember(uri) { mutableStateOf(0L) }
    var durationMs by remember(uri) { mutableStateOf(0L) }
    var seeking by remember(uri) { mutableStateOf(false) }
    var seekValue by remember(uri) { mutableStateOf(0f) }
    val player = remember(uri, playbackController) { playbackController.get(uri) }
    LaunchedEffect(player) {
        playbackError = player.playerError != null
        buffering = player.playbackState == Player.STATE_BUFFERING
    }
    LaunchedEffect(playing, player) {
        if (playing) player.play() else player.pause()
    }
    LaunchedEffect(muted, player) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(player) {
        while (true) {
            if (!seeking) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.takeIf { it > 0L && it != androidx.media3.common.C.TIME_UNSET } ?: 0L
            }
            if (ClipPlaybackPolicy.shouldAccumulate(player.isPlaying, qualified)) {
                watchedMs += 250L
                if (ClipPlaybackPolicy.qualifies(watchedMs)) {
                    qualified = true
                    currentViewCallback()
                }
            }
            delay(250)
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = true
                buffering = false
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }
        }
        player.addListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_START -> if (shouldPlay) player.play() else player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            runCatching { player.pause() }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize().clickable(onClick = onTogglePlayback),
            factory = { PlayerView(it) },
            update = { view ->
                view.player = player
                view.useController = false
                view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                view.keepScreenOn = playing
            }
        )
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = .45f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Slider(
                value = (if (seeking) seekValue else positionMs.toFloat()).coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                onValueChange = { seeking = true; seekValue = it },
                onValueChangeFinished = { player.seekTo(seekValue.toLong()); positionMs = seekValue.toLong(); seeking = false },
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                enabled = durationMs > 0L
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatClipTime(if (seeking) seekValue.toLong() else positionMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                Text(formatClipTime(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (buffering && !playbackError) CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center).size(36.dp),
            color = Color.White
        )
        if (playbackError) Column(
            Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = .75f)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("تعذر تشغيل هذا الفيديو", color = Color.White)
            TextButton(onClick = {
                playbackError = false
                player.seekTo(0)
                player.prepare()
                if (playing) player.play()
            }) { Text("إعادة المحاولة", color = Color.White) }
        }
    }
}


private fun formatClipTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(java.util.Locale.ROOT, "%d:%02d", minutes, seconds)
}
