package com.nexa.social.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.MutableCreationExtras
import com.nexa.social.feature.post.PostDetailViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import com.nexa.social.feature.post.PostDetailScreen
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.rememberRemoteMode
import com.nexa.social.domain.model.FeedType
import com.nexa.social.domain.model.Gathering
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.StoryGroup
import com.nexa.social.domain.model.User
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaConfirmDialog
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaPullToRefresh
import com.nexa.social.ui.components.NexaWordmark
import com.nexa.social.ui.components.PostCard
import com.nexa.social.ui.share.sharePost
import com.nexa.social.ui.theme.NexaRadius
import com.nexa.social.ui.theme.NexaSpacing
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import com.nexa.social.data.remote.OwnerAdRow
import androidx.compose.ui.platform.LocalUriHandler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onCreatePost: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (String) -> Unit = {},
    onOpenStory: (String) -> Unit = {},
    onCreateStory: () -> Unit = {},
    onOpenLabs: () -> Unit = {},
    onOpenGatherings: () -> Unit = {},
    onOpenGroups: () -> Unit = {},
    onOpenWellbeing: () -> Unit = {},
    onCreatePostPhoto: () -> Unit = onCreatePost,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
) {
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val stories by viewModel.storyGroups.collectAsStateWithLifecycle()
    val unread by viewModel.unreadCount.collectAsStateWithLifecycle()
    val userId by viewModel.userId.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val wellbeing by viewModel.wellbeingPlan.collectAsStateWithLifecycle()
    val nextGathering by viewModel.nextGathering.collectAsStateWithLifecycle()
    val now by com.nexa.social.feature.labs.rememberLabsTime(30_000)
    val showGatheringShortcut = !wellbeing.focusMode && nextGathering?.isPast(now) == false

    var postToDelete by remember { mutableStateOf<Post?>(null) }
    var commentsPostId by rememberSaveable { mutableStateOf<String?>(null) }
    var focusCommentInput by rememberSaveable { mutableStateOf(false) }

    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val remoteMode = rememberRemoteMode()
    val online by com.nexa.social.core.ui.rememberAppContainer().isOnline.collectAsStateWithLifecycle(initialValue = true)
    val adHideFailedMessage = stringResource(R.string.home_ad_hide_failed)
    val adOpenFailedMessage = stringResource(R.string.home_ad_open_failed)
    val listState = rememberLazyListState()
    val adSource = com.nexa.social.core.ui.rememberAppContainer().ownerAdminDataSource
    val uriHandler = LocalUriHandler.current
    var ads by remember(userId) { mutableStateOf<List<OwnerAdRow>>(emptyList()) }
    var hiddenAds by remember(userId) { mutableStateOf(setOf<String>()) }
    var hidingAds by remember(userId) { mutableStateOf(setOf<String>()) }
    var seenAds by remember(userId) { mutableStateOf(setOf<String>()) }
    LaunchedEffect(userId, online, adSource) {
        ads = emptyList()
        if (userId == null || !online || adSource == null) return@LaunchedEffect
        while (true) {
            ads = adSource.feedAds().orEmpty()
            delay(30_000L)
        }
    }
    val eligibleAds = ads.filterNot { it.id in hiddenAds }
    val visibleAds = eligibleAds.take(eligibleAds.firstOrNull()?.frequencyPerSession?.coerceIn(1, 10) ?: 0)
    val topAds = visibleAds.filter { it.placement == "FEED_TOP" }.take(1)
    val inlineAds = visibleAds.filter { it.placement == "FEED_INLINE" }
    LaunchedEffect(listState, userId, adSource) {
        if (adSource == null || userId == null) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            val key = info.key as? String ?: return@mapNotNull null
            if (key.startsWith("feed_ad:")) key.removePrefix("feed_ad:") else null
        } }.collect { ids ->
            for (id in ids) if (id !in seenAds && adSource.recordFeedAd(id, "IMPRESSION")) seenAds = seenAds + id
        }
    }
    val hideAd: (OwnerAdRow) -> Unit = { ad ->
        if (adSource != null && ad.id !in hidingAds) {
            hidingAds = hidingAds + ad.id
            scope.launch {
                try {
                    if (adSource.hideFeedAd(ad.id)) hiddenAds = hiddenAds + ad.id
                    else snackbarHost?.showSnackbar(adHideFailedMessage)
                } finally { hidingAds = hidingAds - ad.id }
            }
        }
    }
    val openAd: (OwnerAdRow) -> Unit = { ad ->
        if (ad.clickUrl.startsWith("https://", ignoreCase = true)) {
            runCatching { uriHandler.openUri(ad.clickUrl) }.onSuccess {
                scope.launch { adSource?.recordFeedAd(ad.id, "CLICK") }
            }.onFailure { scope.launch { snackbarHost?.showSnackbar(adOpenFailedMessage) } }
        }
    }
    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
        }
    }
    val showScrollTop by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex >= 4 }
    }

    // A single unified feed replaces the hidden Following/For You toggle.
    // Reset an older saved Following preference so users cannot get stuck in a hidden filter.
    LaunchedEffect(viewModel) { viewModel.setFeedType(FeedType.LATEST) }

    LaunchedEffect(shouldLoadMore, feed.size) {
        if (shouldLoadMore && feed.isNotEmpty()) viewModel.loadMore()
    }

    NexaPullToRefresh(
        refreshing = isRefreshing,
        onRefresh = viewModel::refreshHome,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item(key = "home_header") {
                HomeHeader(
                    unread = unread,
                    onOpenLabs = onOpenLabs,
                    onSearch = onSearch,
                    onNotifications = onNotifications
                )
            }

            if (remoteMode && !online) {
                item(key = "offline_read_notice") {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Text(
                            text = stringResource(R.string.home_offline_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg, vertical = 6.dp)
                        )
                    }
                }
            }
            if (!remoteMode) {
                item {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        LocalDataBanner(
                            text = stringResource(R.string.home_local_feed_notice),
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs)
                        )
                    }
                }
            }

            item(key = "home_composer") {
                CreatePostCard(
                    currentUser = currentUser,
                    onCreatePost = onCreatePost,
                    onCreatePostPhoto = onCreatePostPhoto,
                    onCreateStory = onCreateStory
                )
            }
            item(key = "gutter_after_composer") {
                Spacer(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.background))
            }

            // Keep the social feed intact regardless of wellbeing preferences.
            item(key = "home_stories") {
                StoryTray(
                    stories = stories,
                    currentUser = currentUser,
                    onCreateStory = onCreateStory,
                    onOpenStory = onOpenStory
                )
            }
            item(key = "gutter_after_stories") {
                Spacer(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.background))
            }

            item(key = "feed_section_title") {
                FeedSectionTitle(
                    isRefreshing = isRefreshing,
                    onRefresh = viewModel::refreshHome,
                    onGathering = onOpenGatherings.takeIf { showGatheringShortcut }
                )
            }

            topAds.forEach { ad ->
                item(key = "feed_ad:" + ad.id) {
                    FeedAdvertisementCard(ad, { hideAd(ad) }, { openAd(ad) }, ad.id in hidingAds)
                }
            }
            if (feed.isEmpty()) {
                inlineAds.firstOrNull()?.let { ad ->
                    item(key = "feed_ad:" + ad.id) { FeedAdvertisementCard(ad, { hideAd(ad) }, { openAd(ad) }, ad.id in hidingAds) }
                }
                if (isRefreshing) {
                    items(3, key = { "feed_skeleton_$it" }) {
                        PostSkeletonCard()
                    }
                } else {
                    item(key = "feed_empty") {
                        NexaEmptyState(
                            icon = Icons.Filled.Groups,
                            title = stringResource(R.string.home_empty_title),
                            body = stringResource(R.string.home_empty_body),
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                            action = {
                                NexaPrimaryButton(
                                    text = stringResource(R.string.home_create_first_post),
                                    onClick = onCreatePost,
                                    icon = Icons.Filled.Edit
                                )
                            }
                        )
                    }
                }
            } else {
                feed.forEachIndexed { index, post ->
                    item(key = post.id) {
                        val previewFlow = remember(post.id, post.commentCount, userId) { viewModel.observeCommentPreview(post.id, post.commentCount) }
                        val commentPreview by previewFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                        PostCard(
                            post = post,
                            commentPreview = commentPreview.take(1),
                            previewLimit = 1,
                            onLike = { viewModel.toggleLike(post.id) },
                            onReaction = { emoji -> viewModel.toggleLike(post.id, emoji) },
                            onComment = { focusCommentInput = false; commentsPostId = post.id },
                            onQuickComment = { focusCommentInput = true; commentsPostId = post.id },
                            onShare = {
                                com.nexa.social.ui.share.requestPostShare(post.id, post.text)
                            },
                            onSave = { viewModel.toggleSave(post.id) },
                            onDelete = if (post.author.id == userId) {
                                { postToDelete = post }
                            } else {
                                null
                            },
                            onOpenProfile = onOpenProfile,
                            onOpenPost = { onOpenPost(post.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // First campaign after three posts; subsequent campaigns at least six posts apart.
                    val adIndex = if (index == minOf(2, feed.lastIndex)) 0
                        else if (index >= 8 && (index - 2) % 6 == 0) (index - 2) / 6 else -1
                    inlineAds.getOrNull(adIndex)?.let { ad ->
                        item(key = "feed_ad:" + ad.id) {
                            FeedAdvertisementCard(ad, { hideAd(ad) }, { openAd(ad) }, ad.id in hidingAds)
                        }
                    }
                }
                if (isLoadingMore) {
                    item(key = "feed_loading_more") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = NexaSpacing.lg),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(NexaSpacing.sm))
                            Text(
                                text = stringResource(R.string.home_loading_more),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showScrollTop,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = NexaSpacing.xl)
        ) {
            Surface(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                shape = RoundedCornerShape(NexaRadius.pill),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.home_scroll_to_top),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    commentsPostId?.let { id ->
        key(id) {
            val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val commentOwner = remember(id) { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
            DisposableEffect(commentOwner) { onDispose { commentOwner.viewModelStore.clear() } }
            val creationExtras = remember(context) { MutableCreationExtras().apply {
                set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, context.applicationContext as android.app.Application)
            } }
            val commentModel: PostDetailViewModel = viewModel(viewModelStoreOwner = commentOwner,
                factory = PostDetailViewModel.factory(id), extras = creationExtras)
            ModalBottomSheet(onDismissRequest = { commentsPostId = null }, sheetState = sheet,
                containerColor = MaterialTheme.colorScheme.surface) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(0.90f)) {
                    PostDetailScreen(postId = id, onBack = { commentsPostId = null },
                        onOpenProfile = { user -> commentsPostId = null; onOpenProfile(user) },
                        viewModel = commentModel, commentsOnly = true, focusComposer = focusCommentInput)
                }
            }
        }
    }

    postToDelete?.let { post ->
        NexaConfirmDialog(
            title = stringResource(R.string.post_delete),
            message = stringResource(R.string.post_delete_confirm),
            destructive = true,
            confirmLabel = stringResource(R.string.post_delete),
            onConfirm = {
                postToDelete = null
                viewModel.deletePost(post.id)
            },
            onDismiss = { postToDelete = null }
        )
    }
}

private val InstagramRingColors = listOf(
    Color(0xFFF58529),
    Color(0xFFDD2A7B),
    Color(0xFF8134AF),
    Color(0xFF515BD4)
)

@Composable
private fun HomeHeader(
    unread: Int,
    onOpenLabs: () -> Unit,
    onSearch: () -> Unit,
    onNotifications: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.md, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NexaWordmark(
                    modifier = Modifier.weight(1f),
                    markSize = 36.dp,
                    showYear = false
                )
                HeaderCircleButton(
                    onClick = onOpenLabs,
                    icon = Icons.Filled.AutoAwesome,
                    contentDescription = stringResource(R.string.labs_badge),
                    tint = colors.primary
                )
                HeaderCircleButton(
                    onClick = onSearch,
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = colors.onSurface
                )
                NotificationButton(unread = unread, onClick = onNotifications)
            }
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.6.dp,
                color = colors.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun NotificationButton(unread: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val circleContent: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                NotificationIcon()
            }
        }
        if (unread > 0) {
            BadgedBox(
                badge = {
                    Badge(containerColor = Color(0xFFE53935), contentColor = Color.White) {
                        Text(
                            text = if (unread > 99) "99+" else unread.toString(),
                            maxLines = 1,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) {
                circleContent()
            }
        } else {
            circleContent()
        }
    }
}

@Composable
private fun NotificationIcon() {
    Icon(
        imageVector = Icons.Filled.Notifications,
        contentDescription = stringResource(R.string.notifications_title),
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp)
    )
}

@Composable
private fun HeaderCircleButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun StoryTray(
    stories: List<StoryGroup>,
    currentUser: User?,
    onCreateStory: () -> Unit,
    onOpenStory: (String) -> Unit
) {
    val ownStory = stories.firstOrNull { group -> group.stories.any { it.isMine } }
    val otherStories = stories.filterNot { group -> group.stories.any { it.isMine } }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.stories_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                if (stories.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = colors.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = stories.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = NexaSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "create_story") {
                    if (ownStory == null) {
                        CreateStoryTile(currentUser = currentUser, onClick = onCreateStory)
                    } else {
                        StoryPreviewTile(
                            group = ownStory,
                            onClick = { onOpenStory(ownStory.author.id) },
                            isOwnStory = true,
                            onAddStory = onCreateStory
                        )
                    }
                }
                items(otherStories.sortedByDescending { it.hasUnseen }, key = { it.author.id }) { group ->
                    StoryPreviewTile(
                        group = group,
                        onClick = { onOpenStory(group.author.id) }
                    )
                }
            }
        }
    }
}

/** Facebook-style Create Story card with real user photo and overlapping Instagram gradient + button. */
@Composable
private fun CreateStoryTile(currentUser: User?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val avatarUrl = currentUser?.avatarUri?.takeIf { it.isNotBlank() }
    val displayName = currentUser?.displayName?.ifBlank { currentUser.username } ?: "N"
    Box(
        modifier = Modifier
            .width(108.dp)
            .height(166.dp)
            .clip(shape)
            .background(colors.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.68f)
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.primary.copy(alpha = 0.3f), colors.surfaceVariant)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl != null) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))
                                )
                            )
                    )
                } else {
                    NexaAvatar(displayName = displayName, avatarUri = null, size = 54.dp)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.32f)
                    .background(colors.surface)
                    .padding(top = 14.dp, bottom = 8.dp, start = 6.dp, end = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.story_create_short),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 56.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .padding(3.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(InstagramRingColors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.story_create_title),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Full-bleed Facebook story card fused with Instagram's iconic glowing gradient avatar ring. */
@Composable
private fun StoryPreviewTile(
    group: StoryGroup,
    onClick: () -> Unit,
    isOwnStory: Boolean = false,
    onAddStory: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val preview = if (isOwnStory) {
        group.stories.lastOrNull()?.takeIf { !it.imageUri.isNullOrBlank() }
    } else {
        group.stories.lastOrNull { !it.imageUri.isNullOrBlank() }
    }
    val ringBrush = if (group.hasUnseen) {
        Brush.linearGradient(InstagramRingColors)
    } else {
        Brush.linearGradient(listOf(colors.outlineVariant, colors.outlineVariant))
    }
    Box(
        modifier = Modifier
            .width(108.dp)
            .height(166.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.85f),
                        Color(0xFF1A1633)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.4f),
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        if (preview != null) {
            AsyncImage(
                model = preview.imageUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val storyText = group.stories.lastOrNull()?.text
            if (!storyText.isNullOrBlank()) {
                Text(
                    text = storyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = NexaSpacing.sm)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(ringBrush)
                .padding(2.5.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .padding(1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            NexaAvatar(
                displayName = group.author.displayName,
                avatarUri = group.author.avatarUri,
                size = 34.dp
            )
        }
        if (isOwnStory && onAddStory != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(InstagramRingColors))
                    .border(1.5.dp, Color.White, CircleShape)
                    .clickable(role = Role.Button, onClick = onAddStory),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.story_create_title),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            text = if (isOwnStory) stringResource(R.string.story_add_short) else group.author.displayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 9.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun CreatePostCard(
    currentUser: User?,
    onCreatePost: () -> Unit,
    onCreatePostPhoto: () -> Unit,
    onCreateStory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentUser != null) {
                    NexaAvatar(
                        displayName = currentUser.displayName.ifBlank { currentUser.username },
                        avatarUri = currentUser.avatarUri,
                        size = 42.dp
                    )
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onCreatePost),
                    shape = RoundedCornerShape(50),
                    color = colors.surfaceVariant.copy(alpha = 0.65f),
                    contentColor = colors.onSurfaceVariant
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (currentUser == null) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            stringResource(R.string.home_create_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.6.dp,
                color = colors.outlineVariant.copy(alpha = 0.45f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Button, onClick = onCreatePostPhoto),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.AddPhotoAlternate,
                        contentDescription = stringResource(R.string.home_photo_shortcut),
                        tint = Color(0xFF28B463),
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        stringResource(R.string.post_add_image),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
                Box(
                    Modifier
                        .width(0.8.dp)
                        .height(22.dp)
                        .background(colors.outlineVariant.copy(alpha = 0.5f))
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Button, onClick = onCreateStory),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = stringResource(R.string.story_create_title),
                        tint = Color(0xFFDD2A7B),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        stringResource(R.string.home_story_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedSectionTitle(
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit,
    onGathering: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val rotation = if (isRefreshing) {
        val transition = rememberInfiniteTransition(label = "refresh_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing)
            ),
            label = "refresh_angle"
        ).value
    } else 0f
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.feed_posts_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onGathering != null) {
                    IconButton(onClick = onGathering, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.Event, contentDescription = stringResource(R.string.home_gathering_label), tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = onRefresh, enabled = !isRefreshing, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_refresh_home),
                        tint = if (isRefreshing) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).rotate(rotation)
                    )
                }
            }
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.6.dp,
                color = colors.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun PostSkeletonCard() {
    val transition = rememberInfiniteTransition(label = "feed_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    val blockColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
            ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(blockColor))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.width(140.dp).height(13.dp).clip(RoundedCornerShape(6.dp)).background(blockColor))
                    Box(Modifier.width(86.dp).height(10.dp).clip(RoundedCornerShape(6.dp)).background(blockColor))
                }
            }
            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(6.dp)).background(blockColor))
            Box(Modifier.fillMaxWidth(0.76f).height(14.dp).clip(RoundedCornerShape(6.dp)).background(blockColor))
            Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp)).background(blockColor))
        }
    }
}

@Composable
private fun UpcomingGatheringCard(
    gathering: Gathering,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexaCard(modifier = modifier, onClick = onOpen) {
        Text(
            text = stringResource(R.string.home_gathering_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(NexaSpacing.xs))
        Text(
            text = gathering.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(NexaSpacing.xs))
        Text(
            text = TimeUtils.dateTime(gathering.startsAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (gathering.location.isNotBlank()) {
            Text(
                text = gathering.location,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
