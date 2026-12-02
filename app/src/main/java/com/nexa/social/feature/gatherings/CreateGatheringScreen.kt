package com.nexa.social.feature.gatherings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.feature.labs.LabsHero
import com.nexa.social.feature.labs.LabsTool
import com.nexa.social.feature.labs.chooseLabsDate
import com.nexa.social.feature.labs.chooseLabsTime
import com.nexa.social.ui.components.AccountRequiredBanner
import com.nexa.social.ui.components.NexaChoiceChip
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun CreateGatheringScreen(
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
    viewModel: CreateGatheringViewModel = viewModel(factory = CreateGatheringViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var virtual by rememberSaveable { mutableStateOf(false) }
    var capacityText by rememberSaveable { mutableStateOf("") }
    var tagsText by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    var startsAt by rememberSaveable {
        mutableLongStateOf(LocalDate.now(zone).plusDays(1).atTime(20, 0).atZone(zone).toInstant().toEpochMilli())
    }
    var duration by rememberSaveable { mutableIntStateOf(90) }
    val selectedTime = Instant.ofEpochMilli(startsAt).atZone(zone)
    val future = startsAt > System.currentTimeMillis()
    val error = failureMessage(state.failure)

    LaunchedEffect(state.createdId) {
        state.createdId?.let(onCreated)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.create_gathering_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            LabsHero(
                LabsTool.Gatherings,
                stringResource(R.string.create_gathering_title),
                stringResource(R.string.gatherings_form_summary)
            )
            NexaTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = stringResource(R.string.gathering_field_title)
            )
            NexaTextField(
                value = description,
                onValueChange = { description = it.take(3000) },
                label = stringResource(R.string.gathering_field_description),
                singleLine = false,
                imeAction = ImeAction.Default
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gathering_virtual_label),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.gathering_virtual_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = virtual, onCheckedChange = { virtual = it })
            }
            NexaTextField(
                value = location,
                onValueChange = { location = it },
                label = if (virtual) {
                    stringResource(R.string.gathering_field_virtual_location)
                } else {
                    stringResource(R.string.gathering_field_location)
                }
            )
            NexaTextField(
                value = capacityText,
                onValueChange = { input ->
                    capacityText = input.mapNotNull { it.digitToIntOrNull() }.joinToString("").take(9)
                },
                label = stringResource(R.string.gathering_field_capacity),
                keyboardType = KeyboardType.Number
            )
            NexaTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = stringResource(R.string.gathering_field_tags)
            )

            Text(
                text = stringResource(R.string.gathering_when),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = TimeUtils.fullDateTime(startsAt),
                style = MaterialTheme.typography.titleMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                NexaSecondaryButton(
                    text = stringResource(R.string.labs_pick_date),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        chooseLabsDate(context, startsAt, LocalDate.now(zone)) { date ->
                            val time = Instant.ofEpochMilli(startsAt).atZone(zone).toLocalTime()
                            startsAt = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
                        }
                    }
                )
                NexaSecondaryButton(
                    text = stringResource(R.string.labs_pick_time),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        chooseLabsTime(context, selectedTime.toLocalTime()) { time: LocalTime ->
                            val date = Instant.ofEpochMilli(startsAt).atZone(zone).toLocalDate()
                            startsAt = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
                        }
                    }
                )
            }
            if (!future) AccountRequiredBanner(text = stringResource(R.string.labs_future_date))

            Text(stringResource(R.string.gathering_duration), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                items(listOf(30, 60, 90, 120)) { choice ->
                    NexaChoiceChip(
                        label = stringResource(R.string.wellbeing_minutes, choice),
                        selected = duration == choice,
                        onClick = { duration = choice }
                    )
                }
            }

            if (error != null) {
                AccountRequiredBanner(text = error)
            }

            NexaPrimaryButton(
                text = stringResource(R.string.gathering_create_action),
                loading = state.saving,
                enabled = future && title.trim().length >= 3,
                onClick = {
                    viewModel.create(
                        title = title,
                        description = description,
                        location = location,
                        isVirtual = virtual,
                        startsAt = startsAt,
                        durationMinutes = duration,
                        capacity = capacityText.toIntOrNull() ?: 0,
                        tags = tagsText.split(',', '،', '#')
                    )
                }
            )
            Spacer(Modifier.height(NexaSpacing.xxxl))
        }
    }
}
