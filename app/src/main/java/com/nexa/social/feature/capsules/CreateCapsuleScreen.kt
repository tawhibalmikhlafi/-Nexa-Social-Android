package com.nexa.social.feature.capsules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.feature.labs.LabsHero
import com.nexa.social.feature.labs.LabsTool
import com.nexa.social.feature.labs.chooseLabsDate
import com.nexa.social.ui.components.AccountRequiredBanner
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaChoiceChip
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun CreateCapsuleScreen(
    onBack: () -> Unit,
    onCreated: () -> Unit,
    viewModel: CreateCapsuleViewModel = viewModel(factory = CreateCapsuleViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableIntStateOf(30) }
    val error = failureMessage(state.failure)
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    var unlockAt by rememberSaveable {
        mutableLongStateOf(ZonedDateTime.now(zone).plusDays(30).toInstant().toEpochMilli())
    }
    val future = unlockAt > System.currentTimeMillis()

    LaunchedEffect(state.created) {
        if (state.created) onCreated()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.capsule_create_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            LabsHero(
                LabsTool.Capsules,
                stringResource(R.string.capsules_create),
                stringResource(R.string.capsules_form_summary)
            )
            NexaTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = stringResource(R.string.capsule_field_title)
            )
            NexaTextField(
                value = message,
                onValueChange = { message = it },
                label = stringResource(R.string.capsule_field_message),
                singleLine = false,
                imeAction = ImeAction.Default
            )
            Text(
                text = stringResource(R.string.capsule_unlock_after),
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                items(viewModel.dayChoices) { choice ->
                    NexaChoiceChip(
                        label = if (choice >= 365) {
                            stringResource(R.string.capsule_one_year)
                        } else {
                            stringResource(R.string.capsule_days, choice)
                        },
                        selected = days == choice,
                        onClick = {
                            days = choice
                            unlockAt = ZonedDateTime.now(zone).plusDays(choice.toLong()).toInstant().toEpochMilli()
                        }
                    )
                }
            }
            NexaSecondaryButton(
                text = stringResource(R.string.labs_pick_date),
                onClick = {
                    chooseLabsDate(context, unlockAt, LocalDate.now(zone).plusDays(1)) { date ->
                        days = 0
                        unlockAt = date.atStartOfDay(zone).toInstant().toEpochMilli()
                    }
                }
            )
            Text(
                text = stringResource(R.string.capsule_unlock_on, TimeUtils.fullDateTime(unlockAt)),
                style = MaterialTheme.typography.bodyMedium
            )
            if (!future) {
                AccountRequiredBanner(text = stringResource(R.string.labs_future_date))
            }
            if (error != null) {
                AccountRequiredBanner(text = error)
            }
            LocalDataBanner(text = stringResource(R.string.capsules_encrypted_note))
            NexaPrimaryButton(
                text = stringResource(R.string.capsule_create_action),
                loading = state.saving,
                enabled = future && title.trim().length >= 3 && message.trim().length >= 3,
                onClick = { viewModel.create(title, message, unlockAt) }
            )
            Spacer(Modifier.height(NexaSpacing.xxxl))
        }
    }
}
