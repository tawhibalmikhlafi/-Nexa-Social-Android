package com.nexa.social.feature.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessageRes
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun SafetyScreen(
    onBack: () -> Unit,
    viewModel: SafetyViewModel = viewModel(factory = SafetyViewModel.Factory)
) {
    val blocked by viewModel.blocked.collectAsStateWithLifecycle()
    val muted by viewModel.muted.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val failure by viewModel.failure.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    val failureText = failure?.let { stringResource(failureMessageRes(it)) }
    LaunchedEffect(failureText) {
        if (failureText != null) {
            snackbar?.showSnackbar(failureText)
            viewModel.clearFailure()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.safety_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            Text(text = stringResource(R.string.safety_blocked_title), style = MaterialTheme.typography.titleMedium)
            if (blocked.isEmpty()) {
                EmptyLine(stringResource(R.string.safety_blocked_empty))
            } else {
                blocked.forEach { user ->
                    ListLine(
                        icon = Icons.Filled.Block,
                        title = user.displayName,
                        subtitle = "@${user.username}",
                        enabled = !busy,
                        onRemove = { viewModel.unblock(user.userId) }
                    )
                }
            }

            Text(text = stringResource(R.string.safety_muted_title), style = MaterialTheme.typography.titleMedium)
            if (muted.isEmpty()) {
                EmptyLine(stringResource(R.string.safety_muted_empty))
            } else {
                muted.forEach { user ->
                    ListLine(
                        icon = Icons.Filled.NotificationsOff,
                        title = user.displayName,
                        subtitle = "@${user.username}",
                        enabled = !busy,
                        onRemove = { viewModel.unmute(user.userId) }
                    )
                }
            }

            Text(text = stringResource(R.string.safety_hidden_title), style = MaterialTheme.typography.titleMedium)
            if (hidden.isEmpty()) {
                EmptyLine(stringResource(R.string.safety_hidden_empty))
            } else {
                hidden.forEach { content ->
                    ListLine(
                        icon = Icons.Filled.VisibilityOff,
                        title = content.kind.name,
                        subtitle = content.contentId,
                        enabled = !busy,
                        onRemove = { viewModel.unhide(content.contentId) }
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.sm))
        }
    }
}

@Composable
private fun ListLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = NexaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = Modifier.weight(1f).padding(start = NexaSpacing.md)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_remove))
        }
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = NexaSpacing.xs)
    )
}
