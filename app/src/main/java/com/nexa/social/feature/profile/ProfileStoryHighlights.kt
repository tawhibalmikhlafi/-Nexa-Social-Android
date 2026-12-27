package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.google.gson.JsonObject
import com.nexa.social.core.common.Resource
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.data.media.MediaBucket
import com.nexa.social.ui.components.NexaEmptyState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ProfileStoryHighlights(
    profileId: String,
    owner: Boolean,
    activeStory: () -> Unit
) {
    val container = rememberAppContainer()
    val source = container.ownerAdminDataSource
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var highlights by remember(profileId) { mutableStateOf<List<JsonObject>?>(null) }
    var archive by remember(profileId) { mutableStateOf<List<JsonObject>?>(null) }
    var showArchive by remember(profileId) { mutableStateOf(false) }
    var selected by remember(profileId) { mutableStateOf<JsonObject?>(null) }
    var album by remember(profileId) { mutableStateOf<String?>(null) }
    var albumRename by remember(profileId) { mutableStateOf(false) }
    var albumTitle by remember(profileId) { mutableStateOf("") }
    var edit by remember(profileId) { mutableStateOf<JsonObject?>(null) }
    var title by remember(profileId) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }

    val albums = highlights.orEmpty().groupBy {
        it.profileValue("title").orEmpty().ifBlank { "قصص مميزة" }
    }
    val highlightRing = Brush.linearGradient(
        listOf(Color(0xFF5B6AF0), Color(0xFFA855F7), Color(0xFFEC4899))
    )

    LaunchedEffect(profileId, source, reload) {
        highlights = source?.profileStories(profileId, false)
    }
    LaunchedEffect(showArchive, profileId, reload, owner) {
        if (showArchive && owner) archive = source?.profileStories(profileId, true)
    }

    if (owner || !highlights.isNullOrEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "القصص المميزة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (owner) {
                    TextButton(
                        onClick = { showArchive = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(Icons.Default.History, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("أرشيف القصص", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (owner && highlights == null) {
                Text(
                    "تعذر تحميل القصص المميزة",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (owner) {
                    item(key = "add-story") {
                        Column(
                            modifier = Modifier.width(68.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = activeStory).padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .border(1.5.dp, colors.outlineVariant.copy(alpha = 0.7f), CircleShape)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "قصة جديدة", tint = colors.primary, modifier = Modifier.size(26.dp))
                            }
                            Text(
                                "جديدة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
                items(albums.entries.toList(), key = { it.key }) { entry ->
                    Column(
                        modifier = Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { album = entry.key }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .border(2.dp, highlightRing, CircleShape)
                                .padding(3.dp)
                        ) {
                            StoryThumb(entry.value.first(), Modifier.fillMaxSize().clip(CircleShape))
                        }
                        Text(
                            entry.key,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }

    // Album Bottom Sheet
    album?.let { name ->
        ModalBottomSheet(onDismissRequest = { album = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = colors.primary.copy(alpha = 0.14f), modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${albums[name].orEmpty().size} قصة مميزة", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (owner) {
                        FilledTonalButton(
                            onClick = { albumTitle = name; albumRename = true },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تسمية", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(albums[name].orEmpty(), key = { it.profileValue("id").orEmpty() }) { row ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth().clickable { selected = row; album = null }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StoryThumb(row, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        row.profileValue("text").orEmpty().ifBlank { "قصة مصوّرة" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        row.profileValue("created_at").orEmpty().take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                if (owner) {
                                    TextButton(onClick = { edit = row; title = name; album = null }) {
                                        Text("إدارة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (albumRename && owner) {
        AlertDialog(
            onDismissRequest = { if (!busy) albumRename = false },
            title = { Text("إعادة تسمية الألبوم") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = albumTitle,
                        onValueChange = { albumTitle = it.take(40) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("اسم الألبوم") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (status.isNotBlank()) Text(status, color = colors.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy && albumTitle.isNotBlank(),
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                if (source?.renameProfileAlbum(album.orEmpty(), albumTitle.trim()) == true) {
                                    album = albumTitle.trim()
                                    albumRename = false
                                    reload++
                                    status = ""
                                } else {
                                    status = "تعذرت إعادة التسمية"
                                }
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { albumRename = false }) { Text("إلغاء") }
            }
        )
    }

    // Story Archive Bottom Sheet
    if (showArchive && owner) {
        ModalBottomSheet(onDismissRequest = { showArchive = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = colors.primary.copy(alpha = 0.14f), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Archive, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column {
                        Text("أرشيف القصص", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("اختر أي قصة لإضافتها إلى ألبوماتك المميزة.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                if (archive == null) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
                if (archive?.isEmpty() == true) {
                    NexaEmptyState(
                        icon = Icons.Default.Archive,
                        title = "لا توجد قصص مؤرشفة",
                        body = "ستظهر قصصك هنا بعد انتهائها لتتمكن من تمييزها."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(archive.orEmpty(), key = { it.profileValue("id").orEmpty() }) { row ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.42f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StoryThumb(row, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            row.profileValue("title") ?: row.profileValue("text")?.take(40)?.ifBlank { "قصة مصوّرة" } ?: "قصة مصوّرة",
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            row.profileValue("created_at").orEmpty().take(10),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalButton(
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        onClick = { edit = row; title = row.profileValue("title").orEmpty(); showArchive = false }
                                    ) { Text("تمييز", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Story Preview Viewer Dialog
    selected?.let { row ->
        Dialog(onDismissRequest = { selected = null }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0E1018),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            row.profileValue("title") ?: "قصة مميزة",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            row.profileValue("created_at").orEmpty().take(10),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    StoryThumb(row, Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(16.dp)), ContentScale.Fit)
                    row.profileValue("text")?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (owner) {
                            TextButton(onClick = { edit = row; title = row.profileValue("title").orEmpty(); selected = null }) {
                                Text("إدارة", color = Color(0xFF93C5FD))
                            }
                        }
                        TextButton(onClick = { selected = null }) {
                            Text("إغلاق", color = Color.White)
                        }
                    }
                }
            }
        }
    }

    // Highlight Assignment Bottom Sheet
    edit?.let { row ->
        ModalBottomSheet(onDismissRequest = { if (!busy) edit = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("إضافة / إدارة قصة مميزة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("اسم ألبوم جديد أو موجود") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (albums.keys.isNotEmpty()) {
                    Text("ألبوماتك الحالية", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        albums.keys.forEach { existing ->
                            FilterChip(
                                selected = title == existing,
                                onClick = { title = existing },
                                label = { Text(existing) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
                if (status.isNotBlank()) Text(status, color = colors.error, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (row.profileValue("title") != null) {
                        OutlinedButton(
                            enabled = !busy,
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        if (source?.profileHighlight(row.profileValue("id").orEmpty(), null) == true) {
                                            reload++; edit = null; status = ""
                                        } else {
                                            status = "تعذرت الإزالة"
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        ) { Text("إزالة التمييز", color = colors.error) }
                    }
                    Button(
                        enabled = !busy && title.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    if (source?.profileHighlight(row.profileValue("id").orEmpty(), title.trim()) == true) {
                                        reload++; edit = null; status = ""
                                    } else {
                                        status = "تعذر الحفظ"
                                    }
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    ) { Text("حفظ") }
                }
            }
        }
    }
}

@Composable
private fun StoryThumb(
    row: JsonObject,
    modifier: Modifier,
    scale: ContentScale = ContentScale.Crop
) {
    val storage = rememberAppContainer().mediaStorage
    val path = row.profileValue("media_path")
    var url by remember(path) { mutableStateOf<String?>(null) }
    LaunchedEffect(path, storage) {
        if (!path.isNullOrBlank() && storage != null) {
            val decoded = runCatching { java.net.URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrDefault(path)
            val result = storage.signedUrl(MediaBucket.STORIES, decoded)
            if (result is Resource.Success) url = result.data
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (url != null) {
            AsyncImage(url, "قصة", Modifier.fillMaxSize(), contentScale = scale)
        } else {
            Text(
                row.profileValue("text")?.take(80)?.ifBlank { "قصة" } ?: "قصة",
                modifier = Modifier.padding(6.dp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
