package com.nexa.social.feature.home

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Event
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
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaConfirmDialog
import com.nexa.social.ui.components.NexaEmptyState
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
    val shareFailedMessage = stringResource(R.string.post_share_failed)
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
                    else snackbarHost?.showSnackbar("تعذر إخفاء الإعلان، حاول مجدداً")
                } finally { hidingAds = hidingAds - ad.id }
            }
        }
    }
    val openAd: (OwnerAdRow) -> Unit = { ad ->
        if (ad.clickUrl.startsWith("https://", ignoreCase = true)) {
            runCatching { uriHandler.openUri(ad.clickUrl) }.onSuccess {
                scope.launch { adSource?.recordFeedAd(ad.id, "CLICK") }
            }.onFailure { scope.launch { snackbarHost?.showSnackbar("تعذر فتح رابط الإعلان") } }
        }
    }
    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            layout.totalItemsCount > 0 && last >= layout.totalItemsCount - 3
        }
    }

    // A single unified feed replaces the hidden Following/For You toggle.
    // Reset an older saved Following preference so users cannot get stuck in a hidden filter.
    LaunchedEffect(viewModel) { viewModel.setFeedType(FeedType.LATEST) }

    LaunchedEffect(shouldLoadMore, feed.size) {
        if (shouldLoadMore && feed.isNotEmpty()) viewModel.loadMore()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                Text("بدون إنترنت • عرض المحتوى المحمّل سابقًا", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
        if (!remoteMode) {
            item {
                LocalDataBanner(
                    text = stringResource(R.string.home_local_feed_notice),
                    modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                )
            }
        }

        // Keep the social feed intact regardless of wellbeing preferences.
        // Focus and intention remain available in Wellbeing, not as blocking home banners.
        item(key = "home_stories") {
            StoryTray(stories = stories, onCreateStory = onCreateStory, onOpenStory = onOpenStory)
        }
        item(key = "home_composer") {
            CreatePostCard(
                onCreatePost = onCreatePost,
                onCreatePostPhoto = onCreatePostPhoto,
                modifier = Modifier.padding(horizontal = NexaSpacing.lg)
            )
        }

        item(key = "feed_section_title") {
            FeedSectionTitle(Modifier.padding(horizontal = NexaSpacing.lg), onRefresh = viewModel::refreshHome,
                onGathering = onOpenGatherings.takeIf { showGatheringShortcut })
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
            item {
                NexaEmptyState(
                    icon = Icons.Filled.Groups,
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                )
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
                        if (sharePost(context, post.id, post.text)) {
                            viewModel.recordShare(post.id)
                        } else {
                            scope.launch { snackbarHost?.showSnackbar(shareFailedMessage) }
                        }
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

@Composable
private fun HomeHeader(
    unread: Int,
    onOpenLabs: () -> Unit,
    onSearch: () -> Unit,
    onNotifications: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
    ) {
        NexaWordmark(
            modifier = Modifier.weight(1f),
            markSize = 39.dp,
            showYear = false
        )
        CompactIconButton(
            onClick = onOpenLabs,
            icon = Icons.Filled.AutoAwesome,
            contentDescription = stringResource(R.string.labs_badge)
        )
        CompactIconButton(
            onClick = onSearch,
            icon = Icons.Filled.Search,
            contentDescription = stringResource(R.string.action_search)
        )
        NotificationButton(unread = unread, onClick = onNotifications)
    }
}

@Composable
private fun NotificationButton(unread: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            if (unread > 0) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(text = if (unread > 99) "99+" else unread.toString())
                        }
                    }
                ) {
                    NotificationIcon()
                }
            } else {
                NotificationIcon()
            }
        }
    }
}

@Composable
private fun NotificationIcon() {
    Icon(
        imageVector = Icons.Filled.Notifications,
        contentDescription = stringResource(R.string.notifications_title),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(23.dp)
    )
}

@Composable
private fun CompactIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    emphasized: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (emphasized) androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                ) else androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.83f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (emphasized) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun StoryTray(
    stories: List<StoryGroup>,
    onCreateStory: () -> Unit,
    onOpenStory: (String) -> Unit
) {
    val ownStory = stories.firstOrNull { group -> group.stories.any { it.isMine } }
    val otherStories = stories.filterNot { group -> group.stories.any { it.isMine } }
    val compact = stories.isEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = NexaSpacing.xxs, bottom = NexaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else NexaSpacing.xs)
    ) {
        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.stories_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stories.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = NexaSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            item(key = "create_story") {
                if (ownStory == null) {
                    CreateStoryTile(compact = compact, onClick = onCreateStory)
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

/** A short create tile when no stories exist; never repeat "قصتك" in a heading. */
@Composable
private fun CreateStoryTile(compact: Boolean, onClick: () -> Unit) {
    val height = if (compact) 82.dp else 126.dp
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .width(if (compact) 116.dp else 102.dp)
            .height(height)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.surfaceVariant,
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(NexaSpacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(39.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.story_create_title),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(25.dp)
                )
            }
            Text(
                text = stringResource(R.string.story_add_short),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/** Real story thumbnail instead of an empty avatar-only circle. */
@Composable
private fun StoryPreviewTile(
    group: StoryGroup,
    onClick: () -> Unit,
    isOwnStory: Boolean = false,
    onAddStory: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    val preview = if (isOwnStory) {
        group.stories.lastOrNull()?.takeIf { !it.imageUri.isNullOrBlank() }
    } else {
        group.stories.lastOrNull { !it.imageUri.isNullOrBlank() }
    }
    Box(
        modifier = Modifier
            .width(102.dp)
            .height(126.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            )
            .border(
                width = if (group.hasUnseen) 2.dp else 1.dp,
                color = if (group.hasUnseen) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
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
                    maxLines = 4,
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
                .height(62.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )
        NexaAvatar(
            displayName = group.author.displayName,
            avatarUri = group.author.avatarUri,
            size = 30.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(NexaSpacing.xs)
        )
        if (isOwnStory && onAddStory != null) {
            IconButton(
                onClick = onAddStory,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(NexaSpacing.xs)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.story_create_title),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = if (isOwnStory) stringResource(R.string.story_add_short) else group.author.displayName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(NexaSpacing.sm)
        )
    }
}

@Composable
private fun CreatePostCard(
    onCreatePost: () -> Unit,
    onCreatePostPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), shape)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onCreatePost),
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceVariant,
            contentColor = colors.onSurface
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null,
                    tint = colors.primary, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.home_create_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer
        ) {
            IconButton(onClick = onCreatePostPhoto, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.AddPhotoAlternate,
                    contentDescription = stringResource(R.string.home_photo_shortcut),
                    modifier = Modifier.size(25.dp))
            }
        }
    }
}

@Composable
private fun FeedSectionTitle(modifier: Modifier = Modifier, onRefresh: () -> Unit, onGathering: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(top = NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
    ) {
        Box(
            Modifier.size(width = 5.dp, height = 23.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(colors.primary, colors.tertiary)))
        )
        Text(
            text = stringResource(R.string.feed_posts_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onGathering != null) IconButton(onClick = onGathering) { Icon(Icons.Filled.Event, contentDescription = stringResource(R.string.home_gathering_label), tint = colors.primary) }
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh_home), tint = colors.onSurface) }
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
