package com.nexa.social.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.feature.follow.FollowListContent
import com.nexa.social.feature.follow.FollowListMode
import com.nexa.social.feature.follow.FollowListViewModel
import com.nexa.social.feature.follow.emptyBodyRes
import com.nexa.social.feature.follow.emptyTitleRes
import com.nexa.social.feature.follow.titleRes
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaTopBar

/**
 * Friends hub opened from the profile screen with cohesive icon tabs and searchable pill-button lists.
 */
@Composable
fun FriendsScreen(
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory)
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val suggestionsViewModel: FollowListViewModel = viewModel(
        factory = FollowListViewModel.factory("", FollowListMode.SUGGESTIONS),
        key = "friends_suggestions"
    )
    val currentUserId by suggestionsViewModel.currentUserId.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.friends_title), onBack = onBack)

        Surface(color = colors.surface) {
            Column {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = colors.primary,
                    edgePadding = 12.dp,
                    divider = {}
                ) {
                    FriendsTab(selectedTab == 0, stringResource(FollowListMode.ACTIVE.titleRes), Icons.Filled.Wifi) { selectedTab = 0 }
                    FriendsTab(selectedTab == 1, stringResource(FollowListMode.FOLLOWING.titleRes), Icons.Filled.People) { selectedTab = 1 }
                    FriendsTab(selectedTab == 2, stringResource(FollowListMode.FOLLOWERS.titleRes), Icons.Filled.Group) { selectedTab = 2 }
                    FriendsTab(selectedTab == 3, stringResource(FollowListMode.SUGGESTIONS.titleRes), Icons.Filled.PersonAdd) { selectedTab = 3 }
                }
                HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                0 -> FollowTab(currentUserId, FollowListMode.ACTIVE, onOpenProfile, presenceViewModel)
                1 -> FollowTab(currentUserId, FollowListMode.FOLLOWING, onOpenProfile, presenceViewModel)
                2 -> FollowTab(currentUserId, FollowListMode.FOLLOWERS, onOpenProfile, presenceViewModel)
                else -> SuggestionsTab(suggestionsViewModel, onOpenProfile, presenceViewModel)
            }
        }
    }
}

@Composable
private fun FriendsTab(selected: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    Tab(
        selected = selected,
        onClick = onClick,
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = label,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
private fun FollowTab(
    userId: String?,
    mode: FollowListMode,
    onOpenProfile: (String) -> Unit,
    presenceViewModel: PresenceViewModel
) {
    val emptyTitle = stringResource(mode.emptyTitleRes)
    val emptyBody = stringResource(mode.emptyBodyRes)
    if (userId == null) {
        NexaEmptyState(icon = Icons.Filled.People, title = emptyTitle, body = emptyBody)
        return
    }

    val followViewModel: FollowListViewModel = viewModel(
        factory = FollowListViewModel.factory(userId, mode),
        key = "friends_${mode.name}_$userId"
    )
    val users by followViewModel.users.collectAsStateWithLifecycle()
    val followingIds by followViewModel.followingIds.collectAsStateWithLifecycle()
    val currentUserId by followViewModel.currentUserId.collectAsStateWithLifecycle()
    val overrides by followViewModel.overrides.collectAsStateWithLifecycle()
    val pending by followViewModel.pending.collectAsStateWithLifecycle()
    val requestPending by followViewModel.requestPending.collectAsStateWithLifecycle()
    val error by followViewModel.error.collectAsStateWithLifecycle()

    FollowListContent(
        users = users,
        followingIds = followingIds,
        currentUserId = currentUserId,
        overrides = overrides,
        pending = pending,
        requestPending = requestPending,
        emptyTitle = emptyTitle,
        emptyBody = emptyBody,
        onOpenProfile = onOpenProfile,
        onToggleFollowing = followViewModel::toggleFollowing,
        presenceViewModel = presenceViewModel,
        error = error,
        onConsumeError = followViewModel::consumeError
    )
}

@Composable
private fun SuggestionsTab(
    viewModel: FollowListViewModel,
    onOpenProfile: (String) -> Unit,
    presenceViewModel: PresenceViewModel
) {
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    if (currentUserId == null) {
        NexaEmptyState(
            icon = Icons.Filled.AutoAwesome,
            title = stringResource(FollowListMode.SUGGESTIONS.emptyTitleRes),
            body = stringResource(FollowListMode.SUGGESTIONS.emptyBodyRes)
        )
        return
    }

    val users by viewModel.users.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val overrides by viewModel.overrides.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val requestPending by viewModel.requestPending.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    FollowListContent(
        users = users,
        followingIds = followingIds,
        currentUserId = currentUserId,
        overrides = overrides,
        pending = pending,
        requestPending = requestPending,
        emptyTitle = stringResource(FollowListMode.SUGGESTIONS.emptyTitleRes),
        emptyBody = stringResource(FollowListMode.SUGGESTIONS.emptyBodyRes),
        emptyIcon = Icons.Filled.AutoAwesome,
        onOpenProfile = onOpenProfile,
        onToggleFollowing = viewModel::toggleFollowing,
        presenceViewModel = presenceViewModel,
        error = error,
        onConsumeError = viewModel::consumeError
    )
}
