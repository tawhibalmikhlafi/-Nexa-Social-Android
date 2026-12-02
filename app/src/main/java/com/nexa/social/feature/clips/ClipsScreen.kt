package com.nexa.social.feature.clips

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import coil.compose.AsyncImage
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.common.TimeUtils
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessageRes
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaBottomSheet
import com.nexa.social.ui.components.NexaCard
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.SheetTitle
import com.nexa.social.ui.theme.NexaSpacing
import kotlinx.coroutines.launch

@Composable
fun ClipsScreen(
    onBack: () -> Unit,
    onOpenClip: (String) -> Unit,
    viewModel: ClipsViewModel = viewModel(factory = ClipsViewModel.Factory)
) {
    val clips by viewModel.clips.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    var showFollowing by remember { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }
    val visibleClips = when {
        showSaved -> clips.filter { it.savedByMe }
        showFollowing -> clips.filter { it.author.id in followingIds }
        else -> clips
    }
    val isRemote by viewModel.isRemote.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val nearFeedEnd by remember { derivedStateOf {
        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        clips.isNotEmpty() && last >= clips.lastIndex - 5
    } }
    LaunchedEffect(nearFeedEnd, clips.size) {
        if (nearFeedEnd) viewModel.loadMore()
    }

    var pendingVideo by remember { mutableStateOf<String?>(null) }
    var caption by remember { mutableStateOf("") }
    var durationMs by remember { mutableStateOf(0f) }
    var trimStartMs by remember { mutableStateOf(0f) }
    var trimEndMs by remember { mutableStateOf(0f) }
    var coverPositionMs by remember { mutableStateOf(0f) }
    var audioVolume by remember { mutableStateOf(1f) }
    var videoFilter by remember { mutableStateOf("original") }
    var exporting by remember { mutableStateOf(false) }
    var preparingVideo by remember { mutableStateOf(false) }
    var inspectingVideo by remember { mutableStateOf(false) }
    // "complete" is only set after the video and the Supabase clip row both succeed.
    var uploadResult by remember { mutableStateOf("idle") }
    var uploadError by remember { mutableStateOf<String?>(null) }
    val editorScrollState = rememberScrollState()
    var creationStep by remember { mutableIntStateOf(0) }
    var showAdvancedEditing by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val chosenUri = uri?.toString() ?: return@rememberLauncherForActivityResult
        // The content provider may stream a cloud-hosted video. Inspect asynchronously.
        inspectingVideo = true
        scope.launch {
            try {
                val duration = ClipVideoEditor.durationMs(context, chosenUri).toFloat()
                pendingVideo = chosenUri.takeIf { duration >= 1000f }
                if (duration < 1000f) {
                    snackbarHost?.showSnackbar("تعذر قراءة الفيديو أو أن مدته أقل من ثانية")
                }
                durationMs = duration.coerceAtLeast(1000f)
                creationStep = if (pendingVideo != null) 1 else 0
                showAdvancedEditing = false
                trimStartMs = 0f
                trimEndMs = durationMs
                coverPositionMs = 0f
                audioVolume = 1f
                videoFilter = "original"
            } finally {
                inspectingVideo = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(
            title = stringResource(R.string.clips_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    uploadResult = "idle"
                    uploadError = null
                    showAdd = true
                }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.clip_add_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = NexaSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            FilterChip(
                selected = !showFollowing && !showSaved,
                onClick = { showFollowing = false; showSaved = false; scope.launch { gridState.scrollToItem(0) } },
                label = { Text("لك", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
            FilterChip(
                selected = showFollowing,
                onClick = { showFollowing = true; showSaved = false; scope.launch { gridState.scrollToItem(0) } },
                label = { Text("المتابَعون", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
            FilterChip(
                selected = showSaved,
                onClick = { showSaved = true; showFollowing = false; scope.launch { gridState.scrollToItem(0) } },
                label = { Text("المحفوظات", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
        if (!isRemote) {
            LocalDataBanner(
                text = stringResource(R.string.clips_local_notice),
                modifier = Modifier.padding(horizontal = NexaSpacing.lg, vertical = NexaSpacing.sm)
            )
        }

        if (visibleClips.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NexaEmptyState(
                    icon = Icons.Filled.Videocam,
                    title = if (showSaved) "لا توجد ريلزات محفوظة" else if (showFollowing) "لا توجد ريلزات من الحسابات التي تتابعها" else stringResource(R.string.clips_empty_title),
                    body = if (showSaved) "احفظ الريلزات التي تعجبك لتعود إليها هنا" else if (showFollowing) "تابع أصحاب الريلزات أو اختر «لك» لاكتشاف مقاطع جديدة" else stringResource(R.string.clips_empty_body)
                )
                if (showFollowing && clips.isNotEmpty()) {
                    TextButton(onClick = { viewModel.loadMore() }) {
                        Text("البحث في مزيد من الريلزات")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize().padding(horizontal = NexaSpacing.md),
                verticalArrangement = Arrangement.spacedBy(NexaSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(NexaSpacing.md)
            ) {
                items(visibleClips, key = { it.id }) { clip ->
                    Card(
                        onClick = { onOpenClip(clip.id) },
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.68f),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            if (!clip.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = clip.coverUrl,
                                    contentDescription = "غلاف الريلز",
                                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "تشغيل الريلز",
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(30.dp)
                                    .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(50)).padding(4.dp)
                            )
                            Column(
                                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.84f))
                                    .padding(horizontal = 10.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NexaAvatar(clip.author.displayName, clip.author.avatarUri, size = 27.dp)
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        clip.author.displayName.ifBlank { clip.author.username },
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (clip.caption.isNotBlank()) {
                                    Text(
                                        clip.caption,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (clip.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (clip.likedByMe) Color(0xFFFF5577) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(" " + clip.likeCount, color = Color.White,
                                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(12.dp))
                                    Icon(Icons.Filled.Visibility, contentDescription = "مشاهدات",
                                        tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(" " + clip.viewCount, color = Color.White,
                                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Filled.Comment, contentDescription = "التعليقات",
                                        tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(" " + clip.commentCount, color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                clip.uploadState?.let { state ->
                                    Text(
                                        when (state) {
                                            "uploading" -> "جارٍ الرفع " +
                                                (((clip.uploadProgress ?: 0f) * 100).toInt()) + "٪"
                                            "publishing" -> "جارٍ حفظ الريلز..."
                                            else -> "بانتظار استكمال الرفع"
                                        },
                                        color = Color(0xFFFFE4A8),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (state == "uploading") {
                                        LinearProgressIndicator(
                                            progress = { (clip.uploadProgress ?: 0f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = Color(0xFFBFA5FF),
                                            trackColor = Color.White.copy(alpha = 0.32f)
                                        )
                                    } else if (state == "publishing") {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = Color(0xFFBFA5FF),
                                            trackColor = Color.White.copy(alpha = 0.32f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(showAdd, creationStep, uploadResult) {
        if (showAdd) editorScrollState.scrollTo(0)
    }

    if (showAdd) {
        NexaBottomSheet(onDismiss = {
            if (!exporting) {
                showAdd = false
                pendingVideo = null
                caption = ""
                creationStep = 0
                uploadResult = "idle"
                uploadError = null
            }
        }) {
            // Keep the progress bar and completion message reachable even on small screens.
            Column(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(editorScrollState),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
            SheetTitle(
                when (uploadResult) {
                    "complete" -> "تم التحميل"
                    "queued" -> "بانتظار استكمال الرفع"
                    "local" -> "تم حفظ المقطع"
                    else -> when (creationStep) {
                        0 -> "اختيار فيديو الريلز"
                        1 -> "تحرير الفيديو"
                        else -> "معاينة ونشر الريلز"
                    }
                }
            )
            Spacer(Modifier.height(NexaSpacing.sm))
            if (uploadResult == "complete" || uploadResult == "queued" || uploadResult == "local") {
                Text(
                    when (uploadResult) {
                        "complete" -> "تم التحميل ونشر الريلز بنجاح"
                        "queued" -> "تم حفظ الريلز في قائمة الانتظار. سيُستكمل الرفع عند عودة الاتصال."
                        else -> "تم حفظ الفيديو على جهازك"
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(NexaSpacing.sm))
                if (uploadResult == "complete") {
                    LinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text("100٪ — تم التحميل",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = {
                    showAdd = false
                    pendingVideo = null
                    caption = ""
                    creationStep = 0
                    uploadResult = "idle"
                    uploadError = null
                }, modifier = Modifier.fillMaxWidth()) { Text("تم") }
            } else when (creationStep) {
                0 -> {
                    Text("اختر الفيديو من جهازك، وبعدها يمكنك قصّه وضبط الغلاف والصوت قبل النشر.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(NexaSpacing.md))
                    Button(onClick = { videoPicker.launch("video/*") }, enabled = !inspectingVideo, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Videocam, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (inspectingVideo) "جارٍ فحص الفيديو..." else stringResource(R.string.clip_pick_video))
                    }
                }
                1 -> {
                    pendingVideo?.let { ReelEditorPreview(it) }
                    Text("الفيديو المحدد · ${(durationMs / 1000f).toInt()} ثانية",
                        style = MaterialTheme.typography.titleSmall)
                    TextButton(enabled = !inspectingVideo, onClick = { videoPicker.launch("video/*") }) { Text("تغيير الفيديو") }
                    Spacer(Modifier.height(NexaSpacing.xs))
                    Text("البداية: ${(trimStartMs / 1000f).toInt()} ثانية")
                    Slider(
                        value = trimStartMs.coerceIn(0f, (trimEndMs - 1000f).coerceAtLeast(0f)),
                        onValueChange = { trimStartMs = it },
                        valueRange = 0f..(durationMs - 1000f).coerceAtLeast(0f)
                    )
                    Text("النهاية: ${(trimEndMs / 1000f).toInt()} ثانية")
                    Slider(
                        value = trimEndMs.coerceIn((trimStartMs + 1000f).coerceAtMost(durationMs), durationMs),
                        onValueChange = { trimEndMs = it },
                        valueRange = (trimStartMs + 1000f).coerceAtMost(durationMs)..durationMs
                    )
                    TextButton(onClick = { showAdvancedEditing = !showAdvancedEditing }) {
                        Text(if (showAdvancedEditing) "إخفاء خيارات التحرير" else "الغلاف والصوت والمؤثرات")
                    }
                    if (showAdvancedEditing) {
                        Text("موضع الغلاف: ${(coverPositionMs / 1000f).toInt()} ثانية")
                        Slider(
                            value = coverPositionMs.coerceIn(0f, (trimEndMs - trimStartMs).coerceAtLeast(0f)),
                            onValueChange = { coverPositionMs = it },
                            valueRange = 0f..(trimEndMs - trimStartMs).coerceAtLeast(0f)
                        )
                        Text("الصوت: ${(audioVolume * 100).toInt()}٪")
                        Slider(value = audioVolume, onValueChange = { audioVolume = it }, valueRange = 0f..1f)
                        Row(horizontalArrangement = Arrangement.spacedBy(NexaSpacing.xs)) {
                            listOf("original" to "أصلي", "grayscale" to "رمادي", "invert" to "معكوس")
                                .forEach { (value, label) ->
                                    TextButton(onClick = { videoFilter = value }) {
                                        Text(
                                            if (videoFilter == value) "✓ $label" else label,
                                            color = if (videoFilter == value) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                        }
                    }
                    Spacer(Modifier.height(NexaSpacing.md))
                    Button(
                        enabled = pendingVideo != null && trimEndMs - trimStartMs >= 1000f,
                        onClick = { creationStep = 2 },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("التالي: المعاينة والنشر") }
                }
                else -> {
                    pendingVideo?.let { ReelEditorPreview(it) }
                    Text("معاينة الفيديو الأصلي (تُطبّق التعديلات عند النشر)", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("جاهز للنشر · فيديو مدته ${((trimEndMs - trimStartMs) / 1000f).toInt()} ثانية",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(NexaSpacing.sm))
                    NexaTextField(
                        value = caption,
                        onValueChange = { caption = it.take(2200) },
                        label = stringResource(R.string.clip_caption_hint)
                    )
                    Text("${caption.length}/2200", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                    uploadError?.let { error ->
                        Text(error, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error)
                    }
                    if (exporting) {
                        Spacer(Modifier.height(NexaSpacing.sm))
                        Text(
                            when {
                                preparingVideo -> "جارٍ تجهيز الفيديو للرفع..."
                                uploadProgress >= 90 -> "جارٍ حفظ الريلز في قاعدة البيانات..."
                                uploadProgress > 0 -> "جارٍ رفع الفيديو إلى الخادم..."
                                else -> "جارٍ بدء رفع الفيديو..."
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        if (!preparingVideo && uploadProgress > 0) {
                            LinearProgressIndicator(
                                progress = { uploadProgress.coerceIn(0, 100) / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                "${uploadProgress.coerceIn(0,100)}٪",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(NexaSpacing.sm))
                    TextButton(enabled = !exporting, onClick = { creationStep = 1 }) { Text("العودة إلى التحرير") }
                    Button(
                        enabled = !exporting && pendingVideo != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val video = pendingVideo
                            if (video != null) {
                                exporting = true
                                preparingVideo = true
                                uploadResult = "idle"
                                uploadError = null
                                scope.launch {
                                    val start = trimStartMs.toLong()
                                    val endMs = trimEndMs.toLong().coerceAtLeast(start + 1000L)
                                    val edited = ClipVideoEditor.export(context, video, start, endMs, audioVolume, videoFilter)
                                    if (edited == null) {
                                        exporting = false
                                        preparingVideo = false
                                        uploadError = "تعذر تحرير الفيديو"
                                        snackbarHost?.showSnackbar("تعذر تحرير الفيديو")
                                    } else {
                                        val cover = ClipVideoEditor.extractCover(context, edited, coverPositionMs.toLong().coerceAtLeast(0L))
                                        preparingVideo = false
                                        viewModel.addClip(edited, caption.trim(), cover) { reason, isUploaded ->
                                            exporting = false
                                            preparingVideo = false
                                            if (isRemote) {
                                                runCatching { java.io.File(android.net.Uri.parse(edited).path.orEmpty()).delete() }
                                                cover?.let { runCatching { java.io.File(android.net.Uri.parse(it).path.orEmpty()).delete() } }
                                            }
                                            if (reason == null) {
                                                uploadResult = when {
                                                    !isRemote -> "local"
                                                    isUploaded -> "complete"
                                                    else -> "queued"
                                                }
                                            } else {
                                                uploadError = context.getString(failureMessageRes(reason))
                                                snackbarHost?.let { host -> scope.launch { host.showSnackbar(uploadError.orEmpty()) } }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (exporting) "جارٍ تجهيز الفيديو ورفعه..." else "نشر الريلز",
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ReelEditorPreview(uri: String) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            playWhenReady = false
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { PlayerView(it).apply {
            useController = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        } },
        update = { view -> view.player = player },
        modifier = Modifier.fillMaxWidth().height(200.dp)
            .clip(RoundedCornerShape(16.dp))
    )
}
