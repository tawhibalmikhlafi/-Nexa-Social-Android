package com.nexa.social.feature.labs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nexa.social.R
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

@Composable
fun LabsScreen(
    onBack: () -> Unit,
    onPulse: () -> Unit,
    onGatherings: () -> Unit,
    onCapsules: () -> Unit,
    onStudio: () -> Unit,
    onWellbeing: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.labs_title), onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = NexaSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LabsHero(
                    tool = LabsTool.Hub,
                    title = stringResource(R.string.labs_badge),
                    description = stringResource(R.string.labs_subtitle)
                )
            }
            item { LabsFeatureCard(LabsTool.Pulse, onPulse, emphasized = true) }
            item { LabsFeatureCard(LabsTool.Gatherings, onGatherings) }
            item { LabsFeatureCard(LabsTool.Capsules, onCapsules) }
            item { LabsFeatureCard(LabsTool.Studio, onStudio) }
            item { LabsFeatureCard(LabsTool.Wellbeing, onWellbeing) }
        }
    }
}

@Composable
private fun LabsFeatureCard(tool: LabsTool, onClick: () -> Unit, emphasized: Boolean = false) {
    NexaCard(onClick = onClick, emphasized = emphasized) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LabsToolIcon(tool)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(stringResource(tool.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(tool.summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
