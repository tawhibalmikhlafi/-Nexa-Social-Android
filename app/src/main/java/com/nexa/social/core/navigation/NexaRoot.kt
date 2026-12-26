package com.nexa.social.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import com.nexa.social.core.ui.rememberAppContainer
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nexa.social.core.auth.AuthCallbackRouter
import com.nexa.social.core.notifications.NotificationRouter
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.navigation.DeepLinkTarget
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.domain.model.NotificationTargetKind
import com.nexa.social.feature.admin.OwnerDashboardScreen
import com.nexa.social.feature.achievements.AchievementsScreen
import com.nexa.social.feature.ai.AiAssistantScreen
import com.nexa.social.feature.appearance.AppearanceScreen
import com.nexa.social.feature.auth.EmailVerificationScreen
import com.nexa.social.feature.auth.ForgotPasswordScreen
import com.nexa.social.feature.auth.ProfileSetupScreen
import com.nexa.social.feature.auth.ResetPasswordScreen
import com.nexa.social.feature.auth.SignInScreen
import com.nexa.social.feature.auth.SignUpScreen
import com.nexa.social.feature.auth.WelcomeScreen
import com.nexa.social.feature.capsules.CapsulesScreen
import com.nexa.social.feature.capsules.CreateCapsuleScreen
import com.nexa.social.feature.clips.ClipDetailScreen
import com.nexa.social.feature.clips.ClipsScreen
import com.nexa.social.feature.community.CommunityDetailsScreen
import com.nexa.social.feature.create.CreatePostScreen
import com.nexa.social.feature.follow.FollowListMode
import com.nexa.social.feature.follow.FollowListScreen
import com.nexa.social.feature.gatherings.CreateGatheringScreen
import com.nexa.social.feature.gatherings.GatheringDetailScreen
import com.nexa.social.feature.gatherings.GatheringsScreen
import com.nexa.social.feature.groups.CreateGroupScreen
import com.nexa.social.feature.groups.GroupCommentsScreen
import com.nexa.social.feature.groups.GroupDetailScreen
import com.nexa.social.feature.groups.GroupJoinRequestsScreen
import com.nexa.social.feature.groups.GroupMembersScreen
import com.nexa.social.feature.groups.GroupSettingsScreen
import com.nexa.social.feature.groups.GroupsScreen
import com.nexa.social.feature.home.HomeScreen
import com.nexa.social.feature.labs.LabsScreen
import com.nexa.social.feature.messages.ConversationScreen
import com.nexa.social.feature.messages.MessageRequestsScreen
import com.nexa.social.feature.messages.MessagesScreen
import com.nexa.social.feature.messages.MessagesViewModel
import com.nexa.social.feature.messages.StarredMessagesScreen
import com.nexa.social.feature.notifications.NotificationsScreen
import com.nexa.social.feature.onboarding.OnboardingScreen
import com.nexa.social.feature.post.PostDetailScreen
import com.nexa.social.feature.post.SavedPostsScreen
import com.nexa.social.feature.profile.EditProfileScreen
import com.nexa.social.feature.profile.FriendsScreen
import com.nexa.social.feature.profile.ProfileScreen
import com.nexa.social.feature.profile.ProfileDetailsScreen
import com.nexa.social.feature.pulse.PulseScreen
import com.nexa.social.feature.safety.SafetyScreen
import com.nexa.social.feature.settings.privacy.PrivacyScreen
import com.nexa.social.feature.search.SearchScreen
import com.nexa.social.feature.settings.SettingsScreen
import com.nexa.social.feature.settings.SettingsViewModel
import com.nexa.social.feature.settings.NotificationSettingsScreen
import com.nexa.social.feature.spaces.CreateSpaceScreen
import com.nexa.social.feature.spaces.SpaceDetailScreen
import com.nexa.social.feature.spaces.SpacesScreen
import com.nexa.social.feature.stories.CreateStoryScreen
import com.nexa.social.feature.stories.StoryViewerScreen
import com.nexa.social.feature.studio.StudioScreen
import com.nexa.social.feature.wellbeing.WellbeingScreen
import com.nexa.social.feature.worlds.CreateWorldScreen
import com.nexa.social.feature.worlds.WorldsScreen
import com.nexa.social.feature.worlds.WorldManagementScreen
import com.nexa.social.ui.components.NexaPullToRefresh
import com.nexa.social.ui.components.rememberNexaRefresh

@Composable
fun NexaRoot() {
    val navController = rememberNavController()
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    LaunchedEffect(settingsViewModel) { settingsViewModel.activateNotificationSettings() }
    val messagesViewModel: MessagesViewModel = viewModel(factory = MessagesViewModel.Factory)
    val conversations by messagesViewModel.conversations.collectAsStateWithLifecycle()
    val unreadMessagesCount = conversations.sumOf { it.unreadCount }.coerceAtLeast(0)
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var hideBottomBarForOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != NexaDestinations.MESSAGES) hideBottomBarForOverlay = false
    }
    val showBottomBar = !hideBottomBarForOverlay && currentRoute != NexaDestinations.PULSE && BottomNavItem.entries.any { it.route == currentRoute }
    val isPulse = currentRoute == NexaDestinations.PULSE
    val uploadRepository = rememberAppContainer().clipRepository
    val uploadStatus by uploadRepository.backgroundUpload.collectAsStateWithLifecycle(initialValue = null)
    val uploadScope = rememberCoroutineScope()
    var dismissedUpload by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uploadStatus?.clipId, uploadStatus?.stage) {
        val status = uploadStatus
        if (status?.stage == "complete") {
            delay(6000)
            dismissedUpload = status.clipId
        }
    }
    val notificationTarget by NotificationRouter.target.collectAsStateWithLifecycle()
    val deepLinkTarget by DeepLinkRouter.target.collectAsStateWithLifecycle()

    LaunchedEffect(notificationTarget,currentRoute) {
        val target = notificationTarget ?: return@LaunchedEffect
        if(currentRoute==null || currentRoute==NexaDestinations.SPLASH)return@LaunchedEffect
        NotificationRouter.consume()
        val route = when (target.kind) {
            NotificationTargetKind.POST -> NexaDestinations.post(target.id)
            NotificationTargetKind.USER -> NexaDestinations.user(target.id)
            NotificationTargetKind.COMMUNITY -> NexaDestinations.community(target.id)
            NotificationTargetKind.SPACE -> NexaDestinations.space(target.id)
            NotificationTargetKind.CLIP -> NexaDestinations.clip(target.id)
            NotificationTargetKind.GROUP -> NexaDestinations.group(target.id)
            NotificationTargetKind.PULSE -> NexaDestinations.PULSE
            NotificationTargetKind.NONE -> null
        }
        if (route != null) {
            navController.navigate(route)
            if(target.kind==NotificationTargetKind.PULSE)navController.currentBackStackEntry?.savedStateHandle?.set("pulse_notice_entry",true)
        }
    }

    LaunchedEffect(deepLinkTarget, currentRoute) {
        val target = deepLinkTarget ?: return@LaunchedEffect
        // Wait until the splash screen has restored the session; navigating earlier would be
        // popped by enterMain(). Auth callbacks never reach this router.
        if (currentRoute == null || currentRoute == NexaDestinations.SPLASH) return@LaunchedEffect
        DeepLinkRouter.consume()
        val route = when (target.kind) {
            DeepLinkTarget.Kind.POST -> NexaDestinations.post(target.id)
            DeepLinkTarget.Kind.USER -> NexaDestinations.user(target.id)
            DeepLinkTarget.Kind.CLIP -> NexaDestinations.clip(target.id)
            DeepLinkTarget.Kind.GROUP -> NexaDestinations.group(target.id)
            DeepLinkTarget.Kind.GROUP_POST -> {
                val parts = target.id.split("/")
                NexaDestinations.groupComments(parts[0], parts[1])
            }
        }
        navController.navigate(route) { launchSingleTop = true }
    }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                val status = uploadStatus
                if ((showBottomBar || isPulse) && status != null && !(status.stage == "complete" && dismissedUpload == status.clipId)) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f).clickable { navController.navigateTab(NexaDestinations.CLIPS) }) {
                                Text(when (status.stage) {
                                    "uploading" -> "جارٍ رفع الريلز في الخلفية • ${status.progress}٪"
                                    "publishing" -> "جارٍ نشر الريلز • ${status.progress}٪"
                                    "complete" -> "✓ تم نشر الريلز بنجاح"
                                    "failed" -> "تعذر رفع الريلز"
                                    "retrying" -> "توقف الرفع مؤقتًا • سيعاد تلقائيًا"
                                    else -> "الريلز في قائمة الرفع"
                                }, style = MaterialTheme.typography.labelLarge, color = if (status.stage == "failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                if (status.pendingCount > 1) Text("في القائمة: ${status.pendingCount}", style = MaterialTheme.typography.labelSmall)
                            }
                            when (status.stage) {
                                "failed" -> TextButton(onClick = { uploadScope.launch { uploadRepository.retryBackgroundUploads() } }) { Text("إعادة المحاولة") }
                                "complete" -> TextButton(onClick = { dismissedUpload = status.clipId }) { Text("تم") }
                                else -> TextButton(onClick = { navController.navigateTab(NexaDestinations.CLIPS) }) { Text("عرض") }
                            }
                        }
                        if (status.stage != "complete" && status.stage != "failed") {
                            if (status.stage == "waiting" && status.progress == 0) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else LinearProgressIndicator(progress = { status.progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    val navSurface = if (isPulse) Color(0xFF131126) else MaterialTheme.colorScheme.surface
                    val navBorder = if (isPulse) Color(0xFF5A429E).copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    androidx.compose.material3.Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = navSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 2.dp
                    ) {
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
                            androidx.compose.material3.HorizontalDivider(thickness = 0.8.dp, color = navBorder)
                            NavigationBar(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp
                            ) {
                                BottomNavItem.entries.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navController.navigateTab(item.route) },
                                        icon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 48.dp, height = 34.dp)
                                                    .background(
                                                        if (selected) {
                                                            if (isPulse) Color(0xFF7050C3).copy(alpha = 0.28f)
                                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                        } else Color.Transparent,
                                                        RoundedCornerShape(50)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val tint = when {
                                                    selected && isPulse -> Color.White
                                                    selected -> MaterialTheme.colorScheme.primary
                                                    isPulse -> Color(0xFFD0C6F0)
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                if (item == BottomNavItem.MESSAGES && unreadMessagesCount > 0) {
                                                    BadgedBox(badge = { Badge { Text(if (unreadMessagesCount > 99) "99+" else unreadMessagesCount.toString(), maxLines = 1) } }) {
                                                        Icon(item.icon, contentDescription = stringResource(item.labelRes), modifier = Modifier.size(25.dp), tint = tint)
                                                    }
                                                } else {
                                                    Icon(item.icon, contentDescription = stringResource(item.labelRes), modifier = Modifier.size(25.dp), tint = tint)
                                                }
                                            }
                                        },
                                        alwaysShowLabel = false,
                                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            val refresher = rememberNexaRefresh()
            NexaPullToRefresh(
                refreshing = refresher.isRefreshing,
                onRefresh = refresher.refresh,
                modifier = Modifier.padding(padding)
            ) {
            NavHost(
                navController = navController,
                startDestination = NexaDestinations.SPLASH
            ) {
                composable(NexaDestinations.SPLASH) {
                    SplashScreen(
                        onReady = { target ->
                            when (target) {
                                AppStartState.Onboarding -> navController.navigate(NexaDestinations.ONBOARDING) {
                                    popUpTo(NexaDestinations.SPLASH) { inclusive = true }
                                }
                                AppStartState.Auth -> navController.navigate(NexaDestinations.WELCOME) {
                                    popUpTo(NexaDestinations.SPLASH) { inclusive = true }
                                }
                                AppStartState.Main -> {
                                    if (AuthCallbackRouter.passwordResetRequired.value) {
                                        AuthCallbackRouter.consumePasswordReset()
                                        navController.navigate(NexaDestinations.RESET_PASSWORD) {
                                            popUpTo(NexaDestinations.SPLASH) { inclusive = true }
                                        }
                                    } else {
                                        navController.enterMain()
                                    }
                                }
                            }
                        }
                    )
                }

                composable(NexaDestinations.ONBOARDING) {
                    OnboardingScreen(
                        onFinished = {
                            navController.navigate(NexaDestinations.WELCOME) {
                                popUpTo(NexaDestinations.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(NexaDestinations.WELCOME) {
                    WelcomeScreen(
                        onSignIn = { navController.navigate(NexaDestinations.SIGN_IN) },
                        onSignUp = { navController.navigate(NexaDestinations.SIGN_UP) },
                        onContinue = { navController.enterMain() }
                    )
                }

                composable(NexaDestinations.SIGN_IN) {
                    SignInScreen(
                        onBack = { navController.popBackStack() },
                        onSignedIn = { navController.enterMain() },
                        onSignUp = { navController.navigate(NexaDestinations.SIGN_UP) },
                        onForgotPassword = { navController.navigate(NexaDestinations.FORGOT_PASSWORD) }
                    )
                }

                composable(NexaDestinations.SIGN_UP) {
                    SignUpScreen(
                        onBack = { navController.popBackStack() },
                        onAccountCreated = { navController.navigate(NexaDestinations.EMAIL_VERIFICATION) },
                        onSignedIn = { navController.enterMain() },
                        onSignIn = { navController.navigate(NexaDestinations.SIGN_IN) }
                    )
                }

                composable(NexaDestinations.FORGOT_PASSWORD) {
                    ForgotPasswordScreen(
                        onBack = { navController.popBackStack() },
                        onBackToSignIn = { navController.popBackStack() }
                    )
                }

                composable(NexaDestinations.RESET_PASSWORD) {
                    ResetPasswordScreen(
                        onDone = {
                            navController.navigate(NexaDestinations.SIGN_IN) {
                                popUpTo(NexaDestinations.RESET_PASSWORD) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(NexaDestinations.EMAIL_VERIFICATION) {
                    EmailVerificationScreen(
                        onVerified = { navController.navigate(NexaDestinations.PROFILE_SETUP) },
                        onSkip = { navController.enterMain() },
                        onSignIn = { navController.navigate(NexaDestinations.SIGN_IN) }
                    )
                }

                composable(NexaDestinations.PROFILE_SETUP) {
                    ProfileSetupScreen(onCompleted = { navController.enterMain() })
                }

                composable(NexaDestinations.HOME) {
                    HomeScreen(
                        onSearch = { navController.navigate(NexaDestinations.SEARCH) },
                        onNotifications = { navController.navigate(NexaDestinations.NOTIFICATIONS) },
                        onCreatePost = { navController.navigateTab(NexaDestinations.CREATE) },
                        onCreatePostPhoto = {
                            navController.navigateTab(NexaDestinations.CREATE)
                            navController.currentBackStackEntry?.savedStateHandle?.set("home_pick_photo", true)
                        },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) },
                        onOpenStory = { id -> navController.navigate(NexaDestinations.story(id)) },
                        onCreateStory = { navController.navigate(NexaDestinations.CREATE_STORY) },
                        onOpenLabs = { navController.navigate(NexaDestinations.LABS) },
                        onOpenWellbeing = { navController.navigate(NexaDestinations.WELLBEING) },
                        onOpenGatherings = { navController.navigate(NexaDestinations.GATHERINGS) },
                        onOpenGroups = { navController.navigate(NexaDestinations.GROUPS) }
                    )
                }

                composable(NexaDestinations.WORLDS) {
                    WorldsScreen(
                        onOpenCommunity = { id -> navController.navigate(NexaDestinations.community(id)) },
                        onCreateWorld = { navController.navigate(NexaDestinations.CREATE_WORLD) },
                        onOpenGatherings = { navController.navigate(NexaDestinations.GATHERINGS) }
                    )
                }

                composable(NexaDestinations.CREATE) { entry ->
                    val pickPhoto by entry.savedStateHandle.getStateFlow("home_pick_photo", false).collectAsStateWithLifecycle()
                    CreatePostScreen(onPublished = { navController.navigateTab(NexaDestinations.HOME) }, openPhotoPicker = pickPhoto,
                        onPhotoPickerConsumed = { entry.savedStateHandle["home_pick_photo"] = false })
                }

                composable(NexaDestinations.MESSAGES) {
                    MessagesScreen(
                        onNotificationSettings = { navController.navigate(NexaDestinations.NOTIFICATION_SETTINGS) },
                        onOpenConversation = { id -> navController.navigate(NexaDestinations.conversation(id)) },
                        onOpenProfile = { navController.navigate(NexaDestinations.PROFILE) },
                        onNotifications = { navController.navigate(NexaDestinations.NOTIFICATIONS) },
                        onSearch = { navController.navigate(NexaDestinations.SEARCH) },
                        onOpenGroups = { navController.navigate(NexaDestinations.GROUPS) },
                        onOpenFriends = { navController.navigate(NexaDestinations.MESSAGE_REQUESTS) },
                        onOpenSaved = { navController.navigate(NexaDestinations.STARRED_MESSAGES) },
                        onNewMessage = { navController.navigate(NexaDestinations.SEARCH) },
                        onFullscreenOverlay = { hideBottomBarForOverlay = it }
                    )
                }

                composable(NexaDestinations.PROFILE) {
                    ProfileScreen(
                        targetUserId = null,
                        onBack = null,
                        onEditProfile = { navController.navigate(NexaDestinations.EDIT_PROFILE) },
                        onCreateAccount = { navController.navigate(NexaDestinations.SIGN_UP) },
                        onSettings = { navController.navigate(NexaDestinations.SETTINGS) },
                        onOpenLabs = { navController.navigate(NexaDestinations.LABS) },
                        onOpenStudio = { navController.navigate(NexaDestinations.STUDIO) },
                        onOpenSaved = { navController.navigate(NexaDestinations.SAVED) },
                        onOpenNotifications = { navController.navigate(NexaDestinations.NOTIFICATIONS) },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) },
                        onOpenFollowers = { id -> navController.navigate(NexaDestinations.followers(id)) },
                        onOpenFollowing = { id -> navController.navigate(NexaDestinations.following(id)) },
                        onCreateStory = { navController.navigate(NexaDestinations.CREATE_STORY) },
                        onOpenStory = { id -> navController.navigate(NexaDestinations.story(id)) },
                        onCreatePost = { navController.navigateTab(NexaDestinations.CREATE) },
                        onOpenFriends = { navController.navigate(NexaDestinations.FRIENDS) },
                        onOpenProfileDetails = { navController.navigate(NexaDestinations.PROFILE_DETAILS) },
                        onOpenAchievements = { navController.navigate(NexaDestinations.ACHIEVEMENTS) },
                        onOpenOwnerDashboard = { navController.navigate(NexaDestinations.OWNER_DASHBOARD) }
                    )
                }

                composable(NexaDestinations.OWNER_DASHBOARD) {
                    OwnerDashboardScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.PROFILE_DETAILS) {
                    ProfileDetailsScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.SEARCH) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) },
                        onOpenWorld = { id -> navController.navigate(NexaDestinations.community(id)) },
                        onOpenSpace = { id -> navController.navigate(NexaDestinations.space(id)) }
                    )
                }

                composable(NexaDestinations.NOTIFICATIONS) {
                    NotificationsScreen(
                        onNotificationSettings = { navController.navigate(NexaDestinations.NOTIFICATION_SETTINGS) },
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) },
                        onOpen = { notification ->
                            val targetId = notification.targetId
                            if (!targetId.isNullOrBlank()) {
                                when (notification.targetKind) {
                                    NotificationTargetKind.POST -> navController.navigate(NexaDestinations.post(targetId))
                                    NotificationTargetKind.USER -> navController.navigate(NexaDestinations.user(targetId))
                                    NotificationTargetKind.COMMUNITY -> navController.navigate(NexaDestinations.community(targetId))
                                    NotificationTargetKind.SPACE -> navController.navigate(NexaDestinations.space(targetId))
                                    NotificationTargetKind.CLIP -> navController.navigate(NexaDestinations.clip(targetId))
                                    NotificationTargetKind.GROUP -> navController.navigate(NexaDestinations.group(targetId))
                                    NotificationTargetKind.PULSE -> { navController.navigate(NexaDestinations.PULSE);navController.currentBackStackEntry?.savedStateHandle?.set("pulse_notice_entry",true) }
                                    NotificationTargetKind.NONE -> Unit
                                }
                            }
                        }
                    )
                }

                composable(NexaDestinations.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onAppearance = { navController.navigate(NexaDestinations.APPEARANCE) },
                        onNotificationSettings = { navController.navigate(NexaDestinations.NOTIFICATION_SETTINGS) },
                        onSignedOut = { navController.enterWelcome() },
                        onPrivacy = { navController.navigate(NexaDestinations.PRIVACY) },
                        onEditProfile = { navController.navigate(NexaDestinations.EDIT_PROFILE) },
                        viewModel = settingsViewModel,
                    )
                }

                composable(NexaDestinations.NOTIFICATION_SETTINGS) {
                    NotificationSettingsScreen(onBack = { navController.popBackStack() }, viewModel = settingsViewModel)
                }

                composable(NexaDestinations.APPEARANCE) {
                    AppearanceScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.EDIT_PROFILE) {
                    EditProfileScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.USER) { entry ->
                    val userId = entry.arguments?.getString(NexaDestinations.USER_ARG).orEmpty()
                    ProfileScreen(
                        targetUserId = userId,
                        onBack = { navController.popBackStack() },
                        onEditProfile = { navController.navigate(NexaDestinations.EDIT_PROFILE) },
                        onCreateAccount = { navController.navigate(NexaDestinations.SIGN_UP) },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) },
                        onOpenFollowers = { id -> navController.navigate(NexaDestinations.followers(id)) },
                        onOpenFollowing = { id -> navController.navigate(NexaDestinations.following(id)) },
                        onOpenConversation = { id -> navController.navigate(NexaDestinations.conversation(id)) },
                        onCreateStory = { navController.navigate(NexaDestinations.CREATE_STORY) },
                        onOpenStory = { id -> navController.navigate(NexaDestinations.story(id)) },
                        onCreatePost = { navController.navigateTab(NexaDestinations.CREATE) },
                        onOpenFriends = { navController.navigate(NexaDestinations.FRIENDS) },
                        onSettings = { navController.navigate(NexaDestinations.SETTINGS) },
                        onOpenLabs = { navController.navigate(NexaDestinations.LABS) },
                        onOpenStudio = { navController.navigate(NexaDestinations.STUDIO) },
                        onOpenSaved = { navController.navigate(NexaDestinations.SAVED) },
                        onOpenNotifications = { navController.navigate(NexaDestinations.NOTIFICATIONS) },
                        onOpenProfileDetails = { navController.navigate(NexaDestinations.PROFILE_DETAILS) },
                        onOpenAchievements = { navController.navigate(NexaDestinations.ACHIEVEMENTS) },
                        onOpenOwnerDashboard = { navController.navigate(NexaDestinations.OWNER_DASHBOARD) }
                    )
                }

                composable(NexaDestinations.FRIENDS) {
                    FriendsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(NexaDestinations.GROUPS) {
                    GroupsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenGroup = { id -> navController.navigate(NexaDestinations.group(id)) },
                        onCreateGroup = { navController.navigate(NexaDestinations.CREATE_GROUP) }
                    )
                }

                composable(NexaDestinations.CREATE_GROUP) {
                    CreateGroupScreen(
                        onBack = { navController.popBackStack() },
                        onCreated = { id ->
                            navController.navigate(NexaDestinations.group(id)) {
                                popUpTo(NexaDestinations.CREATE_GROUP) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = NexaDestinations.GROUP,
                    arguments = listOf(navArgument(NexaDestinations.GROUP_ARG) { type = NavType.StringType })
                ) { entry ->
                    val groupId = entry.arguments?.getString(NexaDestinations.GROUP_ARG).orEmpty()
                    GroupDetailScreen(
                        groupId = groupId,
                        onBack = { navController.popBackStack() },
                        onOpenMembers = { id -> navController.navigate(NexaDestinations.groupMembers(id)) },
                        onOpenSettings = { id -> navController.navigate(NexaDestinations.groupSettings(id)) },
                        onOpenRequests = { id -> navController.navigate(NexaDestinations.groupRequests(id)) },
                        onOpenComments = { id, postId ->
                            navController.navigate(NexaDestinations.groupComments(id, postId))
                        },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.GROUP_MEMBERS,
                    arguments = listOf(navArgument(NexaDestinations.GROUP_ARG) { type = NavType.StringType })
                ) { entry ->
                    val groupId = entry.arguments?.getString(NexaDestinations.GROUP_ARG).orEmpty()
                    GroupMembersScreen(
                        groupId = groupId,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.GROUP_SETTINGS,
                    arguments = listOf(navArgument(NexaDestinations.GROUP_ARG) { type = NavType.StringType })
                ) { entry ->
                    val groupId = entry.arguments?.getString(NexaDestinations.GROUP_ARG).orEmpty()
                    GroupSettingsScreen(
                        groupId = groupId,
                        onBack = { navController.popBackStack() },
                        onDeleted = {
                            if (!navController.popBackStack(NexaDestinations.GROUPS, false)) {
                                navController.navigate(NexaDestinations.GROUPS)
                            }
                        },
                        onLeft = {
                            if (!navController.popBackStack(NexaDestinations.GROUPS, false)) {
                                navController.navigate(NexaDestinations.GROUPS)
                            }
                        }
                    )
                }

                composable(
                    route = NexaDestinations.GROUP_REQUESTS,
                    arguments = listOf(navArgument(NexaDestinations.GROUP_ARG) { type = NavType.StringType })
                ) { entry ->
                    val groupId = entry.arguments?.getString(NexaDestinations.GROUP_ARG).orEmpty()
                    GroupJoinRequestsScreen(
                        groupId = groupId,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.GROUP_COMMENTS,
                    arguments = listOf(
                        navArgument(NexaDestinations.GROUP_ARG) { type = NavType.StringType },
                        navArgument(NexaDestinations.GROUP_POST_ARG) { type = NavType.StringType }
                    )
                ) { entry ->
                    val groupId = entry.arguments?.getString(NexaDestinations.GROUP_ARG).orEmpty()
                    val postId = entry.arguments?.getString(NexaDestinations.GROUP_POST_ARG).orEmpty()
                    GroupCommentsScreen(
                        groupId = groupId,
                        postId = postId,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.FOLLOWERS,
                    arguments = listOf(navArgument(NexaDestinations.USER_ARG) { type = NavType.StringType })
                ) { entry ->
                    val userId = entry.arguments?.getString(NexaDestinations.USER_ARG).orEmpty()
                    FollowListScreen(
                        targetUserId = userId,
                        mode = FollowListMode.FOLLOWERS,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.FOLLOWING,
                    arguments = listOf(navArgument(NexaDestinations.USER_ARG) { type = NavType.StringType })
                ) { entry ->
                    val userId = entry.arguments?.getString(NexaDestinations.USER_ARG).orEmpty()
                    FollowListScreen(
                        targetUserId = userId,
                        mode = FollowListMode.FOLLOWING,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.COMMUNITY,
                    arguments = listOf(navArgument(NexaDestinations.COMMUNITY_ARG) { type = NavType.StringType })
                ) { entry ->
                    val communityId = entry.arguments?.getString(NexaDestinations.COMMUNITY_ARG).orEmpty()
                    CommunityDetailsScreen(
                        communityId = communityId,
                        onBack = { navController.popBackStack() },
                        onOpenSpaces = { id -> navController.navigate(NexaDestinations.spaces(id)) },
                        onManageWorld = { id -> navController.navigate(NexaDestinations.worldManagement(id)) },
                        onEditWorld = { id -> navController.navigate(NexaDestinations.editWorld(id)) },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.WORLD_MANAGEMENT,
                    arguments = listOf(navArgument(NexaDestinations.COMMUNITY_ARG) { type = NavType.StringType })
                ) { entry ->
                    val worldId = entry.arguments?.getString(NexaDestinations.COMMUNITY_ARG).orEmpty()
                    WorldManagementScreen(worldId = worldId, onBack = { navController.popBackStack() })
                }

                composable(
                    route = NexaDestinations.POST,
                    arguments = listOf(navArgument(NexaDestinations.POST_ARG) { type = NavType.StringType })
                ) { entry ->
                    val postId = entry.arguments?.getString(NexaDestinations.POST_ARG).orEmpty()
                    PostDetailScreen(
                        postId = postId,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(NexaDestinations.SAVED) {
                    SavedPostsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.STORY_VIEWER,
                    arguments = listOf(navArgument(NexaDestinations.STORY_ARG) { type = NavType.StringType })
                ) { entry ->
                    val authorId = entry.arguments?.getString(NexaDestinations.STORY_ARG).orEmpty()
                    StoryViewerScreen(authorId = authorId, onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.CREATE_STORY) {
                    CreateStoryScreen(
                        onBack = { navController.popBackStack() },
                        onCreated = { navController.popBackStack() }
                    )
                }

                composable(NexaDestinations.CREATE_WORLD) {
                    CreateWorldScreen(
                        communityId = null,
                        onBack = { navController.popBackStack() },
                        onSaved = { id -> navController.navigate(NexaDestinations.community(id)) {
                            popUpTo(NexaDestinations.CREATE_WORLD) { inclusive = true }
                        } }
                    )
                }

                composable(
                    route = NexaDestinations.EDIT_WORLD,
                    arguments = listOf(navArgument(NexaDestinations.EDIT_WORLD_ARG) { type = NavType.StringType })
                ) { entry ->
                    val communityId = entry.arguments?.getString(NexaDestinations.EDIT_WORLD_ARG).orEmpty()
                    CreateWorldScreen(
                        communityId = communityId,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = NexaDestinations.SPACES,
                    arguments = listOf(navArgument(NexaDestinations.SPACES_ARG) { type = NavType.StringType })
                ) { entry ->
                    val communityId = entry.arguments?.getString(NexaDestinations.SPACES_ARG).orEmpty()
                    SpacesScreen(
                        communityId = communityId,
                        onBack = { navController.popBackStack() },
                        onOpenSpace = { id -> navController.navigate(NexaDestinations.space(id)) },
                        onCreateSpace = { navController.navigate(NexaDestinations.createSpace(communityId)) }
                    )
                }

                composable(
                    route = NexaDestinations.CREATE_SPACE,
                    arguments = listOf(navArgument(NexaDestinations.CREATE_SPACE_ARG) { type = NavType.StringType })
                ) { entry ->
                    val communityId = entry.arguments?.getString(NexaDestinations.CREATE_SPACE_ARG).orEmpty()
                    CreateSpaceScreen(
                        communityId = communityId,
                        onBack = { navController.popBackStack() },
                        onCreated = { id -> navController.navigate(NexaDestinations.space(id)) {
                            popUpTo(NexaDestinations.CREATE_SPACE) { inclusive = true }
                        } }
                    )
                }

                composable(
                    route = NexaDestinations.SPACE,
                    arguments = listOf(navArgument(NexaDestinations.SPACE_ARG) { type = NavType.StringType })
                ) { entry ->
                    val spaceId = entry.arguments?.getString(NexaDestinations.SPACE_ARG).orEmpty()
                    SpaceDetailScreen(spaceId = spaceId, onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.CLIPS) {
                    ClipsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenClip = { id -> navController.navigate(NexaDestinations.clip(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.CLIP,
                    arguments = listOf(navArgument(NexaDestinations.CLIP_ARG) { type = NavType.StringType })
                ) { entry ->
                    val clipId = entry.arguments?.getString(NexaDestinations.CLIP_ARG).orEmpty()
                    ClipDetailScreen(clipId = clipId, onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.SAFETY) {
                    SafetyScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.PRIVACY) {
                    PrivacyScreen(
                        onBack = { navController.popBackStack() },
                        onBlockedAccounts = { navController.navigate(NexaDestinations.SAFETY) },
                        onAccountDeleted = { navController.enterWelcome() },
                        onAccountDeactivated = { navController.enterWelcome() }
                    )
                }

                composable(NexaDestinations.ACHIEVEMENTS) {
                    AchievementsScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.AI) {
                    AiAssistantScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.LABS) {
                    LabsScreen(
                        onBack = { navController.popBackStack() },
                        onPulse = { navController.navigate(NexaDestinations.PULSE) },
                        onGatherings = { navController.navigate(NexaDestinations.GATHERINGS) },
                        onCapsules = { navController.navigate(NexaDestinations.CAPSULES) },
                        onStudio = { navController.navigate(NexaDestinations.STUDIO) },
                        onWellbeing = { navController.navigate(NexaDestinations.WELLBEING) }
                    )
                }

                composable(NexaDestinations.PULSE) { entry ->
                    val noticeEntry by entry.savedStateHandle.getStateFlow("pulse_notice_entry",false).collectAsStateWithLifecycle()
                    PulseScreen(
                        openNotices=noticeEntry,
                        onNoticesOpened={entry.savedStateHandle["pulse_notice_entry"]=false},
                        onBack = { if(!navController.popBackStack()) navController.navigateTab(NexaDestinations.HOME) },
                        onOpenProfile = { id -> navController.navigate(NexaDestinations.user(id)) },
                        onOpenWorld = { id -> navController.navigate(NexaDestinations.community(id)) },
                        onSearch = { navController.navigate(NexaDestinations.SEARCH) },
                        onNotifications = { navController.navigate(NexaDestinations.NOTIFICATIONS) },
                        onMyProfile = { navController.navigateTab(NexaDestinations.PROFILE) },
                        onAI = { navController.navigate(NexaDestinations.AI) }
                    )
                }

                composable(NexaDestinations.GATHERINGS) {
                    GatheringsScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { id -> navController.navigate(NexaDestinations.gathering(id)) },
                        onCreate = { navController.navigate(NexaDestinations.CREATE_GATHERING) }
                    )
                }

                composable(NexaDestinations.CREATE_GATHERING) {
                    CreateGatheringScreen(
                        onBack = { navController.popBackStack() },
                        onCreated = { id ->
                            navController.navigate(NexaDestinations.gathering(id)) {
                                popUpTo(NexaDestinations.CREATE_GATHERING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = NexaDestinations.GATHERING,
                    arguments = listOf(
                        navArgument(NexaDestinations.GATHERING_ARG) { type = NavType.StringType }
                    )
                ) { entry ->
                    val gatheringId = entry.arguments
                        ?.getString(NexaDestinations.GATHERING_ARG)
                        .orEmpty()
                    GatheringDetailScreen(
                        gatheringId = gatheringId,
                        onBack = { navController.popBackStack() },
                        onDeleted = { navController.popBackStack() }
                    )
                }

                composable(NexaDestinations.CAPSULES) {
                    CapsulesScreen(
                        onBack = { navController.popBackStack() },
                        onCreate = { navController.navigate(NexaDestinations.CREATE_CAPSULE) }
                    )
                }

                composable(NexaDestinations.CREATE_CAPSULE) {
                    CreateCapsuleScreen(
                        onBack = { navController.popBackStack() },
                        onCreated = { navController.popBackStack() }
                    )
                }

                composable(NexaDestinations.STUDIO) {
                    StudioScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPost = { id -> navController.navigate(NexaDestinations.post(id)) }
                    )
                }

                composable(NexaDestinations.WELLBEING) {
                    WellbeingScreen(onBack = { navController.popBackStack() })
                }

                composable(NexaDestinations.STARRED_MESSAGES) {
                    StarredMessagesScreen(
                        onBack = { navController.popBackStack() },
                        onOpenConversation = { id -> navController.navigate(NexaDestinations.conversation(id)) }
                    )
                }

                composable(NexaDestinations.MESSAGE_REQUESTS) {
                    MessageRequestsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenConversation = { id -> navController.navigate(NexaDestinations.conversation(id)) }
                    )
                }

                composable(
                    route = NexaDestinations.CONVERSATION,
                    arguments = listOf(navArgument(NexaDestinations.CONVERSATION_ARG) { type = NavType.StringType })
                ) { entry ->
                    val conversationId = entry.arguments?.getString(NexaDestinations.CONVERSATION_ARG).orEmpty()
                    ConversationScreen(
                        conversationId = conversationId,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            }
        }
    }
}

private fun NavHostController.enterMain() {
    navigate(NexaDestinations.HOME) {
        popUpTo(graph.id) { inclusive = true }
    }
}

private fun NavHostController.enterWelcome() {
    navigate(NexaDestinations.WELCOME) {
        popUpTo(graph.id) { inclusive = true }
    }
}

private fun NavHostController.navigateTab(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        // Save each tab's own back stack from the graph's real start destination.
        // Using a hard-coded HOME route can restore an unrelated saved destination.
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
