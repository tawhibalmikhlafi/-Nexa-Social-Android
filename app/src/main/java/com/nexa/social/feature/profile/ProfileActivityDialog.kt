package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import com.nexa.social.ui.components.NexaEmptyState
import kotlinx.coroutines.launch

private fun activityVisual(kind: String): Triple<String, ImageVector, Color> = when (kind) {
    "POST" -> Triple("منشور", Icons.Default.GridView, Color(0xFF6366F1))
    "COMMENT" -> Triple("تعليق", Icons.AutoMirrored.Filled.Comment, Color(0xFF0EA5E9))
    "REACTION" -> Triple("تفاعل", Icons.Default.Favorite, Color(0xFFEF4444))
    "SAVE" -> Triple("محفوظ", Icons.Default.Bookmark, Color(0xFFF59E0B))
    else -> Triple("نشاط", Icons.Default.History, Color(0xFF8B5CF6))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileActivityDialog(
    source: SupabaseOwnerAdminDataSource?,
    onDismiss: () -> Unit,
    onOpenPost: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val categories = listOf(
        "ALL" to "الكل",
        "POST" to "المنشورات",
        "COMMENT" to "التعليقات",
        "REACTION" to "التفاعلات",
        "SAVE" to "المحفوظات"
    )
    var kind by remember { mutableStateOf("ALL") }
    var rows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<JsonObject?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(kind, refresh, source) {
        busy = true
        rows = null
        try {
            rows = source?.profileActivity(kind, 0)
            more = (rows?.size ?: 0) == 30
        } finally {
            busy = false
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.History, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("سجل النشاط", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "إدارة منشوراتك وتعليقاتك وتفاعلاتك ومحفوظاتك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { (code, label) ->
                    FilterChip(
                        selected = kind == code,
                        onClick = { kind = code; error = "" },
                        label = { Text(label, fontWeight = if (kind == code) FontWeight.Bold else FontWeight.Normal) },
                        enabled = !busy,
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            if (error.isNotBlank()) Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall)

            when {
                !busy && rows == null -> {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("تعذر تحميل سجل النشاط", fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { refresh++ }) { Text("إعادة المحاولة") }
                    }
                }
                !busy && rows?.isEmpty() == true -> {
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        NexaEmptyState(
                            icon = Icons.Default.History,
                            title = "لا يوجد نشاط في هذا القسم",
                            body = "ستظهر أنشطتك الجديدة هنا تلقائياً."
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(rows.orEmpty(), key = { it.profileValue("kind") + ":" + it.profileValue("id") }) { row ->
                            val rowKind = row.profileValue("kind").orEmpty()
                            val (kindLabel, kindIcon, kindColor) = activityVisual(rowKind)
                            val postId = row.profileValue("post_id").orEmpty()
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.38f)),
                                border = BorderStroke(0.7.dp, colors.outlineVariant.copy(alpha = 0.42f)),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (postId.isNotBlank()) {
                                        onDismiss()
                                        onOpenPost(postId)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = kindColor.copy(alpha = 0.14f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(kindIcon, null, tint = kindColor, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(kindLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = kindColor)
                                            Text(row.profileValue("created_at").orEmpty().take(10), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                        }
                                        Text(
                                            text = row.profileValue("preview").orEmpty().ifBlank { "محتوى منشور" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            TextButton(
                                                onClick = { onDismiss(); onOpenPost(postId) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) {
                                                Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("فتح", style = MaterialTheme.typography.labelMedium)
                                            }
                                            if (rowKind != "POST") {
                                                TextButton(
                                                    enabled = !busy,
                                                    onClick = { confirm = row },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(30.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, null, tint = colors.error, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("إزالة", style = MaterialTheme.typography.labelMedium, color = colors.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (more) {
                            item {
                                TextButton(
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                val next = source?.profileActivity(kind, rows.orEmpty().size)
                                                if (next != null) {
                                                    rows = (rows.orEmpty() + next).distinctBy { it.profileValue("kind") + ":" + it.profileValue("id") }
                                                    more = next.size == 30
                                                } else {
                                                    error = "تعذر تحميل المزيد"
                                                }
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                ) { Text("تحميل المزيد") }
                            }
                        }
                    }
                }
            }
        }
    }

    confirm?.let { row ->
        AlertDialog(
            onDismissRequest = { if (!busy) confirm = null },
            title = { Text("إزالة النشاط؟") },
            text = { Text("سيُزال التعليق أو التفاعل أو الحفظ نفسه، وليس مجرد إخفائه من السجل.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                if (source?.removeProfileActivity(row.profileValue("kind").orEmpty(), row.profileValue("id").orEmpty()) == true) {
                                    confirm = null
                                    refresh++
                                } else {
                                    error = "تعذرت الإزالة"
                                }
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("تأكيد", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { confirm = null }) { Text("إلغاء") }
            }
        )
    }
}
