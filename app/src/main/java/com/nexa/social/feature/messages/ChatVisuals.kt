package com.nexa.social.feature.messages

import androidx.compose.ui.graphics.Color

internal data class ChatPalette(
    val background: Color,
    val outgoing: Color,
    val outgoingEnd: Color,
    val incoming: Color,
    val incomingText: Color,
    val reply: Color
)

internal fun chatPalette(style: String, dark: Boolean): ChatPalette {
    val (outStart, outEnd, replyAccent) = when (style) {
        "VIOLET" -> Triple(Color(0xFF5B6AF0), Color(0xFF8B5CF6), Color(0xFFA78BFA))
        "TEAL" -> Triple(Color(0xFF0D9488), Color(0xFF0891B2), Color(0xFF2DD4BF))
        "SUNSET" -> Triple(Color(0xFFEC4899), Color(0xFFF97316), Color(0xFFF472B6))
        "EMERALD" -> Triple(Color(0xFF10B981), Color(0xFF059669), Color(0xFF34D399))
        else -> Triple(Color(0xFF2563EB), Color(0xFF4F46E5), Color(0xFF8DB8FF))
    }
    return if (dark) {
        ChatPalette(
            background = Color(0xFF0B101A),
            outgoing = outStart,
            outgoingEnd = outEnd,
            incoming = Color(0xFF1E2638),
            incomingText = Color.White,
            reply = replyAccent
        )
    } else {
        ChatPalette(
            background = Color(0xFFF2F5FA),
            outgoing = outStart,
            outgoingEnd = outEnd,
            incoming = Color.White,
            incomingText = Color(0xFF182335),
            reply = outStart
        )
    }
}

internal val CHAT_THEME_OPTIONS = listOf(
    "BLUE" to "أزرق",
    "VIOLET" to "بنفسجي",
    "TEAL" to "فيروزي",
    "SUNSET" to "غروب",
    "EMERALD" to "زمردي"
)
