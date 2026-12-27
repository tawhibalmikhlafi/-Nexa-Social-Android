package com.nexa.social.feature.pulse

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEngagementQuickReplies
import com.nexa.social.ui.components.NexaEngagementReactionButton
import com.nexa.social.ui.components.NexaEngagementSortChips

/** Theme-aware, scrollable discussion sheet with real comment avatars and profile links. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PulseDiscussionSheet(
    entry: DailyPulseEntry,
    state: PulseViewModel.CommentsState,
    viewModel: PulseViewModel,
    onDismiss: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenWorld: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = pulseColors()
    var text by rememberSaveable(entry.id) { mutableStateOf("") }
    var replyToId by rememberSaveable(entry.id) { mutableStateOf<String?>(null) }
    var imageUri by rememberSaveable(entry.id) { mutableStateOf<String?>(null) }
    var videoUri by rememberSaveable(entry.id) { mutableStateOf<String?>(null) }
    var popularFirst by rememberSaveable(entry.id) { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PulseComment?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) { imageUri = it.toString(); videoUri = null }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) { videoUri = it.toString(); imageUri = null }
    }

    // Avoid redundant network reloads on configuration change when comments are already loaded.
    LaunchedEffect(entry.id) {
        if (state.entryId != entry.id || (state.comments.isEmpty() && !state.loading)) {
            viewModel.loadComments(entry.id)
        }
    }

    val comments = if (state.entryId == entry.id) state.comments else emptyList()
    val threaded = remember(comments, popularFirst) { threadPulseComments(comments, popularFirst) }
    val replyParent = comments.firstOrNull { it.id == replyToId }
    val loading = state.entryId != entry.id || state.loading
    val posting = state.entryId == entry.id && state.submitting

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.91f)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pulse_labs_discussion_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.pulse_labs_discussion_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceMuted
                    )
                }
                if (!loading) {
                    PulseStatusPill(comments.size.toString(), colors.primary)
                }
                IconButton(
                    enabled = !loading && !posting,
                    onClick = { viewModel.loadComments(entry.id) }
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.pulse_labs_discussion_refresh),
                        tint = colors.primary
                    )
                }
            }

            NexaEngagementSortChips(
                labels = listOf(
                    stringResource(R.string.pulse_labs_latest_entries),
                    stringResource(R.string.pulse_labs_discussion_popular)
                ),
                selectedIndex = if (popularFirst) 1 else 0,
                onSelect = { popularFirst = it == 1 },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "pulse_entry_header") {
                    PulseHeroCard(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        accent = colors.primary,
                        padding = 14
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NexaAvatar(
                                displayName = entry.displayName,
                                avatarUri = entry.avatarUrl,
                                size = 42.dp,
                                modifier = Modifier.clickable { onOpenProfile(entry.userId) }
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenProfile(entry.userId) }
                            ) {
                                Text(
                                    text = entry.displayName,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = stringResource(
                                        R.string.pulse_labs_discussion_entry_meta,
                                        entry.username,
                                        entry.reactions
                                    ),
                                    color = colors.onSurfaceMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            val shareTitle = stringResource(R.string.pulse_labs_discussion_share)
                            val attribution = stringResource(R.string.pulse_labs_discussion_share_by, entry.displayName)
                            IconButton(onClick = {
                                val summary = if (entry.body.isBlank()) attribution else "$attribution\n${entry.body}"
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, summary)
                                        },
                                        shareTitle
                                    )
                                )
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = shareTitle, tint = colors.primary)
                            }
                        }
                        if (entry.body.isNotBlank()) {
                            Text(
                                text = entry.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface
                            )
                        }
                        entry.worldName?.let { world ->
                            TextButton(
                                onClick = { entry.worldId?.let(onOpenWorld) },
                                enabled = entry.worldId != null
                            ) {
                                Text(stringResource(R.string.pulse_labs_entry_world, world))
                            }
                        }
                        entry.imageUrl?.let {
                            AsyncImage(
                                model = it,
                                contentDescription = stringResource(R.string.pulse_labs_entry_image),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        entry.videoUrl?.let { PulseVideoPreview(it, height = 190.dp) }
                    }
                }

                if (loading && comments.isEmpty()) {
                    item(key = "loading_comments") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (comments.isEmpty()) {
                    item(key = "empty_comments") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.message ?: stringResource(R.string.pulse_labs_discussion_first_comment),
                                color = colors.onSurfaceMuted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = { viewModel.loadComments(entry.id) }) {
                                Text(stringResource(R.string.pulse_labs_discussion_refresh))
                            }
                        }
                    }
                }

                items(threaded, key = { "pulse_comment_${it.comment.id}" }) { item ->
                    val comment = item.comment
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = (16 + item.depth.coerceAtMost(3) * 14).dp,
                                end = 16.dp
                            ),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexaAvatar(
                            displayName = comment.displayName,
                            avatarUri = comment.avatarUrl,
                            size = if (item.depth > 0) 32.dp else 38.dp,
                            modifier = Modifier.clickable { onOpenProfile(comment.userId) }
                        )
                        PulseSurfaceCard(
                            modifier = Modifier.weight(1f),
                            accent = if (item.depth > 0) colors.primary.copy(alpha = 0.25f) else null,
                            padding = 12
                        ) {
                            if (item.depth > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.pulse_labs_discussion_reply_to,
                                        item.replyTo ?: stringResource(R.string.pulse_labs_discussion_previous_comment)
                                    ),
                                    color = colors.primary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(modifier = Modifier.clickable { onOpenProfile(comment.userId) }) {
                                Text(
                                    text = comment.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "@${comment.username} · ${comment.createdAt.take(10)}",
                                    color = colors.onSurfaceMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (comment.body.isNotBlank()) {
                                Text(
                                    text = comment.body,
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            comment.imageUrl?.let {
                                AsyncImage(
                                    model = it,
                                    contentDescription = stringResource(R.string.pulse_labs_discussion_comment_photo),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            comment.videoUrl?.let { PulseVideoPreview(it, height = 155.dp) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NexaEngagementReactionButton(
                                    count = comment.reactionCount,
                                    myReaction = comment.myReaction,
                                    onReact = { emoji -> viewModel.reactToComment(comment.id, emoji) },
                                    enabled = comment.id !in state.reactingIds
                                )
                                TextButton(onClick = { replyToId = comment.id }) {
                                    Text(stringResource(R.string.pulse_labs_discussion_reply))
                                }
                                if (comment.isMine) {
                                    IconButton(
                                        enabled = comment.id !in state.deletingIds,
                                        onClick = { deleteTarget = comment }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.pulse_labs_discussion_delete_comment),
                                            tint = colors.danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.entryId == entry.id && state.hasMore) {
                    item(key = "load_more_comments") {
                        PulsePrimaryButton(
                            enabled = !state.loadingMore,
                            onClick = { viewModel.loadMoreComments(entry.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                if (state.loadingMore) stringResource(R.string.pulse_labs_discussion_loading_comments)
                                else stringResource(R.string.pulse_labs_discussion_more_comments)
                            )
                        }
                    }
                }
            }

            if (state.entryId == entry.id && state.message != null && comments.isNotEmpty()) {
                Text(
                    text = state.message,
                    color = colors.danger,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            replyToId?.let {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.pulse_labs_discussion_replying_to,
                            replyParent?.displayName ?: stringResource(R.string.pulse_labs_discussion_previous_comment)
                        ),
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { replyToId = null }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.pulse_labs_discussion_cancel_reply),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            NexaEngagementQuickReplies(
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { emoji ->
                    if (text.length + emoji.length <= 500) {
                        text += if (text.isBlank()) emoji else " $emoji"
                    }
                },
                enabled = !posting
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(500) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.pulse_labs_discussion_comment_field)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp)
                )
                IconButton(
                    onClick = {
                        viewModel.addComment(entry.id, text, imageUri, videoUri, replyToId) { ok ->
                            if (ok) {
                                text = ""
                                imageUri = null
                                videoUri = null
                                replyToId = null
                            }
                        }
                    },
                    enabled = !posting && PulseInputRules.validComment(text, imageUri, videoUri)
                ) {
                    if (posting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(
                        Icons.Rounded.Send,
                        contentDescription = stringResource(R.string.pulse_labs_discussion_send),
                        tint = colors.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { imagePicker.launch("image/*") }, enabled = !posting) {
                    Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = stringResource(
                            if (imageUri == null) R.string.pulse_labs_add_image else R.string.pulse_labs_change_image
                        ),
                        tint = colors.primary
                    )
                }
                IconButton(onClick = { videoPicker.launch("video/*") }, enabled = !posting) {
                    Icon(
                        Icons.Rounded.VideoLibrary,
                        contentDescription = stringResource(
                            if (videoUri == null) R.string.pulse_labs_add_video else R.string.pulse_labs_change_video
                        ),
                        tint = colors.secondary
                    )
                }
                if (imageUri != null || videoUri != null) {
                    TextButton(onClick = { imageUri = null; videoUri = null }, enabled = !posting) {
                        Text(stringResource(R.string.pulse_labs_remove_media), color = colors.danger)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${text.length}/500",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceMuted,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            imageUri?.let {
                AsyncImage(
                    model = it,
                    contentDescription = stringResource(R.string.pulse_labs_discussion_preview),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            videoUri?.let {
                PulseVideoPreview(it, modifier = Modifier.padding(horizontal = 16.dp), height = 100.dp)
            }
            if (posting) {
                val progress = state.uploadProgress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                    Text(
                        text = if (progress >= 1f) stringResource(R.string.pulse_labs_discussion_saving_upload)
                        else stringResource(R.string.pulse_labs_upload_progress, (progress * 100).toInt()),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.pulse_labs_discussion_saving),
                        color = colors.onSurfaceMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.pulse_labs_discussion_delete_title)) },
            text = { Text(stringResource(R.string.pulse_labs_discussion_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteComment(target.id)
                    deleteTarget = null
                }) {
                    Text(stringResource(R.string.action_delete), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
