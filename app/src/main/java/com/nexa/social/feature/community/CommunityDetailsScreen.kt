package com.nexa.social.feature.community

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.ui.components.CommunityPostCard
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaCover
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.rememberImagePicker
import com.nexa.social.ui.theme.NexaSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityDetailsScreen(
    communityId: String,
    onBack: () -> Unit,
    onOpenSpaces: (String) -> Unit = {},
    onManageWorld: (String) -> Unit = {},
    onEditWorld: (String) -> Unit = {},
    onOpenProfile: (String) -> Unit = {},
    viewModel: CommunityDetailsViewModel = viewModel(
        factory = CommunityDetailsViewModel.factory(communityId),
        key = communityId
    )
) {
    val community by viewModel.community.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val postError by viewModel.postError.collectAsStateWithLifecycle()
    val publishing by viewModel.publishing.collectAsStateWithLifecycle()
    val myId by viewModel.myId.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val selectedPostId by viewModel.selectedPostId.collectAsStateWithLifecycle()
    val selectedComments by viewModel.selectedComments.collectAsStateWithLifecycle()
    val commentsBusy by viewModel.commentsBusy.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    var commentText by rememberSaveable { mutableStateOf("") }
    var replyingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var reportPostId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportReason by rememberSaveable { mutableStateOf("") }
    var deletePostId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val current = community
    if (current == null) {
        Column(Modifier.fillMaxSize()) {
            NexaTopBar(title = stringResource(R.string.worlds_title), onBack = onBack)
            Text("جارٍ تحميل العالم أو التحقق من صلاحية الوصول",
                modifier = Modifier.padding(NexaSpacing.lg),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val canManage = current.createdByMe ||
        members.any { it.userId == myId && it.role == com.nexa.social.domain.model.CommunityRole.MODERATOR }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(
            title = current.name,
            onBack = onBack,
            actions = {
                if (canManage) {
                    androidx.compose.material3.IconButton(onClick = { onManageWorld(current.id) }) {
                        Icon(Icons.Filled.Settings, contentDescription = "إدارة العالم")
                    }
                }
                androidx.compose.material3.IconButton(onClick = { onOpenSpaces(current.id) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = stringResource(R.string.spaces_title)
                    )
                }
                if (current.createdByMe) {
                    androidx.compose.material3.IconButton(onClick = { onEditWorld(current.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.world_edit_title)
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = NexaSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.lg)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                    NexaCover(
                        seed = current.coverColorSeed,
                        coverUri = current.coverUri,
                        height = 150.dp
                    )
                    Spacer(Modifier.height(NexaSpacing.md))
                    Text(text = current.name, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(NexaSpacing.xs))
                    Text(
                        text = current.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(NexaSpacing.sm))
                    Text(
                        text = "${current.sampleMemberCount} ${stringResource(R.string.community_members)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(NexaSpacing.md))
                    if (current.createdByMe) {
                        Text(stringResource(R.string.world_owner), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                    } else if (current.isJoinedLocally) {
                        NexaSecondaryButton(
                            text = stringResource(R.string.action_leave),
                            onClick = viewModel::toggleMembership
                        )
                    } else {
                        NexaPrimaryButton(
                            text = if (current.privacy == com.nexa.social.domain.model.WorldPrivacy.PRIVATE)
                                "طلب الانضمام" else stringResource(R.string.action_join),
                            onClick = viewModel::toggleMembership
                        )
                    }
                    notice?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(NexaSpacing.sm))
                }
            }

            item {
                ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(stringResource(R.string.community_tab_posts)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("المساحات") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(stringResource(R.string.community_tab_events)) }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text(stringResource(R.string.community_members)) }
                    )
                    Tab(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        text = { Text(stringResource(R.string.community_tab_about)) }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (current.isJoinedLocally) {
                        item {
                            CommunityComposer(
                                allowImages = current.privacy == com.nexa.social.domain.model.WorldPrivacy.PUBLIC_LISTED,
                                publishing = publishing,
                                onPublish = { text, imageUri, onSuccess ->
                                    viewModel.createPost(text, listOfNotNull(imageUri), onSuccess)
                                }
                            )
                            if (postError) {
                                Text(
                                    text = stringResource(R.string.world_post_save_failed),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                                )
                            }
                        }
                    }
                    if (posts.isEmpty()) {
                        item {
                            NexaEmptyState(
                                icon = Icons.Filled.Forum,
                                title = stringResource(R.string.community_no_posts),
                                body = stringResource(R.string.create_hint)
                            )
                        }
                    } else {
                        items(posts, key = { it.id }) { post ->
                            CommunityPostCard(
                                post = post,
                                onLike = { viewModel.togglePostLike(post.id) },
                                onReaction = { emoji -> viewModel.togglePostLike(post.id, emoji) },
                                onOpenComments = { viewModel.openComments(post.id) },
                                onDeletePost = if (canManage || post.author.id == myId)
                                    ({ deletePostId = post.id }) else null,
                                onReportPost = if (current.isJoinedLocally && post.author.id != myId)
                                    ({ reportPostId = post.id }) else null,
                                onOpenProfile = onOpenProfile,
                                modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                            )
                        }
                    }
                    if (posts.isNotEmpty()) item(key = "older-world-posts") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton(onClick = viewModel::loadMorePosts, enabled = !loadingMore) {
                                Text(if (loadingMore) "جارٍ التحميل..." else "تحميل منشورات أقدم")
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        NexaCard(
                            onClick = { onOpenSpaces(current.id) },
                            modifier = Modifier.padding(horizontal = NexaSpacing.lg)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Column {
                                    Text(
                                        "مساحات العالم المشتركة",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                    Text(
                                        "افتح المساحات والموارد والتحديات التي يتشاركها الأعضاء",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "استعراض المساحات",
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (current.events.isEmpty()) {
                        item {
                            NexaEmptyState(
                                icon = Icons.Filled.CalendarMonth,
                                title = stringResource(R.string.community_events_empty),
                                body = stringResource(R.string.community_tab_events)
                            )
                        }
                    } else {
                        items(current.events, key = { it.id }) { event ->
                            NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.padding(start = NexaSpacing.sm)) {
                                        Text(text = event.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${event.location} · ${TimeUtils.relativeFromNow(event.startsAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${event.attendingCount} سيحضرون",
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (current.isJoinedLocally) {
                                        TextButton(onClick = {
                                            viewModel.setEventAttendance(event.id,!event.attendingByMe)
                                        }) {
                                            Text(if (event.attendingByMe) "إلغاء الحضور" else "سأحضر")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    items(members, key = { it.userId }) { member ->
                        NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexaAvatar(displayName = member.displayName, avatarUri = member.avatarUri, size = 42.dp)
                                Column(modifier = Modifier.padding(start = NexaSpacing.md)) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("@${member.username}", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (member.role == com.nexa.social.domain.model.CommunityRole.OWNER) {
                                        Text(stringResource(R.string.world_owner), style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        Column(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
                            Text(text = stringResource(R.string.community_rules), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(NexaSpacing.sm))
                            current.rules.forEach { rule ->
                                Row(
                                    modifier = Modifier.padding(vertical = NexaSpacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tag,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = NexaSpacing.sm),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(text = rule, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedPostId?.let { postId ->
        ModalBottomSheet(onDismissRequest = {
            viewModel.closeComments()
            commentText = ""
            replyingTo = null
        }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
            ) {
                Text("تعليقات المنشور", style = MaterialTheme.typography.titleLarge)
                if (commentsBusy && selectedComments.isEmpty()) {
                    Text("جارٍ تحميل التعليقات...")
                }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                ) {
                    items(selectedComments, key = { it.id }) { comment ->
                        NexaCard {
                            Column(modifier = Modifier.padding(
                                start = if (comment.parentId != null) 18.dp else 0.dp
                            )) {
                                Text(comment.author.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(comment.body, style = MaterialTheme.typography.bodyMedium)
                                Row {
                                    if (current.isJoinedLocally) TextButton(onClick = {
                                        replyingTo = comment.id
                                    }) { Text("رد") }
                                    if (comment.mine || canManage) TextButton(onClick = {
                                        viewModel.deleteComment(comment.id)
                                    }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
                replyingTo?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("الرد على تعليق", modifier = Modifier.weight(1f))
                        TextButton(onClick = { replyingTo = null }) { Text("إلغاء الرد") }
                    }
                }
                if (current.isJoinedLocally) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it.take(3000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("اكتب تعليقًا...") },
                        maxLines = 4
                    )
                    NexaPrimaryButton(
                        text = if (commentsBusy) "جارٍ الإرسال..." else "نشر التعليق",
                        enabled = !commentsBusy && commentText.isNotBlank(),
                        onClick = {
                            val submitted = commentText
                            viewModel.submitComment(submitted, replyingTo) { ok ->
                                if (ok) { commentText = ""; replyingTo = null }
                            }
                        }
                    )
                }
                Spacer(Modifier.height(NexaSpacing.xxl))
            }
        }
    }

    reportPostId?.let { postId ->
        AlertDialog(
            onDismissRequest = { reportPostId = null },
            title = { Text("الإبلاغ عن منشور") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it.take(500) },
                    label = { Text("سبب البلاغ") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.reportPost(postId, reportReason)
                    reportPostId = null
                    reportReason = ""
                }, enabled = reportReason.trim().length >= 3) { Text("إرسال البلاغ") }
            },
            dismissButton = { TextButton(onClick = { reportPostId = null }) { Text("إلغاء") } }
        )
    }

    deletePostId?.let { postId ->
        AlertDialog(
            onDismissRequest = { deletePostId = null },
            title = { Text("حذف المنشور؟") },
            text = { Text("لن يمكن استعادة المنشور بعد الحذف") },
            confirmButton = {
                TextButton(onClick = { viewModel.deletePost(postId); deletePostId = null }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deletePostId = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun CommunityComposer(allowImages: Boolean, publishing: Boolean, onPublish: (String, String?, () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    val pickImage = rememberImagePicker { uri -> imageUri = uri?.toString() }

    NexaCard(modifier = Modifier.padding(horizontal = NexaSpacing.lg)) {
        NexaAvatar(displayName = "N", avatarUri = null, size = 34.dp)
        Spacer(Modifier.height(NexaSpacing.sm))
        NexaTextField(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.create_hint),
            singleLine = false,
            imeAction = androidx.compose.ui.text.input.ImeAction.Default
        )
        if (imageUri != null) {
            Spacer(Modifier.height(NexaSpacing.sm))
            NexaCover(seed = imageUri.hashCode().toLong(), coverUri = imageUri, height = 140.dp)
        }
        Spacer(Modifier.height(NexaSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
            if (allowImages) NexaSecondaryButton(
                text = stringResource(R.string.create_add_image),
                onClick = pickImage,
                enabled = !publishing,
                modifier = Modifier.weight(1f)
            )
            NexaPrimaryButton(
                text = stringResource(R.string.create_publish),
                enabled = text.isNotBlank() && !publishing,
                onClick = {
                    onPublish(text, imageUri) { text = ""; imageUri = null }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
