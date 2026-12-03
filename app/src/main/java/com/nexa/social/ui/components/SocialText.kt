package com.nexa.social.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

private val socialToken = Regex("(?<![\\p{L}\\p{N}_])(?:#[\\p{L}\\p{M}\\p{N}_]+|@[A-Za-z0-9_]+)")
private val activeMention = Regex("(?<![\\p{L}\\p{N}_])@([A-Za-z0-9_]*)$")

internal fun activeMentionQuery(text: String): String? =
    activeMention.find(text)?.groupValues?.get(1)

internal fun socialAnnotated(text: String, blue: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    socialToken.findAll(text).forEach { addStyle(SpanStyle(color = blue), it.range.first, it.range.last + 1) }
}

internal fun socialTransformation(blue: Color): VisualTransformation = VisualTransformation { text ->
    TransformedText(socialAnnotated(text.text, blue), OffsetMapping.Identity)
}
