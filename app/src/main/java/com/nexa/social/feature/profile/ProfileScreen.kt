package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.common.Resource
import com.nexa.social.core.common.formatCompactCount
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.core.ui.rememberRemoteMode
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaCover
import com.nexa.social.ui.components.NexaVerifiedBadge
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaPullToRefresh
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.OnlineAvatar
import com.nexa.social.ui.components.initialsOf
import com.nexa.social.ui.share.sharePost
import com.nexa.social.ui.theme.NexaSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    targetUserId: String?,
    onBack: (() -> Unit)?,
    onEditProfile: () -> Unit,
    onCreateAccount: () -> Unit,
    onSettings: () -> Unit = {},
    onOpenLabs: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenPost: (String) -> Unit = {},
    onOpenFollowers: (String) -> Unit = {},
    onOpenFollowing: (String) -> Unit = {},
    onOpenConversation: (String) -> Unit = {},
    onCreateStory: () -> Unit = {},
    onOpenStory: (String) -> Unit = {},
    onCreatePost: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenProfileDetails: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenOwnerDashboard: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.factory(targetUserId),
        key = targetUserId ?: "self"
    ),
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory)
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    val savedPosts by viewModel.savedPosts.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val isGuest by viewModel.isGuest.collectAsStateWithLifecycle()
    val isOwnProfile by viewModel.isOwnProfile.collectAsStateWithLifecycle()
    val isFollowing by viewModel.isFollowing.collectAsStateWithLifecycle()
    val followRequestPending by viewModel.isFollowRequestPending.collectAsStateWithLifecycle()
    val followersCount by viewModel.followersCount.collectAsStateWithLifecycle()
    val followingCount by viewModel.followingCount.collectAsStateWithLifecycle()
    val followBusy by viewModel.followBusy.collectAsStateWithLifecycle()
    val followError by viewModel.followError.collectAsStateWithLifecycle()
    val incomingFollowRequests by viewModel.incomingFollowRequests.collectAsStateWithLifecycle()
    val followRequestsLoading by viewModel.followRequestsLoading.collectAsStateWithLifecycle()
    val followRequestError by viewModel.followRequestError.collectAsStateWithLifecycle()
    val followRequestActionId by viewModel.followRequestActionId.collectAsStateWithLifecycle()
    val canMessage by viewModel.canMessage.collectAsStateWithLifecycle()
    val messageBusy by viewModel.messageBusy.collectAsStateWithLifecycle()
    val messageError by viewModel.messageError.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val remoteMode = rememberRemoteMode()
    val profileExperienceDataSource = rememberAppContainer().profileExperienceDataSource
    val ownerAdminDataSource = rememberAppContainer().ownerAdminDataSource
    val safetyRepository = rememberAppContainer().safetyRepository
    val blockedIds by remember(safetyRepository){safetyRepository.observeBlockedIds()}.collectAsStateWithLifecycle(initialValue=emptySet())

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var fullImageUri by remember { mutableStateOf<String?>(null) }
    var fullImageTitle by remember { mutableStateOf("") }
    var showProfileMenu by rememberSaveable { mutableStateOf(false) }
    var showProfileActions by rememberSaveable { mutableStateOf(false) }
    var showBlockConfirmation by rememberSaveable { mutableStateOf(false) }
    var blockBusy by remember { mutableStateOf(false) }

    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val shareFailedMessage = stringResource(R.string.post_share_failed)
    val followErrorMessage = stringResource(R.string.follow_action_failed)
    val messageErrorMessage = stringResource(R.string.profile_message_failed)
    val profileLinkCopied = stringResource(R.string.profile_link_copied)
    val usernameCopiedMessage = stringResource(R.string.profile_username_copied)
    val blockSuccessMessage = stringResource(R.string.profile_block_success)
    val blockFailedMessage = stringResource(R.string.profile_block_failed)
    val profileShareTitle = stringResource(R.string.profile_share_title)
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(followError) {
        if (followError) {
            snackbarHost?.showSnackbar(followErrorMessage)
            viewModel.consumeFollowError()
        }
    }

    LaunchedEffect(messageError) {
        if (messageError) {
            snackbarHost?.showSnackbar(messageErrorMessage)
            viewModel.consumeMessageError()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.conversationOpened.collect { conversationId ->
            onOpenConversation(conversationId)
        }
    }

    val current = user
    var ownerBadgeVerified by remember(current?.id) { mutableStateOf(false) }
    LaunchedEffect(current?.id, ownerAdminDataSource) {
        ownerBadgeVerified = current?.let { profile ->
            ownerAdminDataSource?.isUserVerified(profile.id) == true
        } ?: false
    }
    val showOwnerTools = isOwnProfile
    val container = rememberAppContainer()
    val storyGroups by remember(container.storyRepository){container.storyRepository.observeStoryGroups()}.collectAsStateWithLifecycle(initialValue=emptyList())
    val activeStory=storyGroups.firstOrNull{it.author.id==current?.id && it.stories.any{story->!story.isExpired()}}
    var overview by remember(current?.id) { mutableStateOf<com.google.gson.JsonObject?>(null) }
    var cosmetics by remember(current?.id) { mutableStateOf<com.google.gson.JsonObject?>(null) }
    var profileRefresh by remember(current?.id) { mutableIntStateOf(0) }
    var gridPosts by rememberSaveable(current?.id) { mutableStateOf(false) }
    var previewVisitor by rememberSaveable(current?.id) { mutableStateOf(false) }
    var showArchive by remember { mutableStateOf(false) }
    var showFieldPrivacy by remember { mutableStateOf(false) }
    var showVisitorPrivacy by remember { mutableStateOf(false) }
    var showActivity by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf(com.nexa.social.domain.model.ReportReason.HARASSMENT) }
    var reportNote by remember { mutableStateOf("") }
    var reportBusy by remember { mutableStateOf(false) }
    var showPostAction by remember { mutableStateOf<Post?>(null) }
    var actionBusy by remember { mutableStateOf(false) }
    var reelRows by remember(current?.id) { mutableStateOf<List<com.nexa.social.domain.model.Clip>?>(null) }
    var reelLoading by remember(current?.id) { mutableStateOf(false) }
    var reelMore by remember(current?.id) { mutableStateOf(true) }
    val isPlatformOwner = overview?.get("is_owner")?.asBoolean == true
    val canViewContent = showOwnerTools || (overview?.get("can_view")?.asBoolean ?: (!remoteMode && current?.isPrivateAccount != true))
    val canMessageProfile = canMessage && (overview?.get("can_message")?.asBoolean ?: !remoteMode)
    val pinnedIds = overview?.getAsJsonArray("pinned")?.map { it.asString }?.toSet().orEmpty()
    val profilePosts = posts.sortedWith(compareByDescending<Post> { it.id in pinnedIds }.thenByDescending { it.createdAt })
    LaunchedEffect(current?.id,profileRefresh, isFollowing) {
        val id=current?.id ?: return@LaunchedEffect
        while(true){
            overview=ownerAdminDataSource?.profileOverview(id)
            cosmetics=ownerAdminDataSource?.profileCosmetics(id)
            kotlinx.coroutines.delay(15000)
        }
    }
    LaunchedEffect(current?.id,selectedTab,canViewContent,profileRefresh) {
        if(selectedTab==2 && canViewContent && current!=null){
            reelLoading=true
            try { reelRows=container.clipRepository.profileClips(current.id,0);reelMore=(reelRows?.size ?: 0)>=30 } finally { reelLoading=false }
        }
    }

    if ((!showOwnerTools || previewVisitor) && selectedTab == 3) {
        selectedTab = 0
    }

    if (current == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack != null) {
                com.nexa.social.ui.components.NexaTopBar(title = stringResource(R.string.nav_profile), onBack = onBack)
            }
            if (viewModel.isSelf && isGuest) {
                NexaEmptyState(
                    icon = Icons.Filled.Person,
                    title = stringResource(R.string.profile_guest_title),
                    body = stringResource(R.string.profile_guest_body),
                    action = {
                        NexaPrimaryButton(
                            text = stringResource(R.string.profile_guest_action),
                            onClick = onCreateAccount
                        )
                    }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.nexa.social.ui.components.NexaLoadingState(label = stringResource(R.string.nav_profile))
                }
            }
        }
        return
    }

    LaunchedEffect(current.id, showOwnerTools, profileExperienceDataSource) {
        if (!showOwnerTools) {
            profileExperienceDataSource?.recordEvent(current.id, "PROFILE_VIEW")
        }
    }

    var profileStatusLabel by remember(current.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(current.id, profileExperienceDataSource) {
        val status = profileExperienceDataSource?.loadRows("nexa_profile_status", current.id)?.firstOrNull()
        val expires = status?.get("expires_at")?.takeIf { !it.isJsonNull }?.asString
        val active = expires.isNullOrBlank() || runCatching {
            java.time.Instant.parse(expires).isAfter(java.time.Instant.now())
        }.getOrDefault(false)
        profileStatusLabel = status?.takeIf { active && (isOwnProfile || it.get("is_visible")?.asBoolean != false) }?.let { row ->
            val code = row.get("status_code")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
            val custom = row.get("custom_text")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val label = custom.ifBlank {
                when (code) {
                    "AVAILABLE" -> "متاح للتعاون"
                    "LOOKING" -> "أبحث عن فرصة"
                    "BUSY" -> "مشغول حالياً"
                    "VACATION" -> "في إجازة"
                    "UNAVAILABLE" -> "غير متاح مؤقتاً"
                    "IDEA" -> "أفكر في فكرة جديدة"
                    "PROJECT" -> "أعمل على مشروع"
                    "LEARNING" -> "أتعلم شيئاً جديداً"
                    "CONSULTING" -> "متاح للاستشارات"
                    "REST" -> "في راحة"
                    else -> code
                }
            }
            "${row.get("emoji")?.takeUnless { it.isJsonNull }?.asString.orEmpty()} $label".trim()
        }
    }

    val copyProfileLink: () -> Unit = {
        clipboard.setText(AnnotatedString(DeepLinkRouter.userLink(current.id)))
        scope.launch { snackbarHost?.showSnackbar(profileLinkCopied) }
    }

    val copyUsername: () -> Unit = {
        clipboard.setText(AnnotatedString(current.username))
        scope.launch { snackbarHost?.showSnackbar(usernameCopiedMessage) }
    }

    val launchProfileShare: (Boolean) -> Unit = { invite ->
        val profileLink = DeepLinkRouter.userLink(current.id)
        val displayName = current.displayName.ifBlank { current.username }
        val message = if (invite) {
            context.getString(R.string.profile_invite_text, displayName, profileLink)
        } else {
            context.getString(R.string.profile_share_text, displayName, profileLink)
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            putExtra(Intent.EXTRA_SUBJECT, profileShareTitle)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, profileShareTitle))
        }.onFailure {
            scope.launch { snackbarHost?.showSnackbar(shareFailedMessage) }
        }
    }

    val profileBlocked = current.id in blockedIds
    val ownerActions = showOwnerTools && !previewVisitor
    val allowedContent = canViewContent && !profileBlocked
    val visibleProfilePosts = profilePosts.filter { !previewVisitor || it.audience == com.nexa.social.domain.model.Audience.PUBLIC_LOCAL }
    val blockProfile: () -> Unit = {
        if (!blockBusy && !showOwnerTools && !isOwnProfile) {
            scope.launch {
                blockBusy = true
                val result = runCatching { if(profileBlocked) safetyRepository.unblock(current.id) else safetyRepository.block(UserSummary.from(current)) }.getOrNull()
                blockBusy = false
                showBlockConfirmation = false
                if (result is Resource.Success<*>) {
                    snackbarHost?.showSnackbar(if(profileBlocked) "تم إلغاء الحظر" else blockSuccessMessage)
                    if(!profileBlocked)onBack?.invoke()
                } else {
                    snackbarHost?.showSnackbar(blockFailedMessage)
                }
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val frame=cosmetics.profileValue("frame")
    val themeColor=when(cosmetics.profileValue("theme")){"ocean_theme"->Color(0xFF159BB7);"rose_theme"->Color(0xFFE45492);else->primaryColor}
    val avatarGradient = remember(current.id,activeStory?.hasUnseen,activeStory?.author?.id,primaryColor,secondaryColor,frame,themeColor) {
        Brush.linearGradient(when {
            activeStory?.hasUnseen==true -> listOf(Color(0xFF2DA8FF),Color(0xFFB650FF),Color(0xFFF7B84B))
            frame=="gold_frame" -> listOf(Color(0xFFFFD66C),Color(0xFFAA7422),Color(0xFFFFE7A0))
            frame=="aurora_frame" -> listOf(Color(0xFF63E1F4),Color(0xFFA078FF),Color(0xFF6EE4A0))
            activeStory!=null -> listOf(primaryColor,secondaryColor)
            else -> listOf(themeColor.copy(alpha=.65f),secondaryColor.copy(alpha=.45f))
        })
    }
    
    val darkCardBg = MaterialTheme.colorScheme.surface
    val neonPurple = MaterialTheme.colorScheme.primary
    val neonBlue = MaterialTheme.colorScheme.secondary

    val totalLikes = remember(posts) { posts.sumOf { it.likeCount } }

    if (showProfileMenu && ownerActions) {
        Dialog(onDismissRequest = { showProfileMenu = false }) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f))
                        .clickable { showProfileMenu = false }
                )
                AnimatedVisibility(
                    visible = showProfileMenu,
                    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn()
                ) {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(320.dp),
                        shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 12.dp
                    ) {
                Column(
                    modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Nexa", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Connect • Share • Belong", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { showProfileMenu = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "إغلاق القائمة")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    @Composable
                    fun MenuEntry(label: String, icon: ImageVector, action: () -> Unit) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable { showProfileMenu = false; action() }
                                .padding(horizontal = 12.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                    }
                    MenuEntry("تفاصيل الملف الشخصي", Icons.Filled.Person, onOpenProfileDetails)
                    MenuEntry("الإنجازات والشهادات", Icons.Filled.AutoAwesome, onOpenAchievements)
                    MenuEntry("المحفوظات", Icons.Filled.Bookmark, onOpenSaved)
                    MenuEntry("الأصدقاء", Icons.Filled.Person, onOpenFriends)
                    MenuEntry("الإشعارات", Icons.Filled.Notifications, onOpenNotifications)
                    MenuEntry("Nexa Labs", Icons.Filled.GridView, onOpenLabs)
                    MenuEntry("استوديو Nexa", Icons.Filled.AutoAwesome, onOpenStudio)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    MenuEntry("الإعدادات", Icons.Filled.Settings, onSettings)
                    if (ownerActions && isPlatformOwner) {
                        MenuEntry("لوحة مالك Nexa", Icons.Filled.AdminPanelSettings, onOpenOwnerDashboard)
                    }
                }
                    }
                }
            }
        }
    }

    if (showBlockConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!blockBusy) showBlockConfirmation = false },
            title = { Text(if(profileBlocked) "إلغاء الحظر؟" else stringResource(R.string.profile_block_confirm_title)) },
            text = { Text(if(profileBlocked) "يمكن لهذا الشخص التواصل معك حسب إعدادات الخصوصية." else stringResource(R.string.profile_block_confirm_message, current.displayName.ifBlank { current.username })) },
            confirmButton = {
                TextButton(onClick = blockProfile, enabled = !blockBusy) {
                    Text(if (blockBusy) stringResource(R.string.profile_block_busy) else if(profileBlocked) "إلغاء الحظر" else stringResource(R.string.profile_block))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmation = false }, enabled = !blockBusy) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Full-screen viewer shared by profile avatar and cover image.
    fullImageUri?.let { imageUri ->
        Dialog(onDismissRequest = { fullImageUri = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = fullImageTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 56.dp, bottom = 86.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { fullImageUri = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "إغلاق", tint = Color.White)
                    }
                    Text(
                        text = fullImageTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
                androidx.compose.material3.Button(
                    onClick = {
                        runCatching {
                            val extension = if (imageUri.substringBefore('?').substringAfterLast('.', "").lowercase() in setOf("png", "webp", "gif")) {
                                imageUri.substringBefore('?').substringAfterLast('.').lowercase()
                            } else "jpg"
                            val fileName = "Nexa-${if (fullImageTitle.contains("غلاف")) "cover" else "profile"}-${System.currentTimeMillis()}.$extension"
                            val request = DownloadManager.Request(Uri.parse(imageUri))
                                .setTitle(fullImageTitle)
                                .setDescription("جارٍ حفظ الصورة في مجلد الصور")
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setAllowedOverMetered(true)
                                .setAllowedOverRoaming(false)
                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, "Nexa/$fileName")
                            (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                        }.onSuccess {
                            Toast.makeText(context, "بدأ حفظ الصورة في Pictures/Nexa", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, "تعذر حفظ الصورة؛ قد تكون الصورة غير متاحة للتنزيل", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ الصورة")
                }
            }
        }
    }

    if(showFieldPrivacy&&ownerActions)ProfilePrivacyDialog(current.id,ownerAdminDataSource,{showFieldPrivacy=false},{profileRefresh++})
    if(showVisitorPrivacy&&ownerActions)ProfileVisitorPreview(current.id,ownerAdminDataSource,{showVisitorPrivacy=false})
    if(showActivity&&ownerActions)ProfileActivityDialog(ownerAdminDataSource,{showActivity=false},onOpenPost)
    if(showQr)ProfileQrDialog(current.id,{showQr=false},{launchProfileShare(false)})
    if(showReport)AlertDialog(onDismissRequest={if(!reportBusy)showReport=false},title={Text("الإبلاغ عن الحساب")},text={
        Column {
            listOf(com.nexa.social.domain.model.ReportReason.HARASSMENT to "مضايقة",com.nexa.social.domain.model.ReportReason.SPAM to "رسائل مزعجة",com.nexa.social.domain.model.ReportReason.IMPERSONATION to "انتحال شخصية",com.nexa.social.domain.model.ReportReason.OTHER to "سبب آخر").forEach{(reason,label)->
                Row(Modifier.fillMaxWidth().clickable{reportReason=reason},verticalAlignment=Alignment.CenterVertically){androidx.compose.material3.RadioButton(selected=reportReason==reason,onClick={reportReason=reason});Text(label)}
            }
            androidx.compose.material3.OutlinedTextField(reportNote,{reportNote=it.take(1000)},label={Text("تفاصيل اختيارية")})
        }
    },confirmButton={TextButton(enabled=!reportBusy,onClick={scope.launch{reportBusy=true;try{val result=safetyRepository.submitReport(com.nexa.social.domain.model.ReportTargetType.USER,current.id,reportReason,reportNote);if(result is Resource.Success<*>){showReport=false;reportNote="";snackbarHost?.showSnackbar("تم إرسال البلاغ")}else snackbarHost?.showSnackbar("تعذر إرسال البلاغ")}finally{reportBusy=false}}}){Text("إرسال")}},dismissButton={TextButton(enabled=!reportBusy,onClick={showReport=false}){Text("إلغاء")}})
    if(showArchive && ownerActions) ProfileArchiveDialog(ownerAdminDataSource,onDismiss={showArchive=false},onChanged={profileRefresh++})
    showPostAction?.let { post ->
        AlertDialog(onDismissRequest={if(!actionBusy)showPostAction=null},title={Text("إدارة المنشور")},text={
            Column {
                TextButton(enabled=!actionBusy,onClick={scope.launch{actionBusy=true;try{val ok=ownerAdminDataSource?.profilePostAction(post.id,if(post.id in pinnedIds)"UNPIN" else "PIN")==true;if(ok){profileRefresh++;showPostAction=null}else snackbarHost?.showSnackbar("تعذر التثبيت؛ الحد ثلاثة منشورات")}finally{actionBusy=false}}}){Text(if(post.id in pinnedIds)"إلغاء التثبيت" else "تثبيت على الملف")}
                TextButton(enabled=!actionBusy,onClick={scope.launch{actionBusy=true;try{if(ownerAdminDataSource?.profilePostAction(post.id,"ARCHIVE")==true){profileRefresh++;showPostAction=null;snackbarHost?.showSnackbar("تمت الأرشفة")}else snackbarHost?.showSnackbar("تعذرت الأرشفة")}finally{actionBusy=false}}}){Text("نقل إلى الأرشيف")}
            }
        },confirmButton={TextButton(enabled=!actionBusy,onClick={showPostAction=null}){Text("إغلاق")}})
    }
    val gridState=rememberLazyGridState()
    var tabsIndex by remember(current.id){mutableIntStateOf(Int.MAX_VALUE)}
    var tabsStuck by remember(current.id){mutableStateOf(false)}
    LaunchedEffect(gridState,current.id){
        snapshotFlow { val layout=gridState.layoutInfo; val tab=layout.visibleItemsInfo.firstOrNull{it.key=="profile_tabs"}; Triple(tab?.index,tab?.offset?.y,gridState.firstVisibleItemIndex) }.collect { (index,y,first) ->
            if(index!=null)tabsIndex=index
            tabsStuck=if(y!=null)y<=0 else first>tabsIndex
        }
    }
    val profileTabs: @Composable ()->Unit = {
            ScrollableTabRow(
                selectedTabIndex = when (selectedTab) { 4 -> 3; 3 -> 4; else -> selectedTab },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = themeColor,
                edgePadding = NexaSpacing.lg,
                modifier = Modifier.padding(vertical = NexaSpacing.sm)
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.profile_posts), fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.profile_photos), fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(stringResource(R.string.profile_tab_reels), fontWeight = FontWeight.Bold) })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text(stringResource(R.string.profile_tab_about), fontWeight = FontWeight.Bold) })
                if (ownerActions) {
                    Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(stringResource(R.string.profile_saved_tab), fontWeight = FontWeight.Bold) })
                    Tab(
                        selected = false,
                        onClick = onOpenFriends,
                        text = { Text(stringResource(R.string.profile_friends), fontWeight = FontWeight.Bold) }
                    )
                }
            }
    }
    NexaPullToRefresh(
        refreshing = isRefreshing,
        onRefresh = {
            profileRefresh++
            viewModel.refreshProfile()
        },
        modifier = Modifier.fillMaxSize()
    ) {
    Box(Modifier.fillMaxSize()){
    LazyVerticalGrid(
        state=gridState,
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
    ) {
        // 1. Top Bar Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", modifier = Modifier.size(17.dp))
                        }
                    }
                    if(ownerActions) IconButton(onClick = { showProfileMenu = true }) {
                        Icon(Icons.Filled.GridView, contentDescription = "فتح قائمة الملف الشخصي", modifier = Modifier.size(19.dp))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = stringResource(R.string.nav_profile), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = copyProfileLink) {
                        Icon(Icons.Filled.Link, contentDescription = stringResource(R.string.profile_copy_link), modifier = Modifier.size(17.dp))
                    }
                    Box {
                        IconButton(onClick = { showProfileActions = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.profile_more_actions), modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = showProfileActions,
                            onDismissRequest = { showProfileActions = false }
                        ) {
                            if (!showOwnerTools && !isOwnProfile) {
                                DropdownMenuItem(
                                    text = { Text(if(profileBlocked) "إلغاء الحظر" else stringResource(R.string.profile_block)) },
                                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                    onClick = {
                                        showProfileActions = false
                                        showBlockConfirmation = true
                                    }
                                )
                            }
                            DropdownMenuItem(text={Text("رمز QR")},onClick={showProfileActions=false;showQr=true})
                            if(!showOwnerTools&&!isGuest) DropdownMenuItem(text={Text("إبلاغ عن الحساب",color=MaterialTheme.colorScheme.error)},onClick={showProfileActions=false;showReport=true})
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.profile_copy_link)) },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showProfileActions = false
                                    copyProfileLink()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.profile_share)) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    showProfileActions = false
                                    launchProfileShare(false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.profile_invite_friends)) },
                                leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                                onClick = {
                                    showProfileActions = false
                                    launchProfileShare(true)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (ownerActions && remoteMode &&
            (incomingFollowRequests.isNotEmpty() || followRequestsLoading || followRequestError)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.md),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(NexaSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("طلبات المتابعة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (incomingFollowRequests.isEmpty()) "لا توجد طلبات معلّقة"
                                    else "${incomingFollowRequests.size} طلب بانتظار موافقتك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = viewModel::refreshIncomingFollowRequests) {
                                Text("تحديث")
                            }
                        }
                        if (followRequestsLoading) {
                            Text("جارٍ تحميل الطلبات…", style = MaterialTheme.typography.bodySmall)
                        }
                        if (followRequestError) {
                            Text(
                                "تعذر تحميل الطلبات أو تنفيذ الإجراء. تحقق من الاتصال وحاول مجددًا.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        incomingFollowRequests.take(8).forEach { request ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(request.requester.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("@${request.requester.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.respondToFollowRequest(request.id, approve = false) },
                                    enabled = followRequestActionId == null
                                ) { Text("رفض") }
                                Button(
                                    onClick = { viewModel.respondToFollowRequest(request.id, approve = true) },
                                    enabled = followRequestActionId == null
                                ) { Text(if (followRequestActionId == request.id) "..." else "قبول") }
                            }
                        }
                        if (incomingFollowRequests.size > 8) {
                            Text("يُعرض أحدث 8 طلبات. حدّث القائمة بعد معالجة الطلبات.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // 2. Profile Header (Cover, Avatar, Name, Bio, Details)
        item(span = { GridItemSpan(maxLineSpan) }) {
            val coverHeight = 176.dp
            val avatarSize = 112.dp
            val avatarOverlap = 56.dp
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(coverHeight + avatarOverlap)
                ) {
                    NexaCover(
                        seed = current.id.hashCode().toLong(),
                        coverUri = current.coverUri,
                        height = coverHeight,
                        corner = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                    )
                    if (!current.coverUri.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(coverHeight)
                                .align(Alignment.TopCenter)
                                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                                .clickable {
                                    fullImageUri = current.coverUri
                                    fullImageTitle = "صورة الغلاف"
                                }
                        )
                    }

                    if (ownerActions) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(NexaSpacing.md),
                            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                        ) {
                            CoverActionChip(
                                icon = Icons.Filled.Add,
                                label = stringResource(R.string.profile_add_story),
                                onClick = onCreateStory,
                                highlighted = true
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = NexaSpacing.lg)
                            .size(avatarSize)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                .border(width = 3.dp, brush = avatarGradient, shape = CircleShape)
                                .clickable { if(activeStory!=null)onOpenStory(current.id) else current.avatarUri?.takeIf { it.isNotBlank() }?.let { fullImageUri = it; fullImageTitle = "الصورة الشخصية" } },
                            contentAlignment = Alignment.Center
                        ) {
                            OnlineAvatar(
                                userId = current.id,
                                imageUrl = current.avatarUri,
                                size = avatarSize - 10.dp,
                                showPresence = !showOwnerTools,
                                fallbackInitials = initialsOf(current.displayName),
                                presenceViewModel = presenceViewModel
                            )
                        }
                        if (ownerActions) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, avatarGradient, CircleShape)
                                    .clickable { onEditProfile() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = stringResource(R.string.profile_edit_photo),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = NexaSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = current.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ownerBadgeVerified) NexaVerifiedBadge(size = 19.dp)
                                if(cosmetics.profileValue("badge")=="star_badge")Text("⭐",style=MaterialTheme.typography.labelMedium)
                            }
                            if(isPlatformOwner) Text("مالك نيكسا", color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
                            profileStatusLabel?.takeIf{!previewVisitor}?.let { statusLabel ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = copyUsername)
                                    .padding(vertical = NexaSpacing.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
                            ) {
                                Text(
                                    text = "@${current.username}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.profile_copy_username),
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (ownerActions) {
                            Spacer(Modifier.width(NexaSpacing.sm))
                            OutlinedButton(
                                onClick = onEditProfile,
                                contentPadding = PaddingValues(horizontal = NexaSpacing.md, vertical = NexaSpacing.sm)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(NexaSpacing.xs))
                                Text(
                                    text = stringResource(R.string.profile_edit),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (current.bio.isNotBlank()) {
                        Spacer(Modifier.height(NexaSpacing.sm))
                        Text(
                            text = current.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(NexaSpacing.sm))
                    if (allowedContent && !current.website.isNullOrBlank() && current.website.startsWith("https://")) Text(current.website, color=MaterialTheme.colorScheme.primary, modifier=Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(current.website))) } },maxLines=1,overflow=TextOverflow.Ellipsis)
                    Column(verticalArrangement = Arrangement.spacedBy(NexaSpacing.xxs)) {
                        if (!current.city.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = current.city, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (current.createdAt > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                val dateStr = remember(current.createdAt) {
                                    SimpleDateFormat("dd MMMM yyyy", Locale("ar")).format(Date(current.createdAt))
                                }
                                Text(text = stringResource(R.string.profile_joined, dateStr), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    val hasPersonalDetails = !current.placeOfOrigin.isNullOrBlank() ||
                        !current.currentResidence.isNullOrBlank() ||
                        !current.birthDate.isNullOrBlank() ||
                        current.skills.orEmpty().isNotEmpty() || current.hobbies.orEmpty().isNotEmpty()
                    if (hasPersonalDetails && allowedContent && selectedTab == 4) {
                        Spacer(Modifier.height(NexaSpacing.sm))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(NexaSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                            ) {
                                Text("معلومات شخصية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                current.placeOfOrigin?.takeIf { it.isNotBlank() }?.let { value ->
                                    ProfileDetailRow("مكان المنشأ", value, Icons.Filled.Place)
                                }
                                current.currentResidence?.takeIf { it.isNotBlank() }?.let { value ->
                                    ProfileDetailRow("مكان الإقامة", value, Icons.Filled.Home)
                                }
                                current.birthDate?.takeIf { it.isNotBlank() && ownerActions }?.let { value ->
                                    val birthLabel = remember(value) {
                                        runCatching {
                                            LocalDate.parse(value)
                                                .format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale("ar")))
                                        }.getOrDefault(value)
                                    }
                                    ProfileDetailRow("تاريخ الميلاد", birthLabel, Icons.Filled.Cake)
                                }
                                current.skills.orEmpty().filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { skills ->
                                    Text("المهارات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs), verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs)) {
                                        skills.forEach { skill ->
                                            Surface(
                                                modifier = Modifier.clickable {
                                                    scope.launch {
                                                        profileExperienceDataSource?.recordEvent(current.id, "SKILL_CLICK", skill)
                                                    }
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            ) {
                                                Text(skill, modifier = Modifier.padding(horizontal = NexaSpacing.sm, vertical = NexaSpacing.xs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                                current.hobbies.orEmpty().filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { hobbies ->
                                    Text("الهوايات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs), verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs)) {
                                        hobbies.forEach { hobby ->
                                            Surface(
                                                shape = RoundedCornerShape(50.dp),
                                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                                            ) {
                                                Text(hobby, modifier = Modifier.padding(horizontal = NexaSpacing.sm, vertical = NexaSpacing.xs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(NexaSpacing.md))
                }
            }
        }

        // 3. Stats
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
            ) {
                StatBox(
                    icon = Icons.Filled.Person,
                    value = if (!isOwnProfile && followersCount == 0 && current.followersCount > 0) "—" else formatCompactCount(followersCount),
                    label = stringResource(R.string.profile_followers),
                    iconColor = neonBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenFollowers(current.id) }
                )
                StatBox(
                    icon = Icons.Filled.Person,
                    value = if (!isOwnProfile && followingCount == 0 && current.followingCount > 0) "—" else formatCompactCount(followingCount),
                    label = stringResource(R.string.profile_following),
                    iconColor = neonPurple,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenFollowing(current.id) }
                )
                StatBox(
                    icon = Icons.Filled.GridView,
                    value = formatCompactCount(posts.size),
                    label = stringResource(R.string.profile_posts),
                    iconColor = neonPurple,
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    icon = Icons.Filled.Favorite,
                    value = formatCompactCount(totalLikes),
                    label = stringResource(R.string.profile_stats_likes),
                    iconColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Action Buttons (Follow / Message)
        if (!showOwnerTools && !isGuest && !profileBlocked) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (followRequestPending) {
                            NexaSecondaryButton(text = stringResource(R.string.action_follow_requested), onClick = viewModel::toggleFollow, enabled = !followBusy)
                        } else if (isFollowing) {
                            NexaSecondaryButton(text = stringResource(R.string.action_unfollow), onClick = viewModel::toggleFollow, enabled = !followBusy)
                        } else {
                            NexaPrimaryButton(text = stringResource(R.string.action_follow), onClick = viewModel::toggleFollow, enabled = !followBusy, loading = followBusy)
                        }
                    }
                    if (canMessageProfile) {
                        Box(modifier = Modifier.weight(1f)) {
                            NexaSecondaryButton(text = stringResource(R.string.profile_message), onClick = viewModel::startConversation, icon = Icons.AutoMirrored.Filled.Chat, enabled = !messageBusy)
                        }
                    }
                }
            }
        }

        if(!showOwnerTools && !isGuest) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TextButton(onClick={showBlockConfirmation=true},enabled=!blockBusy,modifier=Modifier.fillMaxWidth().padding(horizontal=NexaSpacing.lg)) {
                    Icon(Icons.Filled.Block,contentDescription=null,tint=MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(if(profileBlocked) "إلغاء الحظر" else "حظر هذا الحساب",color=MaterialTheme.colorScheme.error)
                }
            }
        }

        if (allowedContent) item(span = { GridItemSpan(maxLineSpan) }) {
            ProfileOverviewCard(current, if(previewVisitor)null else overview, ownerActions, onOpenAchievements, onOpenProfileDetails)
        }
        if (ownerActions) item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileQuickActionChip(
                    icon = Icons.Filled.Archive,
                    label = stringResource(R.string.profile_action_archive),
                    enabled = remoteMode,
                    onClick = { showArchive = true }
                )
                ProfileQuickActionChip(
                    icon = Icons.Filled.Visibility,
                    label = stringResource(R.string.profile_action_visitor_preview),
                    enabled = remoteMode,
                    onClick = { showVisitorPrivacy = true }
                )
                ProfileQuickActionChip(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.profile_action_share),
                    enabled = true,
                    onClick = { launchProfileShare(false) }
                )
                if (remoteMode) {
                    ProfileQuickActionChip(
                        icon = Icons.Filled.PrivacyTip,
                        label = stringResource(R.string.profile_action_privacy),
                        enabled = true,
                        onClick = { showFieldPrivacy = true }
                    )
                    ProfileQuickActionChip(
                        icon = Icons.Filled.History,
                        label = stringResource(R.string.profile_action_activity),
                        enabled = true,
                        onClick = { showActivity = true }
                    )
                }
            }
        }
        if(previewVisitor) item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick={previewVisitor=false},modifier=Modifier.fillMaxWidth()){Text("إنهاء معاينة التصميم — ليست اختباراً لصلاحيات زائر حقيقي")}
        }

        if(ownerActions && !remoteMode) item(span={GridItemSpan(maxLineSpan)}){LocalDataBanner(text=stringResource(R.string.notice_local_account))}
        if(ownerActions && remoteMode)item(span={GridItemSpan(maxLineSpan)}){ProfileCosmeticsPanel(container.dailyPulseRepository,onChanged={profileRefresh++})}
        if(allowedContent && remoteMode && !previewVisitor) item(span={GridItemSpan(maxLineSpan)}) { ProfileStoryHighlights(current.id,ownerActions,onCreateStory) }
        // 6. Tabs
        item(key="profile_tabs",span = { GridItemSpan(maxLineSpan) }) {
            profileTabs()
        }

        // 7. Tab Content (Fixed spacing & empty state so no large black space appears)
        when (selectedTab) {
            0 -> {
                if (ownerActions) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs)
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(darkCardBg)
                                .border(1.dp, neonPurple.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onCreatePost),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = neonPurple, modifier = Modifier.size(20.dp))
                                Text(stringResource(R.string.create_new_post), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                
                val isLockedPrivateProfile = !allowedContent
                if (isLockedPrivateProfile) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = NexaSpacing.xl, horizontal = NexaSpacing.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("هذا الحساب خاص", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("تابع هذا الحساب وأرسل طلب متابعة لعرض منشوراته بعد الموافقة.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                } else if (visibleProfilePosts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(modifier = Modifier.padding(vertical = NexaSpacing.xl)) {
                            NexaEmptyState(
                                icon = Icons.Filled.Person,
                                title = stringResource(R.string.profile_no_posts),
                                body = stringResource(R.string.home_empty_body)
                            )
                        }
                    }
                } else {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !gridPosts,
                                onClick = { gridPosts = false },
                                leadingIcon = { Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.profile_view_mode_list), maxLines = 1) }
                            )
                            FilterChip(
                                selected = gridPosts,
                                onClick = { gridPosts = true },
                                leadingIcon = { Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.profile_view_mode_grid), maxLines = 1) }
                            )
                        }
                    }
                    items(visibleProfilePosts, key = { it.id }, span = { GridItemSpan(if (gridPosts) 1 else maxLineSpan) }) { post ->
                        Column {
                            if (post.id in pinnedIds) {
                                Text(
                                    text = "📌 منشور مثبت",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs)
                                )
                            }
                            if (gridPosts) {
                                ProfilePostGridItem(
                                    post = post,
                                    onOpenPost = { onOpenPost(post.id) },
                                    onLike = { viewModel.toggleLike(post.id) },
                                    onComment = { onOpenPost(post.id) }
                                )
                            } else {
                                com.nexa.social.ui.components.PostCard(
                                    post = post,
                                    onLike = { viewModel.toggleLike(post.id) },
                                    onReaction = { viewModel.toggleLike(post.id, it) },
                                    onComment = { onOpenPost(post.id) },
                                    onShare = { com.nexa.social.ui.share.requestPostShare(post.id, post.text) },
                                    onSave = { viewModel.toggleSave(post.id) },
                                    onOpenPost = { onOpenPost(post.id) }
                                )
                            }
                            if (ownerActions && remoteMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.md),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { showPostAction = post },
                                        contentPadding = PaddingValues(horizontal = NexaSpacing.sm, vertical = 2.dp)
                                    ) {
                                        Text("إدارة المنشور", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                val pictures=if(allowedContent) photos.filter{!previewVisitor||it.audience==com.nexa.social.domain.model.Audience.PUBLIC_LOCAL}.flatMap{p->p.allImages().mapIndexed{idx,url->Triple(p.id,idx,url)}} else emptyList()
                if(pictures.isEmpty()) item(span={GridItemSpan(maxLineSpan)}){NexaEmptyState(icon=Icons.Filled.GridView,title=if(allowedContent)"لا توجد صور" else "المحتوى غير متاح",body="")}
                items(pictures,key={"photo_"+it.first+"_"+it.second}){(id,idx,url)->
                    AsyncImage(model=url,contentDescription="صورة منشور",modifier=Modifier.padding(3.dp).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).clickable{fullImageUri=url;fullImageTitle="صورة منشور"},contentScale=ContentScale.Crop)
                }
            }
            2 -> {
                if(!allowedContent) item(span={GridItemSpan(maxLineSpan)}){Text("المحتوى غير متاح",modifier=Modifier.padding(16.dp))}
                else {
                    if(reelLoading)item(span={GridItemSpan(maxLineSpan)}){CircularProgressIndicator(Modifier.padding(20.dp))}
                    if(!reelLoading && reelRows==null)item(span={GridItemSpan(maxLineSpan)}){TextButton(onClick={profileRefresh++}){Text("تعذر التحميل • إعادة المحاولة")}}
                    if(reelRows?.isEmpty()==true)item(span={GridItemSpan(maxLineSpan)}){Text("لا توجد ريلز منشورة",modifier=Modifier.padding(16.dp))}
                    items(reelRows.orEmpty(),key={"clip_"+it.id}){clip->
                        Box(Modifier.aspectRatio(.72f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable{DeepLinkRouter.handle(Uri.parse(DeepLinkRouter.clipLink(clip.id)))},contentAlignment=Alignment.Center){
                            if(!clip.coverUrl.isNullOrBlank()) AsyncImage(clip.coverUrl,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                            Icon(Icons.Filled.PlayArrow,"تشغيل",tint=Color.White,modifier=Modifier.size(36.dp))
                            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),color=Color.Black.copy(alpha=.65f)){Text("▶ ${formatCompactCount(clip.viewCount)}   ♥ ${formatCompactCount(clip.likeCount)}",color=Color.White,modifier=Modifier.padding(6.dp))}
                        }
                    }
                    if(reelMore && !reelLoading && !reelRows.isNullOrEmpty())item(span={GridItemSpan(maxLineSpan)}){TextButton(onClick={scope.launch{reelLoading=true;try{val next=container.clipRepository.profileClips(current.id,reelRows.orEmpty().size);if(next!=null){reelRows=(reelRows.orEmpty()+next).distinctBy{it.id};reelMore=next.size>=30}}finally{reelLoading=false}}}){Text("تحميل المزيد")}}
                }
            }
            4 -> {
                if(allowedContent && profileExperienceDataSource!=null && !previewVisitor)item(span={GridItemSpan(maxLineSpan)}){ProfileExperiencePanel(current.id,ownerActions,profileExperienceDataSource)}
            }
            3 -> {
                if (savedPosts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(modifier = Modifier.padding(vertical = NexaSpacing.xl)) {
                            NexaEmptyState(
                                icon = Icons.Filled.Bookmark,
                                title = stringResource(R.string.saved_empty_title),
                                body = stringResource(R.string.saved_empty_body)
                            )
                        }
                    }
                } else {
                    items(savedPosts, key = { "saved_${it.id}" }) { post ->
                        ProfilePostGridItem(
                            post = post,
                            onOpenPost = { onOpenPost(post.id) },
                            onLike = { viewModel.toggleLike(post.id) },
                            onComment = { onOpenPost(post.id) }
                        )
                    }
                }
            }
        }

    }
    if(tabsStuck)Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(),shadowElevation=3.dp){profileTabs()}
    }
    }
}

@Composable
private fun ProfileQuickActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = colors.surfaceVariant.copy(alpha = if (enabled) 0.7f else 0.35f),
        contentColor = colors.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary.copy(alpha = if (enabled) 1f else 0.45f), modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun CoverActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    val background = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
    } else {
        Color.Black.copy(alpha = 0.55f)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = NexaSpacing.md, vertical = NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun StatBox(
    icon: ImageVector,
    value: String,
    label: String,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.34f)),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(14.dp))
                Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LargeShortcutCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    color: Color
) {
    Card(
        modifier = modifier
            .aspectRatio(2.35f)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(4.dp))
            Text(text = title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ProfilePostGridItem(
    post: Post,
    onOpenPost: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit
) {
    val imageUrl = post.imageUris.firstOrNull() ?: post.imageUri
    Box(
        modifier = Modifier
            .padding(horizontal = NexaSpacing.xs)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onOpenPost() }
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                Text(text = post.text, maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val reaction = post.myReaction
                if (reaction != null) {
                    Text(
                        text = reaction,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.clickable { onLike() }
                    )
                } else {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Like",
                        tint = if (post.likedByMe) Color.Red else Color.White,
                        modifier = Modifier.size(16.dp).clickable { onLike() }
                    )
                }
                Text(text = formatCompactCount(post.likeCount), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Comment",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp).clickable { onComment() }
                )
                Text(text = formatCompactCount(post.commentCount), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}


@Composable
private fun ProfileDetailRow(
    label: String,
    value: String,
    icon: ImageVector
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}
