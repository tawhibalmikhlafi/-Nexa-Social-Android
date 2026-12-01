package com.nexa.social.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nexa.social.domain.model.ThemeConfig
import com.nexa.social.domain.model.ThemeMode

val LocalNexaThemeConfig = staticCompositionLocalOf { ThemeConfig() }

// Choose the higher-contrast foreground for every user-selected accent.
private fun contrastForeground(color: Color): Color {
    val luminance = color.luminance()
    return if ((luminance + 0.05f) / 0.05f >= 1.05f / (luminance + 0.05f))
        Color.Black else Color.White
}

// Keep accent text and icons readable against the selected surface.
private fun readableAccent(accent: Color, surface: Color): Color {
    val target = contrastForeground(surface)
    fun ratio(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    if (ratio(accent, surface) >= 4.5f) return accent
    var low = 0f
    var high = 1f
    repeat(16) {
        val mid = (low + high) / 2f
        if (ratio(lerp(accent, target, mid), surface) >= 4.5f) high = mid else low = mid
    }
    return lerp(accent, target, high)
}

private fun darkScheme(accent: Color, secondary: Color, bg: BackgroundTokens) = darkColorScheme(
    primary = accent,
    onPrimary = contrastForeground(accent),
    primaryContainer = accent.copy(alpha = 1f).let { androidx.compose.ui.graphics.lerp(bg.surface, it, 0.18f) },
    onPrimaryContainer = contrastForeground(lerp(bg.surface, accent, 0.18f)),
    secondary = secondary,
    onSecondary = contrastForeground(secondary),
    secondaryContainer = androidx.compose.ui.graphics.lerp(bg.surface, secondary, 0.15f),
    onSecondaryContainer = contrastForeground(androidx.compose.ui.graphics.lerp(bg.surface, secondary, 0.15f)),
    surfaceTint = accent,
    tertiary = NexaPalette.PurpleLight,
    onTertiary = Color(0xFF1A0B33),
    background = bg.base,
    onBackground = NexaPalette.OnInk,
    surface = bg.surface,
    onSurface = NexaPalette.OnInk,
    surfaceVariant = bg.surfaceHigh,
    onSurfaceVariant = NexaPalette.OnInkMuted,
    outline = NexaPalette.InkOutline,
    outlineVariant = Color(0xFF404C6B),
    error = Color(0xFFFF6B7A),
    onError = contrastForeground(Color(0xFFFF6B7A))
)

private fun lightScheme(accent: Color, secondary: Color, bg: BackgroundTokens) = lightColorScheme(
    primary = accent,
    onPrimary = contrastForeground(accent),
    secondary = secondary,
    onSecondary = contrastForeground(secondary),
    primaryContainer = androidx.compose.ui.graphics.lerp(bg.surface, accent, 0.12f),
    onPrimaryContainer = contrastForeground(lerp(bg.surface, accent, 0.12f)),
    secondaryContainer = androidx.compose.ui.graphics.lerp(bg.surface, secondary, 0.12f),
    onSecondaryContainer = contrastForeground(lerp(bg.surface, secondary, 0.12f)),
    surfaceTint = accent,
    tertiary = readableAccent(NexaPalette.Purple, bg.surface),
    onTertiary = contrastForeground(readableAccent(NexaPalette.Purple, bg.surface)),
    background = bg.base,
    onBackground = NexaPalette.OnPaper,
    surface = bg.surface,
    onSurface = NexaPalette.OnPaper,
    surfaceVariant = bg.surfaceHigh,
    onSurfaceVariant = NexaPalette.OnPaperMuted,
    outline = NexaPalette.PaperOutline,
    outlineVariant = Color(0xFFB7C1D3),
    error = Color(0xFFB3261E),
    onError = Color.White
)

@Composable
fun NexaTheme(
    config: ThemeConfig = ThemeConfig(),
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val dark = when (config.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val bg = backgroundTokens(config.background, dark)
    val accent = readableAccent(config.accentColor().copy(alpha = 1f), bg.surface)
    val secondary = readableAccent(config.secondaryColor().copy(alpha = 1f), bg.surface)
    val colorScheme = if (dark) darkScheme(accent, secondary, bg) else lightScheme(accent, secondary, bg)

    val view = LocalView.current
    if (!view.isInEditMode) {
        val context = LocalContext.current
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                bg.base.luminance() > 0.179f
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars =
                bg.base.luminance() > 0.179f
        }
    }

    val currentDensity = LocalDensity.current
    val safeFontMultiplier = if (fontScale.isFinite()) fontScale.coerceIn(0.85f, 1.30f) else 1f
    val accessibleDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * safeFontMultiplier
    )

    androidx.compose.runtime.CompositionLocalProvider(
        LocalNexaThemeConfig provides config,
        LocalDensity provides accessibleDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexaTypography,
            shapes = NexaShapes,
            content = content
        )
    }
}
