package com.nexa.social.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Shared 2050 engagement language: readable on OLED, restrained neon edges, genuine actions. */
object NexaEngagementColors {
    val Aurora = Color(0xFFB994FF)
    val Violet = Color(0xFF8E55FF)
    val Deep = Color(0xFF171228)
    val Reply = Color(0xFF1D1930)
}

@Composable
fun NexaEngagementHeader(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier.fillMaxWidth()
            .border(1.dp, NexaEngagementColors.Violet.copy(alpha = 0.64f), shape)
            .background(
                Brush.horizontalGradient(
                    listOf(NexaEngagementColors.Deep, NexaEngagementColors.Violet.copy(alpha = 0.27f),
                        NexaEngagementColors.Deep)
                ),
                shape
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    color = Color.White, fontWeight = FontWeight.ExtraBold)
                Text(detail, style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFE0D3FF), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (count != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NexaEngagementColors.Violet.copy(alpha = 0.29f),
                    border = BorderStroke(1.dp, NexaEngagementColors.Aurora.copy(alpha = 0.65f))
                ) {
                    Text(count.toString(), modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = Color.White)
                }
            }
        }
    }
}

@Composable
fun NexaEngagementSortChips(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 3.dp)) {
        itemsIndexed(labels) { index, label ->
            val selected = index == selectedIndex
            Surface(
                onClick = { onSelect(index) },
                shape = RoundedCornerShape(50),
                color = if (selected) NexaEngagementColors.Violet else NexaEngagementColors.Deep,
                border = BorderStroke(1.dp,
                    if (selected) NexaEngagementColors.Aurora else Color(0xFF61557E))
            ) {
                Text(label, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Inserts a reaction into a comment draft, or sends a story quick reply via a real callback. */
@Composable
fun NexaEngagementQuickReplies(
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emojis: List<String> = listOf("💜", "🔥", "😍", "👏", "✨", "😂")
) {
    LazyRow(modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        contentPadding = PaddingValues(vertical = 5.dp)) {
        items(emojis) { emoji ->
            Surface(
                onClick = { onSelect(emoji) },
                enabled = enabled,
                shape = RoundedCornerShape(50),
                color = NexaEngagementColors.Deep,
                border = BorderStroke(1.dp, NexaEngagementColors.Aurora.copy(alpha = 0.45f))
            ) {
                Text(emoji, modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
    }
}

@Composable
fun NexaEngagementBubble(
    modifier: Modifier = Modifier,
    isReply: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(
        topStart = if (isReply) 10.dp else 20.dp,
        topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp
    )
    Column(
        modifier = modifier
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (isReply) NexaEngagementColors.Reply else NexaEngagementColors.Deep,
                        NexaEngagementColors.Violet.copy(alpha = if (isReply) 0.12f else 0.20f)
                    )
                ), shape
            )
            .border(1.dp, NexaEngagementColors.Aurora.copy(alpha = if (isReply) 0.20f else 0.37f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content
    )
}

// The count and myReaction always come from Supabase, not a cosmetic local counter.
@Composable
fun NexaEngagementReactionButton(
    count: Int,
    myReaction: String?,
    onReact: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(onClick = { onReact(myReaction ?: "💜") }, enabled = enabled,
            shape = RoundedCornerShape(50),
            color = if (myReaction != null) NexaEngagementColors.Violet.copy(alpha = 0.34f)
                else NexaEngagementColors.Deep,
            border = BorderStroke(1.dp,
                if (myReaction != null) NexaEngagementColors.Aurora
                else NexaEngagementColors.Aurora.copy(alpha = 0.31f))) {
            Text(
                text = "${myReaction ?: "♡"}  ${if (count > 0) count else "إعجاب"}",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Box {
            Surface(onClick = { expanded = true }, enabled = enabled,
                shape = RoundedCornerShape(50),
                color = NexaEngagementColors.Deep,
                border = BorderStroke(1.dp, NexaEngagementColors.Aurora.copy(alpha = 0.31f))) {
                Text("⌄", modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf("💜", "❤️", "👍", "😂", "🔥", "👏", "😍").forEach { emoji ->
                    DropdownMenuItem(
                        text = { Text(emoji, style = MaterialTheme.typography.titleMedium) },
                        onClick = {
                            expanded = false
                            onReact(emoji)
                        }
                    )
                }
            }
        }
    }
}
