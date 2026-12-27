package com.nexa.social.feature.profile

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.common.Resource
import com.nexa.social.core.common.formatCompactCount
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.core.ui.rememberRemoteMode
import com.nexa.social.domain.model.Audience
import com.nexa.social.domain.model.Clip
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.ReportReason
import com.nexa.social.domain.model.ReportTargetType
import com.nexa.social.domain.model.UserSummary
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCover
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaLoadingState
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaPullToRefresh
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.NexaVerifiedBadge
import com.nexa.social.ui.components.OnlineAvatar
import com.nexa.social.ui.components.PostCard
import com.nexa.social.ui.components.initialsOf
import com.nexa.social.ui.share.requestPostShare
import com.nexa.social.ui.theme.NexaSpacing
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class ProfileTab(val icon: ImageVector) {
    POSTS(Icons.Filled.GridView),
    PHOTOS(Icons.Filled.PhotoLibrary),
    REELS(Icons.Filled.VideoLibrary),
    ABOUT(Icons.Filled.Info),
    SAVED(Icons.Filled.Bookmark)
}

internal fun visibleProfileTabs(ownerActions: Boolean): List<ProfileTab> = if (ownerActions) {
    listOf(ProfileTab.POSTS, ProfileTab.PHOTOS, ProfileTab.REELS, ProfileTab.ABOUT, ProfileTab.SAVED)
} else {
    listOf(ProfileTab.POSTS, ProfileTab.PHOTOS, ProfileTab.REELS, ProfileTab.ABOUT)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    val container = rememberAppContainer()
    val profileExperienceDataSource = container.profileExperienceDataSource
    val ownerAdminDataSource = container.ownerAdminDataSource
    val safetyRepository = container.safetyRepository
    val blockedIds by remember(safetyRepository) { safetyRepository.observeBlockedIds() }
        .collectAsStateWithLifecycle(initialValue = emptySet())

    var selectedTab by rememberSaveable { mutableStateOf(ProfileTab.POSTS) }
    var fullImageUri by remember { mutableStateOf<String?>(null) }
    var fullImageTitle by remember { mutableStateOf("") }
    var showProfileMenu by rememberSaveable { mutableStateOf(false) }
    var showProfileActions by rememberSaveable { mutableStateOf(false) }
    var showBlockConfirmation by rememberSaveable { mutableStateOf(false) }
    var showCosmetics by rememberSaveable { mutableStateOf(false) }
    var blockBusy by remember { mutableStateOf(false) }

    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val shareFailedMessage = stringResource(R.string.post_share_failed)
    val followErrorMessage = stringResource(R.string.follow_action_failed)
    val messageErrorMessage = stringResource(R.string.profile_message_failed)
    val profileLinkCopied = stringResource(R.string.profile_link_copied)
    val usernameCopiedMessage = stringResource(R.string.profile_username_copied)
    val blockSuccessMessage = stringResource(R.string.profile_block_success)
    val blockFailedMessage = stringResource(R.string.profile_block_failed)
    val profileShareTitle = stringResource(R.string.profile_share_title)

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
    val storyGroups by remember(container.storyRepository) { container.storyRepository.observeStoryGroups() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeStory = storyGroups.firstOrNull {
        it.author.id == current?.id && it.stories.any { story -> !story.isExpired() }
    }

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
    var reportReason by remember { mutableStateOf(ReportReason.HARASSMENT) }
    var reportNote by remember { mutableStateOf("") }
    var reportBusy by remember { mutableStateOf(false) }
    var showPostAction by remember { mutableStateOf<Post?>(null) }
    var actionBusy by remember { mutableStateOf(false) }
    var reelRows by remember(current?.id) { mutableStateOf<List<Clip>?>(null) }
    var reelLoading by remember(current?.id) { mutableStateOf(false) }
    var reelMore by remember(current?.id) { mutableStateOf(true) }

    val isPlatformOwner = overview?.get("is_owner")?.asBoolean == true
    val canViewContent = showOwnerTools || (overview?.get("can_view")?.asBoolean ?: (!remoteMode && current?.isPrivateAccount != true))
    val canMessageProfile = canMessage && (overview?.get("can_message")?.asBoolean ?: !remoteMode)
    val pinnedIds = overview?.getAsJsonArray("pinned")?.map { it.asString }?.toSet().orEmpty()
    val profilePosts = posts.sortedWith(compareByDescending<Post> { it.id in pinnedIds }.thenByDescending { it.createdAt })

    LaunchedEffect(current?.id, profileRefresh, isFollowing) {
        val id = current?.id ?: return@LaunchedEffect
        while (true) {
            overview = ownerAdminDataSource?.profileOverview(id)
            cosmetics = ownerAdminDataSource?.profileCosmetics(id)
            delay(15000)
        }
    }
    LaunchedEffect(current?.id, selectedTab, canViewContent, profileRefresh) {
        if (selectedTab == ProfileTab.REELS && canViewContent && current != null) {
            reelLoading = true
            try {
                reelRows = container.clipRepository.profileClips(current.id, 0)
                reelMore = (reelRows?.size ?: 0) >= 30
            } finally {
                reelLoading = false
            }
        }
    }

    val ownerActions = showOwnerTools && !previewVisitor
    val tabs = remember(ownerActions) { visibleProfileTabs(ownerActions) }
    if (selectedTab !in tabs) selectedTab = ProfileTab.POSTS

    if (current == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack != null) {
                NexaTopBar(title = stringResource(R.string.nav_profile), onBack = onBack)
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
                    NexaLoadingState(label = stringResource(R.string.nav_profile))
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
            Instant.parse(expires).isAfter(Instant.now())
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
    val allowedContent = canViewContent && !profileBlocked
    val visibleProfilePosts = profilePosts.filter { !previewVisitor || it.audience == Audience.PUBLIC_LOCAL }
    val blockProfile: () -> Unit = {
        if (!blockBusy && !showOwnerTools && !isOwnProfile) {
            scope.launch {
                blockBusy = true
                val result = runCatching {
                    if (profileBlocked) safetyRepository.unblock(current.id)
                    else safetyRepository.block(UserSummary.from(current))
                }.getOrNull()
                blockBusy = false
                showBlockConfirmation = false
                if (result is Resource.Success<*>) {
                    snackbarHost?.showSnackbar(if (profileBlocked) "تم إلغاء الحظر" else blockSuccessMessage)
                    if (!profileBlocked) onBack?.invoke()
                } else {
                    snackbarHost?.showSnackbar(blockFailedMessage)
                }
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val frame = cosmetics.profileValue("frame")
    val themeColor = when (cosmetics.profileValue("theme")) {
        "ocean_theme" -> Color(0xFF159BB7)
        "rose_theme" -> Color(0xFFE45492)
        else -> colors.primary
    }
    val avatarGradient = remember(current.id, activeStory?.hasUnseen, activeStory?.author?.id, colors.primary, colors.secondary, frame, themeColor) {
        Brush.linearGradient(
            when {
                activeStory?.hasUnseen == true -> listOf(Color(0xFF2DA8FF), Color(0xFFB650FF), Color(0xFFF7B84B))
                frame == "gold_frame" -> listOf(Color(0xFFFFD66C), Color(0xFFAA7422), Color(0xFFFFE7A0))
                frame == "aurora_frame" -> listOf(Color(0xFF63E1F4), Color(0xFFA078FF), Color(0xFF6EE4A0))
                activeStory != null -> listOf(colors.primary, colors.secondary)
                else -> listOf(themeColor.copy(alpha = 0.72f), colors.secondary.copy(alpha = 0.55f))
            }
        )
    }
    val totalLikes = remember(posts) { posts.sumOf { it.likeCount } }

    // Modern ModalBottomSheet Menu (Replaces old Dialog Drawer)
    if (showProfileMenu && ownerActions) {
        ModalBottomSheet(onDismissRequest = { showProfileMenu = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Mini User Header Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NexaAvatar(
                            displayName = current.displayName,
                            avatarUri = current.avatarUri,
                            size = 48.dp
                        )
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(current.displayName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (ownerBadgeVerified) NexaVerifiedBadge(size = 16.dp)
                            }
                            Text("@${current.username}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        overview.profileValue("balance")?.let { bal ->
                            Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.14f)) {
                                Text("🪙 $bal", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.primary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                }

                MenuSectionLabel("ملفي وهويتي")
                MenuSheetItem("تفاصيل الملف الشخصي", Icons.Filled.Person, colors.primary) { showProfileMenu = false; onOpenProfileDetails() }
                MenuSheetItem("الإنجازات والشهادات", Icons.Filled.AutoAwesome, Color(0xFFF59E0B)) { showProfileMenu = false; onOpenAchievements() }
                MenuSheetItem("الأصدقاء والمتابعون", Icons.Filled.People, Color(0xFF0EA5E9)) { showProfileMenu = false; onOpenFriends() }
                MenuSheetItem("المحفوظات", Icons.Filled.Bookmark, Color(0xFF8B5CF6)) { showProfileMenu = false; onOpenSaved() }

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.outlineVariant.copy(alpha = 0.4f))
                MenuSectionLabel("الأدوات والمنصات")
                MenuSheetItem("الإشعارات", Icons.Filled.Notifications, Color(0xFFEF4444)) { showProfileMenu = false; onOpenNotifications() }
                MenuSheetItem("Nexa Labs", Icons.Filled.GridView, Color(0xFF10B981)) { showProfileMenu = false; onOpenLabs() }
                MenuSheetItem("استوديو Nexa", Icons.Filled.AutoAwesome, Color(0xFF6366F1)) { showProfileMenu = false; onOpenStudio() }

                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.outlineVariant.copy(alpha = 0.4f))
                MenuSheetItem("الإعدادات", Icons.Filled.Settings, colors.onSurfaceVariant) { showProfileMenu = false; onSettings() }
                if (isPlatformOwner) {
                    MenuSheetItem("لوحة مالك Nexa", Icons.Filled.AdminPanelSettings, colors.primary) { showProfileMenu = false; onOpenOwnerDashboard() }
                }
            }
        }
    }

    if (showBlockConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!blockBusy) showBlockConfirmation = false },
            title = { Text(if (profileBlocked) "إلغاء الحظر؟" else stringResource(R.string.profile_block_confirm_title)) },
            text = {
                Text(
                    if (profileBlocked) "يمكن لهذا الشخص التواصل معك حسب إعدادات الخصوصية."
                    else stringResource(R.string.profile_block_confirm_message, current.displayName.ifBlank { current.username })
                )
            },
            confirmButton = {
                TextButton(onClick = blockProfile, enabled = !blockBusy) {
                    Text(
                        if (blockBusy) stringResource(R.string.profile_block_busy)
                        else if (profileBlocked) "إلغاء الحظر"
                        else stringResource(R.string.profile_block),
                        color = if (profileBlocked) colors.primary else colors.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmation = false }, enabled = !blockBusy) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Sleek Full-Screen Media Viewer (Avatar & Cover & Gallery)
    fullImageUri?.let { imageUri ->
        Dialog(
            onDismissRequest = { fullImageUri = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = fullImageTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(vertical = 72.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                        .padding(horizontal = 8.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { fullImageUri = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "إغلاق", tint = Color.White)
                    }
                    Text(
                        text = fullImageTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, imageUri)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, fullImageTitle)) }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = Color.White)
                    }
                }
                Button(
                    onClick = {
                        runCatching {
                            val extRaw = imageUri.substringBefore('?').substringAfterLast('.', "").lowercase()
                            val extension = if (extRaw in setOf("png", "webp", "gif")) extRaw else "jpg"
                            val fileName = "Nexa-${if (fullImageTitle.contains("غلاف")) "cover" else "photo"}-${System.currentTimeMillis()}.$extension"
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
                            Toast.makeText(context, "تعذر حفظ الصورة؛ قد تكون غير متاحة للتنزيل", Toast.LENGTH_LONG).show()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ الصورة")
                }
            }
        }
    }

    if (showFieldPrivacy && ownerActions) ProfilePrivacyDialog(current.id, ownerAdminDataSource, { showFieldPrivacy = false }, { profileRefresh++ })
    if (showVisitorPrivacy && ownerActions) ProfileVisitorPreview(current.id, ownerAdminDataSource, { showVisitorPrivacy = false })
    if (showActivity && ownerActions) ProfileActivityDialog(ownerAdminDataSource, { showActivity = false }, onOpenPost)
    if (showQr) ProfileQrDialog(current.id, { showQr = false }, { launchProfileShare(false) }, current.displayName, current.username, current.avatarUri)
    if (showArchive && ownerActions) ProfileArchiveDialog(ownerAdminDataSource, onDismiss = { showArchive = false }, onChanged = { profileRefresh++ })
    if (showCosmetics && ownerActions && remoteMode) ProfileCosmeticsSheet(container.dailyPulseRepository, onDismiss = { showCosmetics = false }, onChanged = { profileRefresh++ })

    if (showReport) {
        AlertDialog(
            onDismissRequest = { if (!reportBusy) showReport = false },
            title = { Text("الإبلاغ عن الحساب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ReportReason.HARASSMENT to "مضايقة",
                        ReportReason.SPAM to "رسائل مزعجة",
                        ReportReason.IMPERSONATION to "انتحال شخصية",
                        ReportReason.OTHER to "سبب آخر"
                    ).forEach { (reason, label) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { reportReason = reason }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = reportReason == reason, onClick = { reportReason = reason })
                            Text(label)
                        }
                    }
                    OutlinedTextField(
                        value = reportNote,
                        onValueChange = { reportNote = it.take(1000) },
                        label = { Text("تفاصيل اختيارية") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !reportBusy,
                    onClick = {
                        scope.launch {
                            reportBusy = true
                            try {
                                val result = safetyRepository.submitReport(ReportTargetType.USER, current.id, reportReason, reportNote)
                                if (result is Resource.Success<*>) {
                                    showReport = false
                                    reportNote = ""
                                    snackbarHost?.showSnackbar("تم إرسال البلاغ")
                                } else {
                                    snackbarHost?.showSnackbar("تعذر إرسال البلاغ")
                                }
                            } finally {
                                reportBusy = false
                            }
                        }
                    }
                ) { Text("إرسال") }
            },
            dismissButton = {
                TextButton(enabled = !reportBusy, onClick = { showReport = false }) { Text("إلغاء") }
            }
        )
    }

    showPostAction?.let { post ->
        ModalBottomSheet(onDismissRequest = { if (!actionBusy) showPostAction = null }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("إدارة المنشور", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                MenuSheetItem(
                    label = if (post.id in pinnedIds) "إلغاء تثبيت المنشور" else "تثبيت المنشور أعلى الملف",
                    icon = Icons.Filled.PushPin,
                    tint = colors.primary
                ) {
                    scope.launch {
                        actionBusy = true
                        try {
                            val ok = ownerAdminDataSource?.profilePostAction(post.id, if (post.id in pinnedIds) "UNPIN" else "PIN") == true
                            if (ok) { profileRefresh++; showPostAction = null }
                            else snackbarHost?.showSnackbar("تعذر التثبيت؛ الحد الأقصى 3 منشورات")
                        } finally {
                            actionBusy = false
                        }
                    }
                }
                MenuSheetItem(
                    label = "نقل إلى الأرشيف",
                    icon = Icons.Filled.Archive,
                    tint = colors.onSurfaceVariant
                ) {
                    scope.launch {
                        actionBusy = true
                        try {
                            if (ownerAdminDataSource?.profilePostAction(post.id, "ARCHIVE") == true) {
                                profileRefresh++; showPostAction = null
                                snackbarHost?.showSnackbar("تم نقل المنشور إلى الأرشيف")
                            } else {
                                snackbarHost?.showSnackbar("تعذرت الأرشفة")
                            }
                        } finally {
                            actionBusy = false
                        }
                    }
                }
            }
        }
    }

    val gridState = rememberLazyGridState()
    var tabsIndex by remember(current.id) { mutableIntStateOf(Int.MAX_VALUE) }
    var tabsStuck by remember(current.id) { mutableStateOf(false) }
    LaunchedEffect(gridState, current.id) {
        snapshotFlow {
            val layout = gridState.layoutInfo
            val tab = layout.visibleItemsInfo.firstOrNull { it.key == "profile_tabs" }
            Triple(tab?.index, tab?.offset?.y, gridState.firstVisibleItemIndex)
        }.collect { (index, y, first) ->
            if (index != null) tabsIndex = index
            tabsStuck = if (y != null) y <= 0 else first > tabsIndex
        }
    }

    val profileTabLabel: @Composable (ProfileTab) -> String = { tab ->
        when (tab) {
            ProfileTab.POSTS -> stringResource(R.string.profile_posts)
            ProfileTab.PHOTOS -> stringResource(R.string.profile_photos)
            ProfileTab.REELS -> stringResource(R.string.profile_tab_reels)
            ProfileTab.ABOUT -> stringResource(R.string.profile_tab_about)
            ProfileTab.SAVED -> stringResource(R.string.profile_saved_tab)
        }
    }

    val profileTabs: @Composable () -> Unit = {
        Surface(color = colors.surface) {
            Column {
                ScrollableTabRow(
                    selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
                    containerColor = Color.Transparent,
                    contentColor = themeColor,
                    edgePadding = 12.dp,
                    divider = {}
                ) {
                    tabs.forEach { tab ->
                        val active = selectedTab == tab
                        Tab(
                            selected = active,
                            onClick = { selectedTab = tab },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = profileTabLabel(tab),
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        )
                    }
                }
                HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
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
        Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(6),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Sleek Top Bar
                item(span = { GridItemSpan(6) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (onBack != null) {
                                CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", onBack)
                            } else if (ownerActions) {
                                CircleIconButton(Icons.Filled.Menu, "قائمة الملف الشخصي") { showProfileMenu = true }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = if (isOwnProfile) current.displayName.ifBlank { stringResource(R.string.nav_profile) }
                                    else "@${current.username}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ownerBadgeVerified) NexaVerifiedBadge(size = 16.dp)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircleIconButton(Icons.Filled.QrCode2, "رمز QR") { showQr = true }
                            Box {
                                CircleIconButton(Icons.Filled.MoreVert, stringResource(R.string.profile_more_actions)) { showProfileActions = true }
                                DropdownMenu(
                                    expanded = showProfileActions,
                                    onDismissRequest = { showProfileActions = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.profile_copy_link)) },
                                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                        onClick = { showProfileActions = false; copyProfileLink() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.profile_share)) },
                                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                                        onClick = { showProfileActions = false; launchProfileShare(false) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.profile_invite_friends)) },
                                        leadingIcon = { Icon(Icons.Filled.PersonAdd, null) },
                                        onClick = { showProfileActions = false; launchProfileShare(true) }
                                    )
                                    if (!showOwnerTools && !isOwnProfile && !isGuest) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(if (profileBlocked) "إلغاء الحظر" else stringResource(R.string.profile_block), color = if (profileBlocked) colors.primary else colors.error) },
                                            leadingIcon = { Icon(Icons.Filled.Block, null, tint = if (profileBlocked) colors.primary else colors.error) },
                                            onClick = { showProfileActions = false; showBlockConfirmation = true }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("إبلاغ عن الحساب", color = colors.error) },
                                            leadingIcon = { Icon(Icons.Filled.Report, null, tint = colors.error) },
                                            onClick = { showProfileActions = false; showReport = true }
                                        )
                                    }
                                    if (ownerActions && onBack != null) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("القائمة الكاملة") },
                                            leadingIcon = { Icon(Icons.Filled.Menu, null) },
                                            onClick = { showProfileActions = false; showProfileMenu = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Incoming Follow Requests Card (Owner only)
                if (ownerActions && remoteMode &&
                    (incomingFollowRequests.isNotEmpty() || followRequestsLoading || followRequestError)
                ) {
                    item(span = { GridItemSpan(6) }) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.primary.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("طلبات المتابعة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (incomingFollowRequests.isEmpty()) "لا توجد طلبات معلّقة"
                                            else "${incomingFollowRequests.size} طلب بانتظار موافقتك",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = viewModel::refreshIncomingFollowRequests) { Text("تحديث") }
                                }
                                if (followRequestsLoading) Text("جارٍ تحميل الطلبات…", style = MaterialTheme.typography.bodySmall)
                                if (followRequestError) Text("تعذر تحميل الطلبات. تحقق من الاتصال.", color = colors.error, style = MaterialTheme.typography.bodySmall)
                                incomingFollowRequests.take(8).forEach { request ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        NexaAvatar(request.requester.displayName, request.requester.avatarUri, size = 38.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(request.requester.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("@${request.requester.username}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.respondToFollowRequest(request.id, approve = false) },
                                            enabled = followRequestActionId == null,
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) { Text("رفض", style = MaterialTheme.typography.labelMedium) }
                                        Button(
                                            onClick = { viewModel.respondToFollowRequest(request.id, approve = true) },
                                            enabled = followRequestActionId == null,
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) { Text(if (followRequestActionId == request.id) "…" else "قبول", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Hero Header (Cover + Overlapping Avatar + Identity + Actions)
                item(span = { GridItemSpan(6) }) {
                    val coverHeight = 172.dp
                    val avatarSize = 108.dp
                    val avatarOverlap = 52.dp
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
                            // Bottom scrim for polished depth
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(coverHeight)
                                    .align(Alignment.TopCenter)
                                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))))
                                    .then(
                                        if (!current.coverUri.isNullOrBlank()) {
                                            Modifier.clickable {
                                                fullImageUri = current.coverUri
                                                fullImageTitle = "صورة الغلاف"
                                            }
                                        } else Modifier
                                    )
                            )

                            if (ownerActions) {
                                Row(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CoverActionChip(
                                        icon = Icons.Filled.CameraAlt,
                                        label = "تعديل الغلاف",
                                        onClick = onEditProfile
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 16.dp)
                                    .size(avatarSize)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.background, CircleShape)
                                        .padding(3.dp)
                                        .border(width = 3.dp, brush = avatarGradient, shape = CircleShape)
                                        .clickable {
                                            if (activeStory != null) onOpenStory(current.id)
                                            else current.avatarUri?.takeIf { it.isNotBlank() }?.let {
                                                fullImageUri = it
                                                fullImageTitle = "الصورة الشخصية"
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    OnlineAvatar(
                                        userId = current.id,
                                        imageUrl = current.avatarUri,
                                        size = avatarSize - 16.dp,
                                        showPresence = !showOwnerTools,
                                        fallbackInitials = initialsOf(current.displayName),
                                        presenceViewModel = presenceViewModel
                                    )
                                }
                                if (ownerActions) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(colors.surface)
                                            .border(1.5.dp, colors.primary.copy(alpha = 0.65f), CircleShape)
                                            .clickable(onClick = onEditProfile),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.CameraAlt,
                                            contentDescription = stringResource(R.string.profile_edit_photo),
                                            modifier = Modifier.size(16.dp),
                                            tint = colors.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Name, Handle, Status, Bio & Metadata
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = current.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ownerBadgeVerified) NexaVerifiedBadge(size = 20.dp)
                                if (cosmetics.profileValue("badge") == "star_badge") Text("⭐", fontSize = 15.sp)
                                if (isPlatformOwner) {
                                    Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.14f)) {
                                        Text(
                                            "مالك نيكسا",
                                            color = colors.primary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = copyUsername)
                                    .padding(vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "@${current.username}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Icon(Icons.Filled.ContentCopy, stringResource(R.string.profile_copy_username), Modifier.size(13.dp), tint = colors.onSurfaceVariant)
                            }

                            profileStatusLabel?.takeIf { !previewVisitor }?.let { statusLabel ->
                                Surface(
                                    color = colors.secondaryContainer.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.onSecondaryContainer
                                    )
                                }
                            }

                            if (current.bio.isNotBlank()) {
                                Text(
                                    text = current.bio,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            // Compact Meta Row (Website, City, Joined Date)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                if (allowedContent && !current.website.isNullOrBlank() && current.website.startsWith("https://")) {
                                    Row(
                                        modifier = Modifier.clickable {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current.website))) }
                                        },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Language, null, Modifier.size(14.dp), tint = colors.primary)
                                        Text(
                                            current.website.removePrefix("https://").trimEnd('/'),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.primary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (!current.city.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.LocationOn, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                                        Text(current.city, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                                if (current.createdAt > 0) {
                                    val dateStr = remember(current.createdAt) {
                                        SimpleDateFormat("MMM yyyy", Locale("ar")).format(Date(current.createdAt))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Filled.CalendarMonth, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                                        Text("انضم في $dateStr", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Sleek Unified Stats Strip (Replaces 4 bulky bordered boxes)
                item(span = { GridItemSpan(6) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.36f)),
                        border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatColumn(
                                value = if (!isOwnProfile && followersCount == 0 && current.followersCount > 0) "—" else formatCompactCount(followersCount),
                                label = stringResource(R.string.profile_followers),
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenFollowers(current.id) }
                            )
                            StatDivider()
                            StatColumn(
                                value = if (!isOwnProfile && followingCount == 0 && current.followingCount > 0) "—" else formatCompactCount(followingCount),
                                label = stringResource(R.string.profile_following),
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenFollowing(current.id) }
                            )
                            StatDivider()
                            StatColumn(
                                value = formatCompactCount(posts.size),
                                label = stringResource(R.string.profile_posts),
                                modifier = Modifier.weight(1f),
                                onClick = { selectedTab = ProfileTab.POSTS }
                            )
                            StatDivider()
                            StatColumn(
                                value = formatCompactCount(totalLikes),
                                label = stringResource(R.string.profile_stats_likes),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 4. Primary Action Buttons Row (Instagram × Facebook Style)
                item(span = { GridItemSpan(6) }) {
                    if (ownerActions) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onEditProfile,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.profile_edit), fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { launchProfileShare(false) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.9f).height(42.dp)
                            ) {
                                Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("مشاركة", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            Surface(
                                onClick = onCreateStory,
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primary.copy(alpha = 0.14f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.profile_add_story), tint = colors.primary, modifier = Modifier.size(21.dp))
                                }
                            }
                        }
                    } else if (!isGuest && !profileBlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (followRequestPending) {
                                    NexaSecondaryButton(text = stringResource(R.string.action_follow_requested), onClick = viewModel::toggleFollow, enabled = !followBusy)
                                } else if (isFollowing) {
                                    NexaSecondaryButton(text = stringResource(R.string.action_unfollow), onClick = viewModel::toggleFollow, enabled = !followBusy)
                                } else {
                                    NexaPrimaryButton(text = stringResource(R.string.action_follow), onClick = viewModel::toggleFollow, enabled = !followBusy, loading = followBusy)
                                }
                            }
                            if (canMessageProfile) {
                                Box(Modifier.weight(1f)) {
                                    NexaSecondaryButton(
                                        text = stringResource(R.string.profile_message),
                                        onClick = viewModel::startConversation,
                                        icon = Icons.AutoMirrored.Filled.Chat,
                                        enabled = !messageBusy
                                    )
                                }
                            }
                        }
                    } else if (profileBlocked && !isGuest) {
                        OutlinedButton(
                            onClick = { showBlockConfirmation = true },
                            enabled = !blockBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Block, null, tint = colors.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إلغاء حظر هذا الحساب", color = colors.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 5. Smart Overview Card (Wallet + Customize + Badges + Completion)
                if (allowedContent) {
                    item(span = { GridItemSpan(6) }) {
                        ProfileOverviewCard(
                            user = current,
                            overview = if (previewVisitor) null else overview,
                            owner = ownerActions,
                            onAchievements = onOpenAchievements,
                            onDetails = onOpenProfileDetails,
                            onCompleteProfile = onEditProfile,
                            onCustomize = if (ownerActions && remoteMode) ({ showCosmetics = true }) else null
                        )
                    }
                }

                // Owner Quick Tools Strip
                if (ownerActions) {
                    item(span = { GridItemSpan(6) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileQuickActionChip(Icons.Filled.Archive, stringResource(R.string.profile_action_archive), remoteMode) { showArchive = true }
                            ProfileQuickActionChip(Icons.Filled.Visibility, stringResource(R.string.profile_action_visitor_preview), remoteMode) { showVisitorPrivacy = true }
                            if (remoteMode) {
                                ProfileQuickActionChip(Icons.Filled.PrivacyTip, stringResource(R.string.profile_action_privacy), true) { showFieldPrivacy = true }
                                ProfileQuickActionChip(Icons.Filled.History, stringResource(R.string.profile_action_activity), true) { showActivity = true }
                            }
                            ProfileQuickActionChip(Icons.Filled.People, stringResource(R.string.profile_friends), true, onOpenFriends)
                        }
                    }
                }

                if (previewVisitor) {
                    item(span = { GridItemSpan(6) }) {
                        Surface(
                            color = colors.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("معاينة التصميم كزائر", style = MaterialTheme.typography.labelMedium, color = colors.onTertiaryContainer)
                                TextButton(onClick = { previewVisitor = false }) { Text("إنهاء المعاينة") }
                            }
                        }
                    }
                }

                if (ownerActions && !remoteMode) {
                    item(span = { GridItemSpan(6) }) {
                        LocalDataBanner(text = stringResource(R.string.notice_local_account), modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                // Story Highlights
                if (allowedContent && remoteMode && !previewVisitor) {
                    item(span = { GridItemSpan(6) }) {
                        ProfileStoryHighlights(current.id, ownerActions, onCreateStory)
                    }
                }

                // 6. Sticky Profile Tabs
                item(key = "profile_tabs", span = { GridItemSpan(6) }) {
                    profileTabs()
                }

                // 7. Tab Content
                when (selectedTab) {
                    ProfileTab.POSTS -> {
                        if (ownerActions) {
                            item(span = { GridItemSpan(6) }) {
                                Surface(
                                    onClick = onCreatePost,
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.40f),
                                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        NexaAvatar(current.displayName, current.avatarUri, size = 34.dp)
                                        Text(
                                            stringResource(R.string.create_new_post),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Filled.Add, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        if (!allowedContent) {
                            item(span = { GridItemSpan(6) }) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(shape = CircleShape, color = colors.surfaceVariant, modifier = Modifier.size(60.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Lock, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                    Text("هذا الحساب خاص", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("تابع هذا الحساب وأرسل طلب متابعة لعرض منشوراته بعد الموافقة.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                                }
                            }
                        } else if (visibleProfilePosts.isEmpty()) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.padding(vertical = 24.dp)) {
                                    NexaEmptyState(
                                        icon = Icons.Filled.GridView,
                                        title = stringResource(R.string.profile_no_posts),
                                        body = stringResource(R.string.home_empty_body)
                                    )
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(6) }) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${visibleProfilePosts.size} منشور",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = !gridPosts,
                                        onClick = { gridPosts = false },
                                        shape = RoundedCornerShape(50),
                                        leadingIcon = { Icon(Icons.Filled.ViewAgenda, null, Modifier.size(16.dp)) },
                                        label = { Text(stringResource(R.string.profile_view_mode_list), maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = gridPosts,
                                        onClick = { gridPosts = true },
                                        shape = RoundedCornerShape(50),
                                        leadingIcon = { Icon(Icons.Filled.GridView, null, Modifier.size(16.dp)) },
                                        label = { Text(stringResource(R.string.profile_view_mode_grid), maxLines = 1) }
                                    )
                                }
                            }

                            items(
                                visibleProfilePosts,
                                key = { it.id },
                                span = { GridItemSpan(if (gridPosts) 3 else 6) }
                            ) { post ->
                                Column {
                                    if (post.id in pinnedIds && !gridPosts) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.PushPin, null, tint = colors.primary, modifier = Modifier.size(13.dp))
                                            Text("منشور مثبت", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.primary)
                                        }
                                    }
                                    if (gridPosts) {
                                        ProfilePostGridItem(
                                            post = post,
                                            isPinned = post.id in pinnedIds,
                                            onOpenPost = { onOpenPost(post.id) },
                                            onLike = { viewModel.toggleLike(post.id) },
                                            onComment = { onOpenPost(post.id) }
                                        )
                                    } else {
                                        PostCard(
                                            post = post,
                                            onLike = { viewModel.toggleLike(post.id) },
                                            onReaction = { viewModel.toggleLike(post.id, it) },
                                            onComment = { onOpenPost(post.id) },
                                            onShare = { requestPostShare(post.id, post.text) },
                                            onSave = { viewModel.toggleSave(post.id) },
                                            onOpenPost = { onOpenPost(post.id) }
                                        )
                                    }
                                    if (ownerActions && remoteMode) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = { showPostAction = post },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) {
                                                Icon(Icons.Filled.MoreHoriz, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("إدارة", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ProfileTab.PHOTOS -> {
                        val pictures = if (allowedContent) {
                            photos.filter { !previewVisitor || it.audience == Audience.PUBLIC_LOCAL }
                                .flatMap { p -> p.allImages().mapIndexed { idx, url -> Triple(p.id, idx, url) } }
                        } else emptyList()

                        if (pictures.isEmpty()) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.padding(vertical = 24.dp)) {
                                    NexaEmptyState(
                                        icon = Icons.Filled.PhotoLibrary,
                                        title = if (allowedContent) "لا توجد صور بعد" else "المحتوى غير متاح",
                                        body = if (allowedContent) "ستظهر جميع الصور التي تشاركها في منشوراتك هنا." else ""
                                    )
                                }
                            }
                        } else {
                            // 3-column Instagram-style photo grid!
                            items(pictures, key = { "photo_${it.first}_${it.second}" }, span = { GridItemSpan(2) }) { (_, _, url) ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = "صورة منشور",
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            fullImageUri = url
                                            fullImageTitle = "صورة منشور"
                                        },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }

                    ProfileTab.REELS -> {
                        if (!allowedContent) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.padding(vertical = 24.dp)) {
                                    NexaEmptyState(icon = Icons.Filled.Lock, title = "المحتوى غير متاح", body = "")
                                }
                            }
                        } else {
                            if (reelLoading) {
                                item(span = { GridItemSpan(6) }) {
                                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                            if (!reelLoading && reelRows == null) {
                                item(span = { GridItemSpan(6) }) {
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("تعذر تحميل الريلز", fontWeight = FontWeight.Bold)
                                        TextButton(onClick = { profileRefresh++ }) { Text("إعادة المحاولة") }
                                    }
                                }
                            }
                            if (!reelLoading && reelRows?.isEmpty() == true) {
                                item(span = { GridItemSpan(6) }) {
                                    Box(Modifier.padding(vertical = 24.dp)) {
                                        NexaEmptyState(
                                            icon = Icons.Filled.VideoLibrary,
                                            title = "لا توجد ريلز منشورة",
                                            body = "انشر أول مقطع ريلز ليظهر في معرضك."
                                        )
                                    }
                                }
                            }
                            items(reelRows.orEmpty(), key = { "clip_${it.id}" }, span = { GridItemSpan(3) }) { clip ->
                                Box(
                                    Modifier
                                        .padding(horizontal = 2.dp)
                                        .aspectRatio(0.70f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceVariant)
                                        .clickable { DeepLinkRouter.handle(Uri.parse(DeepLinkRouter.clipLink(clip.id))) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!clip.coverUrl.isNullOrBlank()) {
                                        AsyncImage(clip.coverUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    }
                                    Box(
                                        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, "تشغيل", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("▶ ${formatCompactCount(clip.viewCount)}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                        Text("♥ ${formatCompactCount(clip.likeCount)}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            if (reelMore && !reelLoading && !reelRows.isNullOrEmpty()) {
                                item(span = { GridItemSpan(6) }) {
                                    TextButton(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            scope.launch {
                                                reelLoading = true
                                                try {
                                                    val next = container.clipRepository.profileClips(current.id, reelRows.orEmpty().size)
                                                    if (next != null) {
                                                        reelRows = (reelRows.orEmpty() + next).distinctBy { it.id }
                                                        reelMore = next.size >= 30
                                                    }
                                                } finally {
                                                    reelLoading = false
                                                }
                                            }
                                        }
                                    ) { Text("تحميل المزيد من الريلز") }
                                }
                            }
                        }
                    }

                    ProfileTab.ABOUT -> {
                        val hasPersonalDetails = !current.placeOfOrigin.isNullOrBlank() ||
                            !current.currentResidence.isNullOrBlank() ||
                            !current.birthDate.isNullOrBlank() ||
                            current.skills.orEmpty().isNotEmpty() ||
                            current.hobbies.orEmpty().isNotEmpty()

                        if (hasPersonalDetails && allowedContent) {
                            item(span = { GridItemSpan(6) }) {
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.34f)),
                                    border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text("معلومات شخصية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        current.placeOfOrigin?.takeIf { it.isNotBlank() }?.let { ProfileDetailRow("مكان المنشأ", it, Icons.Filled.Place) }
                                        current.currentResidence?.takeIf { it.isNotBlank() }?.let { ProfileDetailRow("مكان الإقامة", it, Icons.Filled.Home) }
                                        current.birthDate?.takeIf { it.isNotBlank() && ownerActions }?.let { value ->
                                            val birthLabel = remember(value) {
                                                runCatching {
                                                    LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale("ar")))
                                                }.getOrDefault(value)
                                            }
                                            ProfileDetailRow("تاريخ الميلاد", birthLabel, Icons.Filled.Cake)
                                        }
                                        current.skills.orEmpty().filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { skills ->
                                            Text("المهارات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                skills.forEach { skill ->
                                                    Surface(
                                                        modifier = Modifier.clickable {
                                                            scope.launch { profileExperienceDataSource?.recordEvent(current.id, "SKILL_CLICK", skill) }
                                                        },
                                                        shape = RoundedCornerShape(50),
                                                        color = colors.primary.copy(alpha = 0.12f)
                                                    ) {
                                                        Text(skill, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.Medium)
                                                    }
                                                }
                                            }
                                        }
                                        current.hobbies.orEmpty().filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { hobbies ->
                                            Text("الهوايات", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                hobbies.forEach { hobby ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = colors.secondary.copy(alpha = 0.12f)
                                                    ) {
                                                        Text(hobby, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = colors.secondary, fontWeight = FontWeight.Medium)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (allowedContent && profileExperienceDataSource != null && !previewVisitor) {
                            item(span = { GridItemSpan(6) }) {
                                ProfileExperiencePanel(current.id, ownerActions, profileExperienceDataSource)
                            }
                        }
                    }

                    ProfileTab.SAVED -> {
                        if (savedPosts.isEmpty()) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.padding(vertical = 24.dp)) {
                                    NexaEmptyState(
                                        icon = Icons.Filled.Bookmark,
                                        title = stringResource(R.string.saved_empty_title),
                                        body = stringResource(R.string.saved_empty_body)
                                    )
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(6) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${savedPosts.size} منشور محفوظ", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                                    TextButton(onClick = onOpenSaved) { Text("عرض الكل") }
                                }
                            }
                            items(savedPosts, key = { "saved_${it.id}" }, span = { GridItemSpan(3) }) { post ->
                                ProfilePostGridItem(
                                    post = post,
                                    isPinned = false,
                                    onOpenPost = { onOpenPost(post.id) },
                                    onLike = { viewModel.toggleLike(post.id) },
                                    onComment = { onOpenPost(post.id) }
                                )
                            }
                        }
                    }
                }
            }

            if (tabsStuck) {
                Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(), shadowElevation = 3.dp) {
                    profileTabs()
                }
            }
        }
    }
}

@Composable
private fun CircleIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun MenuSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun MenuSheetItem(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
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
        color = colors.surfaceVariant.copy(alpha = if (enabled) 0.68f else 0.32f),
        contentColor = colors.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
        border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary.copy(alpha = if (enabled) 1f else 0.45f), modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun CoverActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ProfilePostGridItem(
    post: Post,
    isPinned: Boolean,
    onOpenPost: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit
) {
    val imageUrl = post.imageUris.firstOrNull() ?: post.imageUri
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpenPost)
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = post.text,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (isPinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PushPin, contentDescription = "مثبت", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val reaction = post.myReaction
                if (reaction != null) {
                    Text(text = reaction, style = MaterialTheme.typography.labelSmall, modifier = Modifier.clickable(onClick = onLike))
                } else {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Like",
                        tint = if (post.likedByMe) Color(0xFFFF4D67) else Color.White,
                        modifier = Modifier.size(15.dp).clickable(onClick = onLike)
                    )
                }
                Text(text = formatCompactCount(post.likeCount), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Comment",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp).clickable(onClick = onComment)
                )
                Text(text = formatCompactCount(post.commentCount), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String, icon: ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
