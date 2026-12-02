package com.nexa.social.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.domain.model.NotificationType
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

private val categories = listOf(
    NotificationType.LIKE to R.string.settings_notif_likes,
    NotificationType.COMMENT to R.string.settings_notif_comments,
    NotificationType.REPLY to R.string.settings_notif_replies,
    NotificationType.FOLLOW to R.string.settings_notif_follows,
    NotificationType.MESSAGE to R.string.settings_notif_messages,
    NotificationType.GROUP_JOIN_REQUEST to R.string.settings_notif_groups,
    NotificationType.STORY_REPLY to R.string.settings_notif_stories,
    NotificationType.MENTION to R.string.settings_notif_mentions,
    NotificationType.COMMUNITY to R.string.notif_type_community,
    NotificationType.SPACE to R.string.notif_type_space,
    NotificationType.SYSTEM to R.string.settings_notif_system,
)

@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val status by viewModel.notificationStatus.collectAsStateWithLifecycle()
    val master by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val preferences by viewModel.notificationCategories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val canEdit = status == NotificationPreferenceStatus.Ready || status == NotificationPreferenceStatus.SaveFailed

    Column(Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.settings_notification_title), onBack = onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm),
        ) {
            when (status) {
                NotificationPreferenceStatus.Loading, NotificationPreferenceStatus.Saving -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(R.string.settings_notif_syncing), style = MaterialTheme.typography.bodySmall)
                }
                NotificationPreferenceStatus.LoadFailed, NotificationPreferenceStatus.SaveFailed -> {
                    val loadFailed = status == NotificationPreferenceStatus.LoadFailed
                    Text(
                        stringResource(if (loadFailed) R.string.settings_notif_load_failed else R.string.settings_notif_save_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = {
                        if (loadFailed) viewModel.retryNotificationSettings() else viewModel.retryNotificationSave()
                    }) { Text(stringResource(R.string.action_retry)) }
                }
                NotificationPreferenceStatus.Ready -> Unit
            }

            SettingsRow(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.settings_notifications_enabled),
                subtitle = stringResource(R.string.settings_notifications_device_summary),
                trailing = { Switch(checked = master, enabled = canEdit, onCheckedChange = viewModel::setNotificationsEnabled) },
            )

            SettingsRow(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.settings_os_notifications),
                subtitle = stringResource(R.string.settings_os_notifications_summary),
                onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        })
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, R.string.settings_notif_os_failed, Toast.LENGTH_LONG).show()
                    } catch (_: SecurityException) {
                        Toast.makeText(context, R.string.settings_notif_os_failed, Toast.LENGTH_LONG).show()
                    }
                },
            )

            if (master) {
                HorizontalDivider()
                categories.forEach { (type, title) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(title), modifier = Modifier.weight(1f))
                        Switch(
                            checked = preferences[type] != false,
                            enabled = canEdit,
                            onCheckedChange = { viewModel.setNotificationCategory(type, it) },
                        )
                    }
                }
            }
        }
    }
}
