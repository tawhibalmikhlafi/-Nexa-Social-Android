package com.nexa.social.feature.pulse

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEngagementBubble
import com.nexa.social.ui.components.NexaEngagementColors
import com.nexa.social.ui.components.NexaEngagementHeader
import com.nexa.social.ui.components.NexaEngagementQuickReplies
import com.nexa.social.ui.components.NexaEngagementReactionButton
import com.nexa.social.ui.components.NexaEngagementSortChips

/** Scrollable, accessible discussion sheet. Drafts stay in SaveableStateHolder across dismissals. */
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
    LaunchedEffect(entry.id) { viewModel.loadComments(entry.id) }
    val comments = if (state.entryId == entry.id) state.comments else emptyList()
    val threaded = remember(comments, popularFirst) { threadPulseComments(comments, popularFirst) }
    val replyParent = comments.firstOrNull { it.id == replyToId }
    val loading = state.entryId != entry.id || state.loading
    val posting = state.entryId == entry.id && state.submitting

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexaEngagementColors.Deep,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.91f).imePadding(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            NexaEngagementHeader(
                title = stringResource(R.string.pulse_labs_discussion_title),
                detail = stringResource(R.string.pulse_labs_discussion_summary),
                count = if (loading) null else comments.size,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            NexaEngagementSortChips(
                labels = listOf(stringResource(R.string.pulse_labs_latest_entries), stringResource(R.string.pulse_labs_discussion_popular)),
                selectedIndex = if (popularFirst) 1 else 0,
                onSelect = { popularFirst = it == 1 },
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.pulse_labs_community_replies),
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge
                )
                TextButton(
                    enabled = !loading && !posting,
                    onClick = { viewModel.loadComments(entry.id) }
                ) { Text(stringResource(R.string.pulse_labs_discussion_refresh), color = NexaEngagementColors.Aurora) }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item(key = "pulse_entry_header") {
                    NexaEngagementBubble(modifier = Modifier.padding(horizontal = 14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                entry.displayName,
                                modifier = Modifier.weight(1f),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { onOpenProfile(entry.userId) }) {
                                Text(stringResource(R.string.pulse_labs_discussion_profile), color = NexaEngagementColors.Aurora)
                            }
                        }
                        Text(stringResource(R.string.pulse_labs_discussion_entry_meta, entry.username, entry.reactions),
                            color = Color(0xFFE4D5FF),
                            style = MaterialTheme.typography.labelMedium)
                        if (entry.body.isNotBlank()) Text(entry.body,
                            style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        entry.worldName?.let { world ->
                            TextButton(onClick = {
                                entry.worldId?.let(onOpenWorld)
                            }, enabled = entry.worldId != null) {
                                Text(stringResource(R.string.pulse_labs_entry_world, world), color = NexaEngagementColors.Aurora)
                            }
                        }
                        entry.imageUrl?.let {
                            AsyncImage(
                                model = it,
                                contentDescription = stringResource(R.string.pulse_labs_entry_image),
                                modifier = Modifier.fillMaxWidth().height(170.dp)
                                    .clip(RoundedCornerShape(15.dp))
                            )
                        }
                        entry.videoUrl?.let { PulseVideoPreview(it, height = 190.dp) }
                        val shareTitle = stringResource(R.string.pulse_labs_discussion_share)
                        val attribution = stringResource(R.string.pulse_labs_discussion_share_by, entry.displayName)
                        TextButton(onClick = {
                            val summary = if (entry.body.isBlank()) attribution else "$attribution\n${entry.body}"
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }, shareTitle))
                        }) {
                            Text(shareTitle, color = NexaEngagementColors.Aurora)
                        }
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
                        Text(
                            if (state.message != null) state.message else
                                stringResource(R.string.pulse_labs_discussion_first_comment),
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { viewModel.loadComments(entry.id) }) {
                            Text(stringResource(R.string.pulse_labs_discussion_refresh), color = NexaEngagementColors.Aurora)
                        }
                    }
                }
                items(threaded, key = { "pulse_comment_" + it.comment.id }) { item ->
                    val comment = item.comment
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(
                                start = (14 + item.depth.coerceAtMost(3) * 10).dp,
                                end = 14.dp
                            ),
                        verticalAlignment = Alignment.Top
                    ) {
                        NexaAvatar(comment.displayName, null, size = if (item.depth > 0) 32.dp else 38.dp)
                        Spacer(Modifier.size(7.dp))
                        NexaEngagementBubble(
                            modifier = Modifier.weight(1f),
                            isReply = item.depth > 0
                        ) {
                            if (item.depth > 0) Text(
                                stringResource(R.string.pulse_labs_discussion_reply_to, item.replyTo ?: stringResource(R.string.pulse_labs_discussion_previous_comment)),
                                color = NexaEngagementColors.Aurora,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                comment.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "@" + comment.username + " · " + comment.createdAt.take(10),
                                color = Color(0xFFE0D3FF),
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (comment.body.isNotBlank()) Text(
                                comment.body,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            comment.imageUrl?.let {
                                AsyncImage(
                                    model = it,
                                    contentDescription = stringResource(R.string.pulse_labs_discussion_comment_photo),
                                    modifier = Modifier.fillMaxWidth().height(150.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            comment.videoUrl?.let { PulseVideoPreview(it, height = 155.dp) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                NexaEngagementReactionButton(
                                    count = comment.reactionCount,
                                    myReaction = comment.myReaction,
                                    onReact = { emoji -> viewModel.reactToComment(comment.id, emoji) },
                                    enabled = comment.id !in state.reactingIds
                                )
                                TextButton(onClick = { replyToId = comment.id }) {
                                    Text(stringResource(R.string.pulse_labs_discussion_reply), color = NexaEngagementColors.Aurora)
                                }
                                if (comment.isMine) {
                                    IconButton(
                                        enabled = comment.id !in state.deletingIds,
                                        onClick = { deleteTarget = comment }
                                    ) {
                                        Icon(Icons.Filled.Delete, stringResource(R.string.pulse_labs_discussion_delete_comment),
                                            tint = Color(0xFFFFABBA))
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.entryId == entry.id && state.hasMore) {
                    item(key = "load_more_comments") {
                        Button(
                            enabled = !state.loadingMore,
                            onClick = { viewModel.loadMoreComments(entry.id) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        ) { Text(if (state.loadingMore) stringResource(R.string.pulse_labs_discussion_loading_comments) else stringResource(R.string.pulse_labs_discussion_more_comments)) }
                    }
                }
            }
            if (state.entryId == entry.id && state.message != null && comments.isNotEmpty()) {
                Text(state.message, color = Color(0xFFFFB2BC),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
            replyToId?.let {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.pulse_labs_discussion_replying_to, replyParent?.displayName ?: stringResource(R.string.pulse_labs_discussion_previous_comment)),
                        color = NexaEngagementColors.Aurora,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { replyToId = null }) { Text(stringResource(R.string.pulse_labs_discussion_cancel_reply)) }
                }
            }
            NexaEngagementQuickReplies(
                modifier = Modifier.padding(horizontal = 16.dp),
                onSelect = { emoji ->
                    if (text.length + emoji.length <= 500)
                        text += if (text.isBlank()) emoji else " " + emoji
                },
                enabled = !posting
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(500) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.pulse_labs_discussion_comment_field), color = Color(0xFFE2D9F2)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp)
                )
                IconButton(
                    onClick = {
                        viewModel.addComment(entry.id, text, imageUri, videoUri, replyToId) { ok ->
                            if (ok) {
                                text = ""; imageUri = null; videoUri = null; replyToId = null
                            }
                        }
                    },
                    enabled = !posting && PulseInputRules.validComment(text, imageUri, videoUri)
                ) {
                    if (posting) CircularProgressIndicator(Modifier.size(22.dp))
                    else Icon(Icons.Filled.Send, stringResource(R.string.pulse_labs_discussion_send), tint = NexaEngagementColors.Aurora)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !posting
                ) { Text(if (imageUri == null) stringResource(R.string.pulse_labs_add_image) else stringResource(R.string.pulse_labs_change_image)) }
                TextButton(
                    onClick = { videoPicker.launch("video/*") },
                    enabled = !posting
                ) { Text(if (videoUri == null) stringResource(R.string.pulse_labs_add_video) else stringResource(R.string.pulse_labs_change_video)) }
                if (imageUri != null || videoUri != null) {
                    TextButton(onClick = { imageUri = null; videoUri = null }, enabled = !posting) {
                        Text(stringResource(R.string.pulse_labs_remove_media), color = Color(0xFFFFB2BC))
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(text.length.toString() + "/500", style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFDCCAFF))
            }
            imageUri?.let {
                AsyncImage(model = it, contentDescription = stringResource(R.string.pulse_labs_discussion_preview),
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                        .padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)))
            }
            videoUri?.let { PulseVideoPreview(it, modifier = Modifier.padding(horizontal = 16.dp), height = 100.dp) }
            if (posting) {
                val progress = state.uploadProgress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    )
                    Text(
                        if (progress >= 1f) stringResource(R.string.pulse_labs_discussion_saving_upload) else
                            stringResource(R.string.pulse_labs_upload_progress, (progress * 100).toInt()),
                        color = Color.White, modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    Text(stringResource(R.string.pulse_labs_discussion_saving), color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp))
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
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
