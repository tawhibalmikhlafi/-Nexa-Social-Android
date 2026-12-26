package com.nexa.social.core.common

import java.util.Locale

/**
 * Formats integer engagement/profile counts compactly for tight UI spaces
 * (e.g. stat cards and post action rails).
 *
 * Examples:
 * - `-5` -> `"0"`
 * - `999` -> `"999"`
 * - `1000` -> `"1K"`
 * - `1540` -> `"1.5K"`
 * - `999999` -> `"1M"`
 * - `2300000` -> `"2.3M"`
 */
fun formatCompactCount(value: Int): String = formatCompactCount(value.toLong())

fun formatCompactCount(value: Long): String {
    val safe = value.coerceAtLeast(0L)
    return when {
        safe < 1_000L -> safe.toString()
        safe < 1_000_000L -> {
            val thousands = safe / 100.0
            val roundedTenths = kotlin.math.round(thousands) / 10.0
            if (roundedTenths >= 1_000.0) {
                "1M"
            } else {
                formatOneDecimal(roundedTenths, "K")
            }
        }
        else -> {
            val millions = safe / 100_000.0
            val roundedTenths = kotlin.math.round(millions) / 10.0
            formatOneDecimal(roundedTenths, "M")
        }
    }
}

private fun formatOneDecimal(value: Double, suffix: String): String {
    return if (value % 1.0 == 0.0 || value >= 100.0) {
        String.format(Locale.US, "%.0f%s", value, suffix)
    } else {
        String.format(Locale.US, "%.1f%s", value, suffix)
    }
}
