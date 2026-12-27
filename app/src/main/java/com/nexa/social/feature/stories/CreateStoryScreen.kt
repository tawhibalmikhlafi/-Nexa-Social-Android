package com.nexa.social.feature.stories

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Filter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessageRes
import com.nexa.social.ui.components.rememberImagePicker
import kotlinx.coroutines.launch
import java.io.File

/**
 * A functional portrait story studio: edits are rendered into the published artwork,
 * and the audience label always reflects the current server visibility rules.
 */
@Composable
fun CreateStoryScreen(
    onBack: () -> Unit,
    onCreated: () -> Unit,
    viewModel: StoriesViewModel = viewModel(factory = StoriesViewModel.Factory)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var caption by rememberSaveable { mutableStateOf("") }
    var palette by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sticker by rememberSaveable { mutableStateOf<String?>(null) }
    var cropFill by rememberSaveable { mutableStateOf(true) }
    var activeTool by rememberSaveable { mutableStateOf("text") }
    var fullPreview by remember { mutableStateOf(false) }
    var showAudienceInfo by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var savingDraft by remember { mutableStateOf(false) }
    var cameraTarget by rememberSaveable { mutableStateOf<Uri?>(null) }
    var draftRestored by rememberSaveable { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var previewUri by remember { mutableStateOf<String?>(null) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewFailed by remember { mutableStateOf(false) }
    val busy = publishing || savingDraft

    val hasArtwork = !imageUri.isNullOrBlank() || caption.isNotBlank() || sticker != null
    fun requestExit() {
        if (busy) return
        if (hasArtwork) confirmExit = true else onBack()
    }
    BackHandler(enabled = !fullPreview && !showAudienceInfo && !confirmExit) { requestExit() }
    val photoPicker = rememberImagePicker { selected ->
        if (selected != null && !busy) imageUri = selected.toString()
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) cameraTarget?.let { imageUri = it.toString() }
        cameraTarget = null
    }
    fun openCamera() {
        runCatching {
            val directory = File(context.cacheDir, "story_camera")
            if (!directory.exists()) directory.mkdirs()
            val file = File.createTempFile("nexa_story_", ".jpg", directory)
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".storyfiles", file
            )
            cameraTarget = uri
            camera.launch(uri)
        }.onFailure {
            scope.launch { snackbarHost?.showSnackbar("تعذر فتح الكاميرا") }
        }
    }

    LaunchedEffect(Unit) {
        if (draftRestored) return@LaunchedEffect
        draftRestored = true
        StoryDraftStore.load(context)?.let { draft ->
            imageUri = draft.imageUri
            caption = draft.text
            palette = draft.palette.coerceIn(StoryArtworkExporter.palettes.indices)
            filter = draft.filter.coerceIn(0, 2)
            sticker = draft.sticker
            cropFill = draft.fill
        }
    }

    LaunchedEffect(fullPreview) {
        if (!fullPreview) return@LaunchedEffect
        previewUri = null
        previewFailed = false
        previewLoading = true
        val rendered = StoryArtworkExporter.render(context, imageUri, caption, sticker, palette, filter, cropFill)
        previewUri = rendered
        previewFailed = rendered == null
        previewLoading = false
    }
    fun closePreview() {
        fullPreview = false
        previewUri?.let { value -> Uri.parse(value).path?.let { File(it).delete() } }
        previewUri = null
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Modern studio header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = ::requestExit,
                enabled = !busy,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "إغلاق إنشاء القصة",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "إنشاء قصة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "تظهر لمدة 24 ساعة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = {
                    if (hasArtwork && !publishing && !savingDraft) {
                        savingDraft = true
                        scope.launch {
                            val ok = StoryDraftStore.save(
                                context,
                                StoryDraft(imageUri, caption, palette, filter, sticker, cropFill)
                            )
                            savingDraft = false
                            snackbarHost?.showSnackbar(
                                if (ok) "تم حفظ المسودة على جهازك" else "تعذر حفظ المسودة"
                            )
                        }
                    }
                },
                enabled = hasArtwork && !publishing && !savingDraft,
                shape = RoundedCornerShape(50),
                color = if (hasArtwork) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = null,
                        tint = if (hasArtwork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (savingDraft) "حفظ…" else "مسودة",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (hasArtwork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            val canvasHeight = ((maxWidth - 78.dp) * (16f / 9f)).coerceIn(180.dp, 445.dp)
            Row(
                modifier = Modifier.fillMaxWidth().height(canvasHeight),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    StoryCanvasPreview(
                        imageUri = imageUri,
                        caption = caption,
                        sticker = sticker,
                        paletteIndex = palette,
                        filterIndex = filter,
                        cropFill = cropFill,
                        modifier = Modifier.fillMaxHeight().aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                            .clickable(enabled = hasArtwork && !busy) { fullPreview = true }
                    )
                    if (imageUri != null) {
                        IconButton(
                            onClick = { imageUri = null }, enabled = !busy,
                            modifier = Modifier.align(Alignment.TopStart)
                                .padding(8.dp).size(32.dp)
                                .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة",
                                tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Column(
                    modifier = Modifier.width(68.dp).fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(vertical = 6.dp, horizontal = 3.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    StoryTool(Icons.Filled.TextFields, "نص", activeTool == "text", enabled = !busy) {
                        activeTool = if (activeTool == "text") "" else "text"
                    }
                    StoryTool(Icons.Filled.EmojiEmotions, "ملصقات", activeTool == "sticker", enabled = !busy) {
                        activeTool = if (activeTool == "sticker") "" else "sticker"
                    }
                    StoryTool(Icons.Filled.Filter, "فلتر", activeTool == "filter", enabled = !busy && imageUri != null) {
                        activeTool = if (activeTool == "filter") "" else "filter"
                    }
                    StoryTool(Icons.Filled.Crop, if (cropFill) "ملء" else "احتواء", !cropFill, enabled = !busy && imageUri != null) {
                        cropFill = !cropFill
                    }
                    StoryTool(Icons.Filled.Palette, "خلفية", activeTool == "palette", enabled = !busy) {
                        activeTool = if (activeTool == "palette") "" else "palette"
                    }
                }
            }
            }
            // Show only the selected tool controls, keeping the editor compact.
            if (activeTool == "palette") Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Palette, null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("لون الخلفية", color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("اختر لمسة تناسب قصتك",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StoryArtworkExporter.palettes.forEachIndexed { index, colors ->
                            Box(
                                modifier = Modifier.size(35.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(colors[0]), Color(colors[1]))
                                        )
                                    )
                                    .border(
                                        if (palette == index) 3.dp else 1.dp,
                                        if (palette == index) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .clickable(enabled = !busy) { palette = index },
                                contentAlignment = Alignment.Center
                            ) {
                                if (palette == index) Icon(Icons.Filled.Check, null,
                                    tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeTool == "text") {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(180) },
                        enabled = !busy,
                        label = { Text("اكتب نص قصتك") },
                        placeholder = { Text("لحظة جميلة تستحق المشاركة…") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        supportingText = { Text("${caption.length}/180") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("صباح الخير ☀️", "مساء الورد 🌹", "الحمد لله 🤍", "فكرة جديدة 💡", "يوم جميل ✨").forEach { phrase ->
                            Surface(
                                onClick = { if (!busy) caption = phrase },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    phrase,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (activeTool == "sticker") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "اختر ملصقاً",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (sticker != null) {
                            TextButton(onClick = { sticker = null }, enabled = !busy) {
                                Text("إزالة", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("✨", "💜", "🤍", "🌸", "☀️", "🎉", "🔥", "❤️", "🌹", "😍", "🙏", "🌙").forEach { emoji ->
                            val isSelected = sticker == emoji
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.clickable(enabled = !busy) {
                                    sticker = if (isSelected) null else emoji
                                }
                            ) {
                                Text(
                                    emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
                if (activeTool == "filter" && imageUri != null) {
                    Text("فلتر الصورة", fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("أصلي", "أبيض وأسود", "دافئ").forEachIndexed { index, name ->
                            OutlinedButton(
                                onClick = { filter = index },
                                enabled = !busy,
                                border = BorderStroke(
                                    1.dp,
                                    if (filter == index) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (filter == index)
                                        MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                            ) { Text(name, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StoryMediaAction(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Image,
                    label = "المعرض",
                    enabled = !busy,
                    onClick = photoPicker
                )
                StoryMediaAction(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.CameraAlt,
                    label = "الكاميرا",
                    enabled = !busy,
                    onClick = ::openCamera
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        // Sticky privacy and publishing controls remain reachable on short devices.
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = !busy) { showAudienceInfo = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Groups, null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("من يمكنه رؤية القصة؟",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("حسب الخصوصية",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { fullPreview = true },
                        enabled = hasArtwork && !busy,
                        modifier = Modifier.weight(1f).height(49.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Filled.Visibility, null,
                            modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("معاينة", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (!hasArtwork || busy) return@Button
                            publishing = true
                            scope.launch {
                                val artwork = StoryArtworkExporter.render(
                                    context, imageUri, caption, sticker, palette, filter, cropFill
                                )
                                if (artwork == null) {
                                    publishing = false
                                    snackbarHost?.showSnackbar("تعذّر تجهيز القصة، تأكد من الصورة")
                                } else {
                                    viewModel.createStory(artwork, null) { reason ->
                                        publishing = false
                                        if (reason == null) {
                                            StoryDraftStore.clear(context)
                                            onCreated()
                                        } else {
                                            val message = context.getString(failureMessageRes(reason))
                                            scope.launch { snackbarHost?.showSnackbar(message) }
                                        }
                                    }
                                }
                            }
                        },
                        enabled = hasArtwork && !busy,
                        modifier = Modifier.weight(1.65f).height(49.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF6930D7),
                            contentColor = Color.White
                        )
                    ) {
                        if (publishing) CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White, strokeWidth = 2.dp
                        ) else Icon(Icons.Filled.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(if (publishing) "جارٍ النشر..." else stringResource(R.string.story_publish),
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (fullPreview) {
        Dialog(onDismissRequest = ::closePreview) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("معاينة قبل النشر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = ::closePreview) {
                            Icon(Icons.Filled.Close, "إغلاق المعاينة")
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().heightIn(max = 460.dp).aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(16.dp)).background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            previewLoading -> CircularProgressIndicator(color = Color.White)
                            previewFailed -> Text("تعذر تجهيز المعاينة. تحقق من الصورة أو اختصر النص.", color = Color.White, modifier = Modifier.padding(16.dp), textAlign = TextAlign.Center)
                            previewUri != null -> AsyncImage(model = previewUri, contentDescription = "الصورة النهائية للقصة", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Text("معاينة الصورة النهائية قبل رفعها",
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("مغادرة محرر القصة؟") },
            text = { Text("يمكنك حفظ التعديلات كمسودة أو مغادرة المحرر دون حفظها.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    savingDraft = true
                    scope.launch {
                        val saved = StoryDraftStore.save(context, StoryDraft(imageUri, caption, palette, filter, sticker, cropFill))
                        savingDraft = false
                        if (saved) onBack() else snackbarHost?.showSnackbar("تعذر حفظ المسودة")
                    }
                }) { Text("حفظ ومغادرة") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false; onBack() }) { Text("مغادرة دون حفظ") }
            }
        )
    }
    if (showAudienceInfo) {
        AlertDialog(
            onDismissRequest = { showAudienceInfo = false },
            title = { Text("خصوصية القصة") },
            text = {
                Text(
                    "تظهر القصص حاليًا للمستخدمين المسجلين الذين تسمح لهم إعدادات الحساب برؤية المحتوى. " +
                        "اختيار جمهور مخصص غير متاح في هذه النسخة."
                )
            },
            confirmButton = {
                TextButton(onClick = { showAudienceInfo = false }) { Text("فهمت") }
            }
        )
    }
}

@Composable
private fun StoryCanvasPreview(
    imageUri: String?,
    caption: String,
    sticker: String?,
    paletteIndex: Int,
    filterIndex: Int,
    cropFill: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = StoryArtworkExporter.palettes[paletteIndex.coerceIn(StoryArtworkExporter.palettes.indices)]
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(colors[0]), Color(colors[1]))))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (imageUri != null) {
            var imageFailed by remember(imageUri) { mutableStateOf(false) }
            var imageLoading by remember(imageUri) { mutableStateOf(true) }
            val photoFilter = if (filterIndex == 1)
                ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            else null
            AsyncImage(
                model = imageUri,
                contentDescription = "معاينة صورة القصة",
                contentScale = if (cropFill) ContentScale.Crop else ContentScale.Fit,
                colorFilter = photoFilter,
                onLoading = { imageLoading = true; imageFailed = false },
                onSuccess = { imageLoading = false; imageFailed = false },
                onError = { imageLoading = false; imageFailed = true },
                modifier = Modifier.fillMaxSize()
            )
            if (filterIndex == 2) Box(
                Modifier.fillMaxSize().background(Color(0x22FFA863))
            )
            if (imageLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp))
            if (imageFailed) Text("تعذر فتح الصورة، اختر صورة أخرى", color = Color.White, modifier = Modifier.padding(12.dp), textAlign = TextAlign.Center)
        }

        if (caption.isNotBlank()) {
            Box(
                modifier = Modifier.fillMaxWidth(0.90f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x66160B2D))
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = caption,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 31.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (imageUri == null && sticker == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.AutoFixHigh, null,
                    tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(9.dp))
                Text(
                    "لحظاتك تستحق قصة",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "أضف صورة أو اكتب نصًا",
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (sticker != null) Text(
            sticker, fontSize = 43.sp, color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 65.dp)
        )

    }
}

@Composable
private fun StoryTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            icon, contentDescription = label,
            modifier = Modifier.size(23.dp),
            tint = if (!enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                else if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
        )
        Text(
            label, maxLines = 1, color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StoryMediaAction(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            Modifier.padding(vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, label, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp))
            Text(label, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge)
        }
    }
}
