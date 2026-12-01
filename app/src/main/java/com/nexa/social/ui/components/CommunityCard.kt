package com.nexa.social.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.nexa.social.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexa.social.domain.model.Community
import com.nexa.social.ui.theme.NexaRadius
import com.nexa.social.ui.theme.NexaSpacing

/** Visual world card: gradient cover, name, short description, sample member count and join action. */
@Composable
fun CommunityCard(
    community: Community,
    onOpen: () -> Unit,
    onToggleJoin: () -> Unit,
    memberCountLabel: String,
    joinLabel: String,
    leaveLabel: String,
    openLabel: String,
    modifier: Modifier = Modifier
) {
    NexaCard(modifier = modifier, padding = 0) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(topStart = NexaRadius.card, topEnd = NexaRadius.card))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(community.coverColorSeed), MaterialTheme.colorScheme.secondary)
                        )
                    )
            ) {
                if (!community.coverUri.isNullOrBlank()) {
                    AsyncImage(
                        model = community.coverUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(120.dp)
                    )
                }
                if (community.isNew) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(NexaSpacing.sm)
                            .clip(MaterialTheme.shapes.small)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = NexaSpacing.sm, vertical = NexaSpacing.xs)
                    ) {
                        Text(
                            text = stringResource(R.string.worlds_new_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(NexaSpacing.lg)) {
                Text(
                    text = community.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(NexaSpacing.xs))
                Text(
                    text = community.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(NexaSpacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                    Text(
                        text = memberCountLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                        if (!community.createdByMe) {
                            NexaSecondaryButton(
                                text = if (community.isJoinedLocally) leaveLabel
                                    else if (community.privacy == com.nexa.social.domain.model.WorldPrivacy.PRIVATE) "طلب انضمام"
                                    else joinLabel,
                                onClick = onToggleJoin,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        NexaPrimaryButton(
                            text = openLabel,
                            onClick = onOpen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
