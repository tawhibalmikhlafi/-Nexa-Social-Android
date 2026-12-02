package com.nexa.social.feature.wellbeing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.domain.model.WellbeingPlan
import com.nexa.social.feature.labs.LabsHero
import com.nexa.social.feature.labs.LabsTool
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaChoiceChip
import com.nexa.social.ui.components.NexaInfoBanner
import com.nexa.social.ui.components.NexaPrimaryButton
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun WellbeingScreen(
    onBack: () -> Unit,
    viewModel: WellbeingViewModel = viewModel(factory = WellbeingViewModel.Factory)
) {
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val accountId by viewModel.accountId.collectAsStateWithLifecycle()
    val weeklyPosts by viewModel.weeklyPosts.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    var intentionDraft by rememberSaveable(accountId) { mutableStateOf<String?>(null) }
    var editHours by rememberSaveable(accountId) { mutableStateOf(false) }
    val intention = intentionDraft ?: plan.dailyIntention
    val savedMessage = stringResource(R.string.wellbeing_saved)

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.wellbeing_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.md)
        ) {
            LabsHero(
                LabsTool.Wellbeing,
                stringResource(R.string.wellbeing_title),
                stringResource(R.string.wellbeing_subtitle)
            )

            NexaCard {
                NexaTextField(
                    value = intention,
                    onValueChange = { intentionDraft = it.take(500) },
                    label = stringResource(R.string.wellbeing_intention_label),
                    placeholder = stringResource(R.string.wellbeing_intention_hint),
                    imeAction = ImeAction.Done
                )
                Spacer(Modifier.height(NexaSpacing.sm))
                NexaPrimaryButton(
                    text = stringResource(R.string.wellbeing_save),
                    enabled = intention.trim() != plan.dailyIntention,
                    onClick = {
                        viewModel.saveIntention(intention) {
                            scope.launch { snackbarHost?.showSnackbar(savedMessage) }
                        }
                    }
                )
            }

            NexaCard {
                WellbeingToggle(
                    icon = Icons.Filled.SelfImprovement,
                    title = stringResource(R.string.wellbeing_focus),
                    description = stringResource(R.string.wellbeing_focus_desc),
                    checked = plan.focusMode,
                    onCheckedChange = viewModel::setFocusMode
                )
            }
            NexaCard {
                WellbeingToggle(
                    icon = Icons.Filled.DarkMode,
                    title = stringResource(R.string.wellbeing_quiet),
                    description = stringResource(R.string.wellbeing_quiet_behavior),
                    checked = plan.quietHoursEnabled,
                    onCheckedChange = viewModel::setQuietHours
                )
                Spacer(Modifier.height(NexaSpacing.sm))
                Text(
                    text = stringResource(
                        R.string.wellbeing_quiet_desc,
                        hourLabel(plan.quietStartHour),
                        hourLabel(plan.quietEndHour)
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(NexaSpacing.sm))
                NexaSecondaryButton(stringResource(R.string.wellbeing_edit_quiet), onClick = { editHours = true })
            }
            NexaCard {
                WellbeingToggle(
                    icon = Icons.Filled.NotificationsActive,
                    title = stringResource(R.string.wellbeing_reminders),
                    description = stringResource(R.string.wellbeing_reminders_desc),
                    checked = plan.mindfulReminders,
                    onCheckedChange = viewModel::setMindfulReminders
                )
            }
            NexaCard {
                WellbeingToggle(
                    icon = Icons.Filled.AutoAwesome,
                    title = stringResource(R.string.wellbeing_reflection),
                    description = stringResource(R.string.wellbeing_reflection_desc),
                    checked = plan.weeklyReflection,
                    onCheckedChange = viewModel::setWeeklyReflection
                )
                if (plan.weeklyReflection) {
                    weeklyPosts?.let { count ->
                        Spacer(Modifier.height(NexaSpacing.sm))
                        Text(
                            stringResource(R.string.wellbeing_recent_posts, count),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            NexaCard {
                Text(
                    text = stringResource(R.string.wellbeing_daily_target, plan.dailyGoalMinutes),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.wellbeing_goal_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)) {
                    items(WellbeingPlan.goalChoices) { minutes ->
                        NexaChoiceChip(
                            label = stringResource(R.string.wellbeing_minutes, minutes),
                            selected = plan.dailyGoalMinutes == minutes,
                            onClick = { viewModel.setGoal(minutes) }
                        )
                    }
                }
            }

            NexaInfoBanner(text = stringResource(R.string.wellbeing_local_note))
            Spacer(Modifier.height(NexaSpacing.xxxl))
        }
    }

    if (editHours) {
        QuietHoursDialog(
            initialStart = plan.quietStartHour,
            initialEnd = plan.quietEndHour,
            onDismiss = { editHours = false },
            onSave = { start, end ->
                viewModel.setQuietSchedule(start, end)
                editHours = false
            }
        )
    }
}

@Composable
private fun QuietHoursDialog(initialStart: Int, initialEnd: Int, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    var start by rememberSaveable { mutableIntStateOf(initialStart) }
    var end by rememberSaveable { mutableIntStateOf(initialEnd) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wellbeing_quiet)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
            ) {
                HourChoices(stringResource(R.string.wellbeing_quiet_start), start) { start = it }
                HourChoices(stringResource(R.string.wellbeing_quiet_end), end) { end = it }
                if (start == end) {
                    Text(stringResource(R.string.wellbeing_quiet_same), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(start, end) }, enabled = start != end) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun HourChoices(title: String, selected: Int, onSelected: (Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 1).coerceAtLeast(0)),
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
    ) {
        items(24) { hour ->
            NexaChoiceChip(hourLabel(hour), selected == hour, { onSelected(hour) })
        }
    }
}

@Composable
private fun WellbeingToggle(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(NexaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(NexaSpacing.lg), tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun hourLabel(hour: Int): String = String.format(Locale.getDefault(), "%02d:00", hour)
