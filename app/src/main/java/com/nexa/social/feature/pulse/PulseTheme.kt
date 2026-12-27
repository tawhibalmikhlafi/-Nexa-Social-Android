package com.nexa.social.feature.pulse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Unified, app-theme-aware tokens for Nexa Pulse.
 * Automatically adapts to Light mode, Dark mode, and the user's selected ThemeConfig accent.
 */
internal data class PulseColorTokens(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val outline: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val gold: Color,
    val pink: Color,
    val success: Color,
    val danger: Color
)

@Composable
internal fun pulseColors(): PulseColorTokens {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return PulseColorTokens(
        isDark = isDark,
        background = scheme.background,
        surface = scheme.surface,
        surfaceMuted = scheme.surfaceVariant,
        outline = scheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
        onSurface = scheme.onSurface,
        onSurfaceMuted = scheme.onSurfaceVariant,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        secondary = scheme.secondary,
        gold = if (isDark) Color(0xFFFFD27C) else Color(0xFF9A6700),
        pink = if (isDark) Color(0xFFFF81D3) else Color(0xFFC2185B),
        success = if (isDark) Color(0xFF6EE7B7) else Color(0xFF0E7A55),
        danger = scheme.error
    )
}

/**
 * Tier 1: Hero card with subtle primary accent wash for top-of-screen focal content.
 */
@Composable
internal fun PulseHeroCard(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    padding: Int = 18,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = pulseColors()
    val shape = RoundedCornerShape(24.dp)
    val startTint = accent.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
    val endTint = colors.surface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(startTint, endTint)))
            .border(1.dp, accent.copy(alpha = if (colors.isDark) 0.48f else 0.35f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/**
 * Tier 2: Calm surface card for feed items, competitions, and lists.
 */
@Composable
internal fun PulseSurfaceCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    padding: Int = 16,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = pulseColors()
    val shape = RoundedCornerShape(20.dp)
    val borderColor = accent?.copy(alpha = if (colors.isDark) 0.45f else 0.35f) ?: colors.outline
    if (onClick != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = if (colors.isDark) 2.dp else 1.dp,
            onClick = onClick
        ) {
            Column(
                modifier = Modifier.padding(padding.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = if (colors.isDark) 2.dp else 1.dp
        ) {
            Column(
                modifier = Modifier.padding(padding.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

/**
 * Tier 3: Lightweight tonal tile for metrics and quick navigation shortcuts.
 */
@Composable
internal fun PulseCompactTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    val colors = pulseColors()
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.heightIn(min = 64.dp),
        shape = shape,
        color = colors.surfaceMuted.copy(alpha = if (colors.isDark) 0.55f else 0.65f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.5f)),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (value != null) colors.onSurfaceMuted else colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Primary Pulse CTA button aligned with the app theme.
 */
@Composable
internal fun PulsePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val colors = pulseColors()
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceMuted,
            disabledContentColor = colors.onSurfaceMuted
        ),
        content = content
    )
}

/**
 * Small semantic label chip used inside challenge and entry cards.
 */
@Composable
internal fun PulseStatusPill(
    label: String,
    color: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Navigational list row with leading vector icon and optional trailing badge count.
 */
@Composable
internal fun PulseNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val colors = pulseColors()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceMuted,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.pink
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/**
 * Single source of truth for Pulse badge titles matching Supabase SQL IDs.
 */
internal fun pulseBadgeTitle(badgeId: String): String = when (badgeId) {
    "pulse_first_entry", "first_entry" -> "أول نبضة"
    "pulse_five_entries", "five_entries" -> "صانع التحديات"
    "pulse_first_comment", "first_comment" -> "صوت المجتمع"
    "pulse_ten_comments", "ten_comments" -> "مُشجّع المجتمع"
    "pulse_ten_likes", "ten_likes" -> "محبوب المجتمع"
    else -> "إنجاز نبض"
}

internal fun pulseBadgeDescription(badgeId: String): String = when (badgeId) {
    "pulse_first_entry", "first_entry" -> "انشر أول مشاركة في نبض Nexa"
    "pulse_five_entries", "five_entries" -> "شارك في خمسة تحديات"
    "pulse_first_comment", "first_comment" -> "اكتب أول تعليق في نبض"
    "pulse_ten_comments", "ten_comments" -> "اكتب عشرة تعليقات في نبض"
    "pulse_ten_likes", "ten_likes" -> "احصل على عشرة إعجابات لمشاركاتك"
    else -> "إنجاز في نبض Nexa"
}

/**
 * Parses a Pulse destination string like "shop:frame" into base key + optional filter.
 */
internal data class PulseShopRoute(val category: String) {
    companion object {
        val ALL_CATEGORIES = setOf("all", "frame", "theme", "badge")
        fun parse(section: String): String = when {
            section.startsWith("shop:") -> {
                val cat = section.removePrefix("shop:")
                if (cat in ALL_CATEGORIES) cat else "all"
            }
            else -> "all"
        }
    }
}

/**
 * Wrapper ensuring Pulse dialogs and overlays stay readable with the active app theme.
 */
@Composable
internal fun PulseSpacerRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
