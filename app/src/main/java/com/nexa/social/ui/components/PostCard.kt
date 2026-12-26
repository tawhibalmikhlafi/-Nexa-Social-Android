package com.nexa.social.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.scale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.AddCircleOutline
import com.nexa.social.feature.post.relativeTimeLabel
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.common.formatCompactCount
import com.nexa.social.domain.model.Audience
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.PostComment
import com.nexa.social.ui.theme.NexaRadius
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun audienceLabel(audience: Audience): String = when (audience) {
    Audience.PUBLIC_LOCAL -> stringResource(R.string.audience_public)
    Audience.FOLLOWERS -> stringResource(R.string.audience_followers)
    Audience.ONLY_ME -> stringResource(R.string.audience_private)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(
    post: Post,
    onLike: () -> Unit,
    onReaction: (String) -> Unit = { onLike() },
    onComment: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onOpenProfile: (String) -> Unit = {},
    onOpenPost: () -> Unit = {},
    modifier: Modifier = Modifier,
    commentPreview: List<PostComment> = emptyList(),
    previewLimit: Int = 2,
    onQuickComment: (() -> Unit)? = null
) {
    var expanded by remember(post.id) { mutableStateOf(false) }
    var textOverflowing by remember(post.id) { mutableStateOf(false) }
    var showOptions by remember(post.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(0.dp)
    val editedLabel = stringResource(R.string.post_edited)
    val authorName = post.author.displayName.trim().takeIf { it.isNotBlank() } ?: post.author.username
    val time = relativeTimeLabel(post.createdAt)
    val meta = buildString {
        append(time)
        if (post.isEdited) {
            append(" · ")
            append(editedLabel)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Column {
            Column(modifier = Modifier.padding(start = NexaSpacing.lg, end = NexaSpacing.lg, top = NexaSpacing.sm, bottom = NexaSpacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = NexaSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onOpenProfile(post.author.id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape)
                                .clearAndSetSemantics { },
                            contentAlignment = Alignment.Center,
                        ) {
                            NexaAvatar(displayName = authorName, avatarUri = post.author.avatarUri, size = 44.dp)
                        }
                        Spacer(Modifier.width(NexaSpacing.sm))
                        Column(Modifier.weight(1f).padding(vertical = NexaSpacing.xxs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = authorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (post.pinned) {
                                    Spacer(Modifier.width(NexaSpacing.xs))
                                    PinnedBadge()
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AudienceBadge(post.audience)
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { showOptions = true }) {
                            Icon(
                                Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.post_menu),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = showOptions, onDismissRequest = { showOptions = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.feed_open_post)) },
                                onClick = { showOptions = false; onOpenPost() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(if (post.savedByMe) R.string.post_unsave else R.string.post_save)) },
                                onClick = { showOptions = false; onSave() },
                            )
                            if (onDelete != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.post_delete), color = colors.error) },
                                    onClick = { showOptions = false; onDelete() },
                                )
                            }
                        }
                    }
                }

                if (!post.title.isNullOrBlank()) {
                    Spacer(Modifier.height(NexaSpacing.sm))
                    Text(
                        text = post.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPost() }
                    )
                }

                if (post.text.isNotBlank()) {
                    Spacer(Modifier.height(NexaSpacing.xs))
                    Text(
                        text = socialAnnotated(post.text, colors.primary),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (expanded) Int.MAX_VALUE else 6,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layout ->
                            if (!expanded) textOverflowing = layout.hasVisualOverflow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPost() }
                    )
                    if (!expanded && textOverflowing) {
                        Text(
                            text = stringResource(R.string.post_see_more),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(NexaRadius.pill))
                                .clickable { expanded = true }
                                .padding(vertical = NexaSpacing.xs)
                        )
                    }
                }
            }

            val images = post.allImages().filter { it.isNotBlank() }
            if (images.isNotEmpty()) {
                PostImageGrid(
                    images = images,
                    onOpenPost = onOpenPost,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Facebook x Instagram engagement summary strip
            if (post.likeCount > 0 || post.commentCount > 0 || post.shareCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (post.likeCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFF3B6B),
                                    border = BorderStroke(1.5.dp, colors.surface),
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = post.myReaction ?: "❤",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                                if (post.likeCount >= 2) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.primary,
                                        border = BorderStroke(1.5.dp, colors.surface),
                                        modifier = Modifier.padding(start = 13.dp).size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("👍", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = formatCompactCount(post.likeCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    val rightStats = buildList {
                        if (post.commentCount > 0) add(stringResource(R.string.post_comments_count, post.commentCount))
                        if (post.shareCount > 0) add(stringResource(R.string.post_shares_count, post.shareCount))
                    }.joinToString(" · ")
                    if (rightStats.isNotEmpty()) {
                        Text(
                            text = rightStats,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.clickable(role = Role.Button) { onComment() }
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = NexaSpacing.lg),
                thickness = 0.6.dp,
                color = colors.outlineVariant.copy(alpha = 0.5f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexaSpacing.sm, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReactionLikeButton(
                    likedByMe = post.likedByMe,
                    myReaction = post.myReaction,
                    onLike = onLike,
                    onReaction = onReaction,
                    withLabel = true,
                    count = 0,
                    modifier = Modifier.weight(1f)
                )
                PostAction(
                    icon = Icons.Filled.ChatBubbleOutline,
                    label = stringResource(R.string.post_comment),
                    contentDescription = stringResource(R.string.post_comment),
                    onClick = onComment,
                    modifier = Modifier.weight(1f)
                )
                PostAction(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.post_share),
                    contentDescription = stringResource(R.string.post_share),
                    onClick = onShare,
                    modifier = Modifier.weight(1f)
                )
                PostAction(
                    icon = if (post.savedByMe) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = stringResource(if (post.savedByMe) R.string.post_unsave else R.string.post_save),
                    onClick = onSave,
                    active = post.savedByMe,
                    modifier = Modifier.weight(0.55f)
                )
            }
            if (commentPreview.isNotEmpty() || post.commentCount > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commentPreview.take(previewLimit.coerceIn(0, 2)).forEach { comment ->
                        val commenterName = comment.author.displayName.ifBlank { comment.author.username }
                        val voiceDurationLabel = "${comment.voiceDurationMs / 60000}:${(comment.voiceDurationMs / 1000 % 60).toString().padStart(2, '0')}"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { onOpenProfile(comment.author.id) }
                            ) {
                                NexaAvatar(
                                    displayName = commenterName,
                                    avatarUri = comment.author.avatarUri,
                                    size = 32.dp
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.surfaceVariant.copy(alpha = 0.62f))
                                        .clickable { onComment() }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = commenterName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable(role = Role.Button) { onOpenProfile(comment.author.id) }
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = comment.text.ifBlank {
                                            if (comment.voicePath != null) stringResource(R.string.comment_voice_preview, voiceDurationLabel)
                                            else stringResource(R.string.comment_image_only)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface.copy(alpha = 0.92f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (comment.likeCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.surface,
                                        shadowElevation = 2.dp,
                                        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = "❤ ${formatCompactCount(comment.likeCount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFF3B6B),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.post_view_all_comments, maxOf(post.commentCount, commentPreview.size)),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(NexaRadius.pill))
                            .clickable(role = Role.Button) { onComment() }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
            onQuickComment?.let { open ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexaSpacing.lg, vertical = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.surfaceVariant.copy(alpha = 0.58f))
                        .clickable(role = Role.Button, onClick = open)
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.post_comment_hint),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(colors.background)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostStats(post: Post) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(NexaSpacing.xs),
    ) {
        if (post.likeCount > 0) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(NexaRadius.pill))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .padding(horizontal = NexaSpacing.sm, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.feed_likes_count, post.likeCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (post.commentCount > 0) {
            Text(
                text = stringResource(R.string.post_comments_count, post.commentCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (post.shareCount > 0) {
            Text(
                text = stringResource(R.string.post_shares_count, post.shareCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PostImageGrid(
    images: List<String>,
    onOpenPost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = images.take(4)
    val more = images.size - shown.size
    val mediaShape = RoundedCornerShape(0.dp)
    val photoDescription = stringResource(R.string.feed_open_media)
    Box(
        modifier.fillMaxWidth()
            .clip(mediaShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onOpenPost)
            .semantics { contentDescription = photoDescription },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            when (shown.size) {
                1 -> PostImage(shown[0], Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                2 -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    shown.forEach { uri -> PostImage(uri, Modifier.weight(1f).aspectRatio(0.91f)) }
                }
                3 -> {
                    PostImage(shown[0], Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        shown.drop(1).forEach { uri -> PostImage(uri, Modifier.weight(1f).aspectRatio(1.26f)) }
                    }
                }
                4 -> shown.chunked(2).forEachIndexed { row, safePair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        safePair.forEachIndexed { column, uri ->
                            Box(Modifier.weight(1f).aspectRatio(1.23f)) {
                                PostImage(uri, Modifier.fillMaxSize())
                                if (row == 1 && column == 1 && more > 0) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(R.string.feed_more_photos, more),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (shown.size > 1) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(NexaSpacing.sm),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
            ) {
                Text(
                    stringResource(R.string.feed_photo_count, images.size),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = NexaSpacing.sm, vertical = NexaSpacing.xs),
                )
            }
        }
    }
}

@Composable
private fun PostImage(uri: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = Uri.parse(uri),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReactionLikeButton(
    likedByMe: Boolean,
    myReaction: String? = null,
    onLike: () -> Unit,
    onReaction: (String) -> Unit,
    withLabel: Boolean,
    count: Int = 0,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    val displayEmoji = myReaction ?: if (likedByMe) "❤️" else null
    val likeLabel = stringResource(R.string.post_like)
    val description = if (displayEmoji == null) likeLabel
        else stringResource(R.string.feed_selected_reaction, displayEmoji)
    val visibleLabel = when {
        !withLabel -> null
        count > 0 -> formatCompactCount(count)
        else -> likeLabel
    }
    Box(modifier = modifier) {
        if (displayEmoji != null) {
            PostAction(
                emoji = displayEmoji,
                active = true,
                label = visibleLabel,
                contentDescription = description,
                onClick = onLike,
                onLongClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            PostAction(
                icon = Icons.Filled.FavoriteBorder,
                label = visibleLabel,
                contentDescription = description,
                onClick = onLike,
                onLongClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (showPicker) {
            ReactionPicker(
                expanded = showPicker,
                selected = myReaction,
                onDismiss = { showPicker = false },
                onSelect = { emoji ->
                    showPicker = false
                    onReaction(emoji)
                }
            )
        }
    }
}

@Composable
private fun PinnedBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(NexaRadius.pill))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(horizontal = NexaSpacing.sm, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = stringResource(R.string.post_pinned),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AudienceBadge(audience: Audience) {
    Box {
        Icon(
            imageVector = when (audience) {
                Audience.PUBLIC_LOCAL -> Icons.Filled.Public
                Audience.FOLLOWERS -> Icons.Filled.People
                Audience.ONLY_ME -> Icons.Filled.Lock
            },
            contentDescription = audienceLabel(audience),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PostAction(
    icon: ImageVector? = null,
    emoji: String? = null,
    contentDescription: String,
    onClick: () -> Unit,
    label: String? = null,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        targetValue = if (active) colors.primary else colors.onSurfaceVariant,
        label = "post_action_tint"
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "post_action_scale"
    )
    val interaction = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = stringResource(R.string.feed_choose_reaction),
            role = Role.Button,
        )
    } else {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    val actionDescription = contentDescription
    Row(
        modifier = modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                this.contentDescription = actionDescription
                if (active) selected = true
            }
            .then(interaction)
            .padding(horizontal = 4.dp, vertical = NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        if (emoji != null) {
            Text(
                emoji,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.scale(scale).clearAndSetSemantics { }
            )
        } else if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp).scale(scale)
            )
        }
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = tint,
                modifier = Modifier.clearAndSetSemantics { },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
