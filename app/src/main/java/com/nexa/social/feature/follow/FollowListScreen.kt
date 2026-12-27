package com.nexa.social.feature.follow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.domain.model.User
import com.nexa.social.feature.presence.PresenceViewModel
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.OnlineAvatar
import com.nexa.social.ui.components.initialsOf

val FollowListMode.titleRes: Int
    get() = when (this) {
        FollowListMode.FOLLOWERS -> R.string.follow_list_followers_title
        FollowListMode.FOLLOWING -> R.string.follow_list_following_title
        FollowListMode.ACTIVE -> R.string.friends_tab_active
        FollowListMode.SUGGESTIONS -> R.string.friends_tab_suggestions
    }

val FollowListMode.emptyTitleRes: Int
    get() = when (this) {
        FollowListMode.FOLLOWERS -> R.string.follow_list_empty_followers
        FollowListMode.FOLLOWING -> R.string.follow_list_empty_following
        FollowListMode.ACTIVE -> R.string.friends_active_empty_title
        FollowListMode.SUGGESTIONS -> R.string.friends_suggestions_empty_title
    }

val FollowListMode.emptyBodyRes: Int
    get() = when (this) {
        FollowListMode.ACTIVE -> R.string.friends_active_empty_body
        FollowListMode.SUGGESTIONS -> R.string.friends_suggestions_empty_body
        else -> R.string.follow_list_empty_body
    }

@Composable
fun FollowListScreen(
    targetUserId: String,
    mode: FollowListMode,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    viewModel: FollowListViewModel = viewModel(
        factory = FollowListViewModel.factory(targetUserId, mode),
        key = "follow_${mode.name}_$targetUserId"
    ),
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory)
) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val overrides by viewModel.overrides.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val requestPending by viewModel.requestPending.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(
            title = stringResource(mode.titleRes),
            onBack = onBack
        )

        FollowListContent(
            users = users,
            followingIds = followingIds,
            currentUserId = currentUserId,
            overrides = overrides,
            pending = pending,
            requestPending = requestPending,
            emptyTitle = stringResource(mode.emptyTitleRes),
            emptyBody = stringResource(mode.emptyBodyRes),
            onOpenProfile = onOpenProfile,
            onToggleFollowing = viewModel::toggleFollowing,
            onRemoveFollower = if (mode == FollowListMode.FOLLOWERS && targetUserId == currentUserId) viewModel::removeFollower else null,
            presenceViewModel = presenceViewModel,
            error = error,
            onConsumeError = viewModel::consumeError
        )
    }
}

/**
 * Shared follow list body with live search, count badge, subtle dividers, and pill action buttons.
 * Reused by standalone follow screens and FriendsScreen so list behavior stays defined once.
 */
@Composable
fun FollowListContent(
    users: List<User>,
    followingIds: Set<String>,
    currentUserId: String?,
    overrides: Map<String, Boolean>,
    pending: Set<String>,
    requestPending: Set<String> = emptySet(),
    emptyTitle: String,
    emptyBody: String,
    onOpenProfile: (String) -> Unit,
    onToggleFollowing: (String, Boolean) -> Unit,
    onRemoveFollower: ((String) -> Unit)? = null,
    presenceViewModel: PresenceViewModel,
    modifier: Modifier = Modifier,
    emptyIcon: ImageVector = Icons.Filled.People,
    error: Boolean = false,
    onConsumeError: () -> Unit = {}
) {
    val snackbarHost = LocalSnackbarHostState.current
    val errorMessage = stringResource(R.string.follow_action_failed)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(error) {
        if (error) {
            snackbarHost?.showSnackbar(errorMessage)
            onConsumeError()
        }
    }

    val filtered = remember(users, searchQuery) {
        if (searchQuery.isBlank()) users
        else users.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.username.contains(searchQuery, ignoreCase = true) ||
                it.city.orEmpty().contains(searchQuery, ignoreCase = true)
        }
    }

    if (users.isEmpty()) {
        NexaEmptyState(
            icon = emptyIcon,
            title = emptyTitle,
            body = emptyBody
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            // Instant Search Bar + Count Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    placeholder = { Text("ابحث بالاسم أو اسم المستخدم…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(19.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                        focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = colors.primary.copy(alpha = 0.45f)
                    )
                )
                Text(
                    text = if (searchQuery.isBlank()) "العدد: ${users.size}" else "النتائج: ${filtered.size} من ${users.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (filtered.isEmpty()) {
                NexaEmptyState(
                    icon = Icons.Filled.Search,
                    title = "لا توجد نتائج مطابقة",
                    body = "جرّب البحث باسم آخر."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { user ->
                        FollowRow(
                            user = user,
                            isSelf = currentUserId == null || user.id == currentUserId,
                            isFollowing = overrides[user.id] ?: (user.id in followingIds),
                            busy = user.id in pending,
                            isFollowRequestPending = user.id in requestPending,
                            onOpen = { onOpenProfile(user.id) },
                            onToggle = { follow -> onToggleFollowing(user.id, follow) },
                            onRemoveFollower = onRemoveFollower?.let { remove -> { remove(user.id) } },
                            presenceViewModel = presenceViewModel
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                            color = colors.outlineVariant.copy(alpha = 0.30f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowRow(
    user: User,
    isSelf: Boolean,
    isFollowing: Boolean,
    busy: Boolean,
    isFollowRequestPending: Boolean,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRemoveFollower: (() -> Unit)?,
    presenceViewModel: PresenceViewModel
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OnlineAvatar(
            userId = user.id,
            imageUrl = user.avatarUri,
            size = 50.dp,
            showPresence = !isSelf,
            fallbackInitials = initialsOf(user.displayName),
            presenceViewModel = presenceViewModel
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "@${user.username}" + (user.city?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (user.bio.isNotBlank()) {
                Text(
                    text = user.bio,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (!isSelf) {
            when {
                busy -> CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                onRemoveFollower != null -> {
                    OutlinedButton(
                        onClick = onRemoveFollower,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_remove_follower),
                            color = colors.error,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                isFollowRequestPending -> {
                    OutlinedButton(
                        onClick = { onToggle(false) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_follow_requested),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                isFollowing -> {
                    FilledTonalButton(
                        onClick = { onToggle(false) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_unfollow),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                else -> {
                    Button(
                        onClick = { onToggle(true) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_follow),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
