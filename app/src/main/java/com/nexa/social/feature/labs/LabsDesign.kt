package com.nexa.social.feature.labs

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nexa.social.R

internal enum class LabsTool(
    val icon: ImageVector,
    val accent: Color,
    val ink: Color,
    @StringRes val title: Int,
    @StringRes val summary: Int
) {
    Hub(Icons.Filled.AutoAwesome, Color(0xFFC8B6FF), Color(0xFF221C49), R.string.labs_badge, R.string.labs_subtitle),
    Pulse(Icons.Filled.Bolt, Color(0xFFFFA9B8), Color(0xFF481C38), R.string.labs_pulse_title, R.string.labs_pulse_summary),
    Gatherings(Icons.Filled.Groups, Color(0xFF8CEDE5), Color(0xFF103B44), R.string.labs_gatherings_title, R.string.labs_gatherings_summary),
    Capsules(Icons.Filled.Schedule, Color(0xFFD6B9FF), Color(0xFF342456), R.string.labs_capsules_title, R.string.labs_capsules_summary),
    Studio(Icons.Filled.Insights, Color(0xFFFFD797), Color(0xFF47311C), R.string.labs_studio_title, R.string.labs_studio_summary),
    Wellbeing(Icons.Filled.SelfImprovement, Color(0xFFB9F4A8), Color(0xFF203F31), R.string.labs_wellbeing_title, R.string.labs_wellbeing_summary)
}

@Composable
internal fun LabsHero(
    tool: LabsTool,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(28.dp)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tool.ink, Color(0xFF111525))))
            .border(1.dp, tool.accent.copy(alpha = 0.27f), shape)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * if (rtl) 0.14f else 0.86f, size.height * 0.30f)
            val radius = size.minDimension * 0.73f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(tool.accent.copy(alpha = 0.21f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                center = center,
                radius = radius
            )
            listOf(0.43f, 0.65f, 0.87f).forEach { fraction ->
                drawCircle(
                    color = tool.accent.copy(alpha = 0.16f),
                    center = center,
                    radius = radius * fraction,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            val direction = if (rtl) -1f else 1f
            listOf(-0.41f to -0.22f, 0.19f to 0.60f, 0.55f to -0.33f).forEach { (x, y) ->
                val point = center + Offset(radius * x * direction, radius * y)
                drawCircle(tool.accent.copy(alpha = 0.55f), 2.dp.toPx(), point)
            }
        }
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LabsToolIcon(tool)
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = description,
                color = Color(0xFFE2E4F1),
                style = MaterialTheme.typography.bodyMedium
            )
            content()
        }
    }
}

@Composable
internal fun LabsToolIcon(tool: LabsTool) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(tool.ink)
            .border(1.dp, tool.accent.copy(alpha = 0.38f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(tool.icon, contentDescription = null, modifier = Modifier.size(25.dp), tint = tool.accent)
    }
}
