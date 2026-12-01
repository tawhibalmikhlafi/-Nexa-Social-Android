package com.nexa.social.feature.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.domain.model.Group
import com.nexa.social.domain.model.GroupInvite
import com.nexa.social.domain.model.GroupPrivacy
import com.nexa.social.domain.model.GroupSearchResult
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaRadius
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun GroupsScreen(
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: () -> Unit,
    viewModel: GroupsViewModel = viewModel(factory = GroupsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedSection by remember { mutableStateOf("mine") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    Scaffold(
        topBar = {
            NexaTopBar(
                title = stringResource(R.string.groups_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateGroup) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.groups_new))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQuery,
                placeholder = { Text(stringResource(R.string.groups_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(NexaRadius.pill),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.md),
            )
            if (state.searchQuery.isBlank()) {
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = NexaSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(listOf(
                        "mine" to "مجموعاتي",
                        "discover" to "اكتشف",
                        "invites" to "الدعوات",
                        "admin" to "أديرها"
                    )) { (key, title) ->
                        FilterChip(
                            selected = selectedSection == key,
                            onClick = {
                                selectedSection = key
                                if (key == "discover" && state.discoverGroups.isEmpty()) viewModel.discover(selectedCategory)
                            },
                            label = {
                                Text(if (key == "invites" && state.invites.isNotEmpty()) "$title (${state.invites.size})" else title,
                                    maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
                if (selectedSection == "discover") {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = NexaSpacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("الكل", "تقنية", "تعليم", "ألعاب", "تصميم", "رياضة")) { label ->
                            val value = label.takeUnless { it == "الكل" }
                            FilterChip(
                                selected = selectedCategory == value,
                                onClick = {
                                    selectedCategory = value
                                    viewModel.discover(value)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
            if (state.isLoading || state.isSearching || (selectedSection == "discover" && state.isDiscovering)) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg)
                        .clip(RoundedCornerShape(NexaRadius.pill))
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 0.dp, top = NexaSpacing.sm, end = 0.dp, bottom = 96.dp)
            ) {
                val searching = state.searchQuery.isNotBlank()
                when {
                    searching -> {
                        item { SectionTitle(stringResource(R.string.groups_search_results, state.searchResults.size)) }
                        if (state.searchResults.isEmpty() && !state.isSearching) {
                            item { EmptyState(stringResource(R.string.groups_search_empty)) }
                        } else {
                            items(state.searchResults, key = { it.id }) { result ->
                                SearchResultRow(result, onClick = { onOpenGroup(result.id) })
                            }
                        }
                    }
                    selectedSection == "discover" -> {
                        item { SectionTitle("مجموعات مقترحة لك") }
                        if (state.discoverGroups.isEmpty() && !state.isDiscovering) {
                            item { EmptyState("لا توجد مجموعات عامة لهذه الفئة حالياً") }
                        } else {
                            items(state.discoverGroups, key = { it.id }) { result ->
                                SearchResultRow(result, onClick = { onOpenGroup(result.id) })
                            }
                        }
                    }
                    selectedSection == "invites" -> {
                        item { SectionTitle(stringResource(R.string.groups_invites_title, state.invites.size)) }
                        if (state.invites.isEmpty()) item { EmptyState("لا توجد دعوات معلّقة") }
                        items(state.invites, key = { it.id }) { invite ->
                            InviteRow(
                                invite = invite,
                                isResponding = invite.id in state.respondingInvites,
                                onAccept = { viewModel.respondToInvite(invite.id, true) },
                                onDecline = { viewModel.respondToInvite(invite.id, false) }
                            )
                        }
                    }
                    else -> {
                        val filtered = if (selectedSection == "admin")
                            state.myGroups.filter { it.canManage }
                        else state.myGroups
                        if (state.error != null) {
                            item {
                                Text(stringResource(R.string.groups_error),
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                                    color = MaterialTheme.colorScheme.error)
                            }
                        }
                        item {
                            SectionTitle(if (selectedSection == "admin")
                                "المجموعات التي تديرها (${filtered.size})"
                            else stringResource(R.string.groups_mine_title, filtered.size))
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyState(if (selectedSection == "admin")
                                "لا توجد مجموعات تديرها" else stringResource(R.string.groups_empty)) }
                        }
                        items(filtered, key = { it.id }) { group ->
                            GroupRow(group = group, onClick = { onOpenGroup(group.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.sm),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun EmptyState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xl)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GroupRow(group: Group, onClick: () -> Unit) {
    NexaCard(
        modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs),
        onClick = onClick,
        padding = 16,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexaAvatar(
                displayName = group.name,
                avatarUri = group.avatarUrl,
                size = 60.dp,
            )
            Spacer(Modifier.width(NexaSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (group.description.isNotBlank()) {
                    Spacer(Modifier.size(NexaSpacing.xxs))
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(NexaSpacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrivacyPill(group.privacy)
                    Spacer(Modifier.width(NexaSpacing.sm))
                    Text(
                        text = stringResource(R.string.groups_members_count, group.memberCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(NexaRadius.pill))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun PrivacyPill(privacy: GroupPrivacy) {
    val isPublic = privacy == GroupPrivacy.PUBLIC
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(NexaRadius.pill))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(horizontal = NexaSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (isPublic) Icons.Filled.Public else Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = stringResource(
                if (isPublic) R.string.groups_public else R.string.groups_private
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SearchResultRow(result: GroupSearchResult, onClick: () -> Unit) {
    NexaCard(
        modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs),
        onClick = onClick,
        padding = 16,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexaAvatar(
                displayName = result.name,
                avatarUri = result.avatarUrl,
                size = 56.dp,
            )
            Spacer(Modifier.width(NexaSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = result.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (result.description.isNotBlank()) {
                    Text(
                        text = result.description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.groups_search_meta,
                        result.memberCount,
                        stringResource(
                            if (result.privacy == GroupPrivacy.PUBLIC) {
                                R.string.groups_public
                            } else {
                                R.string.groups_private
                            }
                        ),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InviteRow(
    invite: GroupInvite,
    isResponding: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    NexaCard(
        modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs),
        padding = 16,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexaAvatar(
                displayName = invite.groupName,
                avatarUri = invite.groupAvatarUrl,
                size = 44.dp,
            )
            Spacer(Modifier.width(NexaSpacing.md))
            Text(
                text = stringResource(
                    R.string.groups_invite_message,
                    invite.inviterName,
                    invite.groupName,
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.padding(top = NexaSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
        ) {
            Button(
                onClick = onAccept,
                enabled = !isResponding,
                shape = RoundedCornerShape(NexaRadius.pill),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.groups_accept))
            }
            OutlinedButton(
                onClick = onDecline,
                enabled = !isResponding,
                shape = RoundedCornerShape(NexaRadius.pill),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.groups_decline))
            }
        }
    }
}
