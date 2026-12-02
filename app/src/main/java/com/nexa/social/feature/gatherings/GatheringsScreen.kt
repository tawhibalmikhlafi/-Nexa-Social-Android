package com.nexa.social.feature.gatherings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.domain.model.Gathering
import com.nexa.social.feature.labs.LabsHero
import com.nexa.social.feature.labs.LabsTool
import com.nexa.social.feature.labs.rememberLabsTime
import com.nexa.social.ui.components.AccountRequiredBanner
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaChoiceChip
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaInfoBanner
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.rememberNexaRefresh
import com.nexa.social.ui.theme.NexaSpacing

private enum class GatheringFilter(val label: Int, val emptyBody: Int) {
    Upcoming(R.string.gatherings_upcoming, R.string.gatherings_empty_body),
    Mine(R.string.gatherings_mine, R.string.gatherings_empty_mine),
    Past(R.string.gatherings_past, R.string.gatherings_empty_past)
}

@Composable
fun GatheringsScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    viewModel: GatheringsViewModel = viewModel(factory = GatheringsViewModel.Factory)
) {
    val gatherings by viewModel.gatherings.collectAsStateWithLifecycle()
    val userId by viewModel.userId.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val busyId by viewModel.busyId.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(GatheringFilter.Upcoming) }
    val now by rememberLabsTime()
    val refresh = rememberNexaRefresh(viewModel::refresh)
    val filtered = when (filter) {
        GatheringFilter.Upcoming -> gatherings.filter { it.endsAt() > now }
        GatheringFilter.Mine -> gatherings.filter { it.endsAt() > now && it.isAttending(userId) }
        GatheringFilter.Past -> gatherings.filter { it.endsAt() <= now }.asReversed()
    }
    val error = failureMessage(failure)

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(
            title = stringResource(R.string.gatherings_title),
            onBack = onBack,
            actions = {
                if (userId != null) {
                    IconButton(
                        onClick = refresh.refresh,
                        enabled = !refresh.isRefreshing && busyId == null
                    ) {
                        if (refresh.isRefreshing) {
                            CircularProgressIndicator(Modifier.size(NexaSpacing.lg))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                        }
                    }
                    IconButton(onClick = onCreate) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.gatherings_create))
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = NexaSpacing.lg,
                end = NexaSpacing.lg,
                bottom = NexaSpacing.xxxl
            ),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            item {
                LabsHero(
                    LabsTool.Gatherings,
                    stringResource(R.string.gatherings_title),
                    stringResource(R.string.labs_gatherings_summary)
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                    items(GatheringFilter.entries) { choice ->
                        NexaChoiceChip(stringResource(choice.label), filter == choice, onClick = { filter = choice })
                    }
                }
            }
            if (userId == null) {
                item { AccountRequiredBanner(stringResource(R.string.gatherings_guest_error)) }
            }
            if (error != null) item { NexaInfoBanner(error, emphasize = true) }
            if (filtered.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Filled.Groups,
                        title = stringResource(R.string.gatherings_empty_title),
                        body = stringResource(filter.emptyBody)
                    ) {
                        if (filter == GatheringFilter.Upcoming && userId != null) {
                            NexaPrimaryButton(stringResource(R.string.gatherings_create), onClick = onCreate)
                        }
                    }
                }
            }
            items(filtered, key = { it.id }) { gathering ->
                GatheringCard(
                    gathering = gathering,
                    userId = userId,
                    busy = busyId != null,
                    now = now,
                    onOpen = { onOpen(gathering.id) },
                    onRsvp = { viewModel.toggleAttendance(gathering.id) }
                )
            }
            item { NexaInfoBanner(stringResource(R.string.gatherings_local_note)) }
        }
    }
}

@Composable
private fun GatheringCard(
    gathering: Gathering,
    userId: String?,
    busy: Boolean,
    now: Long,
    onOpen: () -> Unit,
    onRsvp: () -> Unit
) {
    val attending = gathering.isAttending(userId)
    val full = gathering.isFull()

    NexaCard(onClick = onOpen) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (gathering.isVirtual) Icons.Filled.Videocam else Icons.Filled.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(NexaSpacing.lg),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(if (gathering.isVirtual) R.string.gatherings_virtual else R.string.gatherings_in_person),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(NexaSpacing.sm))
        Text(gathering.title, style = MaterialTheme.typography.titleMedium)
        Text(
            TimeUtils.dateTime(gathering.startsAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (gathering.description.isNotBlank()) {
            Spacer(Modifier.height(NexaSpacing.xs))
            Text(
                gathering.description,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(NexaSpacing.sm))
        GatheringCapacity(gathering)
        if (gathering.isPast(now) && gathering.endsAt() > now) {
            Text(
                stringResource(R.string.gatherings_live),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!gathering.isPast(now) && userId != null) {
            Spacer(Modifier.height(NexaSpacing.sm))
            NexaSecondaryButton(
                text = when {
                    attending -> stringResource(R.string.gatherings_going)
                    full -> stringResource(R.string.gatherings_full)
                    else -> stringResource(R.string.gatherings_rsvp)
                },
                enabled = !busy && (attending || !full),
                onClick = onRsvp
            )
        }
    }
}

@Composable
internal fun GatheringCapacity(gathering: Gathering) {
    val remaining = gathering.seatsLeft()
    Text(
        text = if (remaining == null) {
            stringResource(R.string.gatherings_attendees, gathering.attendeeIds.size)
        } else {
            stringResource(R.string.gatherings_capacity, gathering.attendeeIds.size, gathering.capacity)
        },
        style = MaterialTheme.typography.labelMedium
    )
    if (remaining != null) {
        Spacer(Modifier.height(NexaSpacing.xs))
        LinearProgressIndicator(
            progress = { (gathering.attendeeIds.size.toFloat() / gathering.capacity).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth()
        )
    }
    Text(
        text = if (remaining == null) stringResource(R.string.gatherings_unlimited)
        else stringResource(R.string.gatherings_seats_left, remaining),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
