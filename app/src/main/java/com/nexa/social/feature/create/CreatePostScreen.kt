package com.nexa.social.feature.create

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.Audience
import com.nexa.social.domain.model.User
import com.nexa.social.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun extractHashtags(postText: String): List<String> = typedHashtags(postText)

private val POST_QUICK_EMOJIS = listOf(
    "😊", "😂", "❤️", "🔥", "👍", "😍", "🎉", "🙏",
    "🤍", "🌹", "🤝", "💯", "✨", "👏", "🤔", "🌟"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatePostScreen(
    onPublished: () -> Unit,
    viewModel: CreatePostViewModel = viewModel(factory = CreatePostViewModel.Factory),
    openPhotoPicker: Boolean = false,
    onPhotoPickerConsumed: () -> Unit = {}
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val audience by viewModel.audience.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val publishing by viewModel.publishing.collectAsStateWithLifecycle()
    val remoteMode by viewModel.remoteMode.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val container = rememberAppContainer()

    val currentUser by container.userRepository.currentUser.collectAsStateWithLifecycle(initialValue = null)

    var text by rememberSaveable { mutableStateOf("") }
    var imageUris by remember { mutableStateOf(emptyList<String>()) }
    var prefilled by remember { mutableStateOf(false) }
    var showAudienceSheet by remember { mutableStateOf(false) }
    var showEmojiBar by remember { mutableStateOf(false) }

    val mentionSource = container.ownerAdminDataSource
    val mentionQuery = activeMentionQuery(text)
    var filteredUsers by remember { mutableStateOf(emptyList<User>()) }
    LaunchedEffect(mentionQuery, mentionSource) {
        filteredUsers = emptyList()
        if (mentionQuery != null) {
            delay(200)
            filteredUsers = mentionSource?.mentionCandidates(mentionQuery).orEmpty()
        }
    }

    LaunchedEffect(viewModel) { viewModel.loadDefaultAudience() }

    LaunchedEffect(draft) {
        val current = draft
        if (!prefilled && current != null) {
            text = current.text
            imageUris = (current.allImages() + imageUris).distinct()
            viewModel.setAudience(current.audience)
            prefilled = true
        }
    }

    val draftSavedMessage = stringResource(R.string.create_draft_saved)
    val publishedMessage = stringResource(
        if (remoteMode) R.string.create_published_remote else R.string.create_published_local
    )
    val errorMessage = failureMessage((status as? CreatePostStatus.Error)?.reason)
    val publishFailedFormat = stringResource(R.string.create_publish_failed_reason)
    val publishFailedMessage = errorMessage?.let { publishFailedFormat.format(it) }
    val isPublishing = publishing || status is CreatePostStatus.Published
    val canPublish = (text.isNotBlank() || imageUris.isNotEmpty()) && !isPublishing
    val parsedTags = remember(text) { extractHashtags(text) }

    LaunchedEffect(status) {
        when (status) {
            CreatePostStatus.DraftSaved -> {
                snackbarHost?.showSnackbar(draftSavedMessage)
                viewModel.consumeStatus()
            }
            CreatePostStatus.Published -> {
                scope.launch { snackbarHost?.showSnackbar(publishedMessage) }
                delay(1400)
                viewModel.consumeStatus()
                onPublished()
            }
            is CreatePostStatus.Error -> {
                publishFailedMessage?.let { snackbarHost?.showSnackbar(it) }
            }
            else -> Unit
        }
    }

    val pickImage = rememberImagePicker { uri ->
        uri?.toString()?.let { picked -> imageUris = (imageUris + picked).distinct() }
    }

    LaunchedEffect(openPhotoPicker, isPublishing) {
        if (openPhotoPicker && !isPublishing) {
            onPhotoPickerConsumed()
            pickImage()
        }
    }

    val publishGradient = Brush.linearGradient(listOf(Color(0xFF5B6AF0), Color(0xFF8B5CF6)))

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        containerColor = colors.background,
        topBar = {
            Surface(color = colors.surface, shadowElevation = 1.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onPublished,
                            shape = CircleShape,
                            color = colors.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            text = "إنشاء منشور",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (canPublish) publishGradient
                                    else Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                                )
                                .clickable(enabled = canPublish) {
                                    viewModel.publish(text, imageUris, parsedTags)
                                }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isPublishing) {
                                    CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = if (canPublish) Color.White else colors.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    if (isPublishing) "جارٍ النشر" else "نشر",
                                    color = if (canPublish) Color.White else colors.onSurfaceVariant.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                    if (uploadProgress in 1..99) {
                        LinearProgressIndicator(progress = { uploadProgress / 100f }, modifier = Modifier.fillMaxWidth())
                    } else if (isPublishing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                }
            }
        },
        bottomBar = {
            // Sticky Composer Toolbar: Photo, Emoji, Hashtag, Mention, Counter, Draft
            Surface(color = colors.surface, shadowElevation = 6.dp, tonalElevation = 2.dp) {
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                    AnimatedVisibility(visible = showEmojiBar) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceVariant.copy(alpha = 0.35f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(POST_QUICK_EMOJIS) { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .clickable {
                                            if (text.length + emoji.length <= 500) text += emoji
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, fontSize = 19.sp)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ComposerToolbarIcon(Icons.Default.AddPhotoAlternate, "صورة", Color(0xFF10B981), enabled = !isPublishing) { pickImage() }
                        ComposerToolbarIcon(Icons.Default.SentimentSatisfied, "إيموجي", Color(0xFFF59E0B), active = showEmojiBar) { showEmojiBar = !showEmojiBar }
                        ComposerToolbarIcon(Icons.Default.Tag, "هاشتاج", colors.primary, enabled = !isPublishing && text.length < 498) {
                            text += if (text.isBlank() || text.endsWith(" ") || text.endsWith("\n")) "#" else " #"
                        }
                        ComposerToolbarIcon(Icons.Default.AlternateEmail, "إشارة", Color(0xFF0EA5E9), enabled = !isPublishing && text.length < 498) {
                            text += if (text.isBlank() || text.endsWith(" ") || text.endsWith("\n")) "@" else " @"
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${text.length}/500",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (text.length >= 470) colors.error else colors.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        FilledTonalButton(
                            enabled = !isPublishing && (text.isNotBlank() || imageUris.isNotEmpty()),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                            onClick = { viewModel.saveDraft(text, imageUris, parsedTags) }
                        ) {
                            Icon(Icons.Filled.Save, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مسودة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!remoteMode) {
                LocalDataBanner(text = stringResource(R.string.notice_local_data_body))
            }

            // Author + Audience Selector Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NexaAvatar(
                    displayName = currentUser?.displayName.orEmpty().ifBlank { "أنا" },
                    avatarUri = currentUser?.avatarUri,
                    size = 46.dp
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = currentUser?.displayName.orEmpty().ifBlank { "منشور جديد" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        onClick = { showAudienceSheet = true },
                        shape = RoundedCornerShape(50),
                        color = colors.primary.copy(alpha = 0.12f),
                        border = BorderStroke(0.6.dp, colors.primary.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                when (audience) {
                                    Audience.PUBLIC_LOCAL -> Icons.Default.Public
                                    Audience.FOLLOWERS -> Icons.Default.People
                                    Audience.ONLY_ME -> Icons.Default.Lock
                                },
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                audienceLabel(audience),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                            Icon(Icons.Default.ArrowDropDown, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Live @Mention Suggestions Strip
            if (mentionQuery != null && filteredUsers.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceVariant.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredUsers, key = { it.id }) { user ->
                        SuggestionChip(
                            onClick = { text = text.substringBeforeLast("@") + "@${user.username} " },
                            shape = RoundedCornerShape(50),
                            icon = { NexaAvatar(user.displayName, user.avatarUri, size = 22.dp) },
                            label = { Text("@${user.username}", fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }

            // Clean Writing Area
            OutlinedTextField(
                value = text,
                onValueChange = { value -> if (value.length <= 500) text = value },
                modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
                placeholder = {
                    Text(
                        "بماذا تفكر؟ شارك فكرة، صورة، أو لحظة جميلة…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                },
                visualTransformation = socialTransformation(
                    if (colors.surface.luminance() < 0.5f) Color(0xFF64B5FF) else Color(0xFF0055B8)
                ),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.primary.copy(alpha = 0.45f),
                    unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.35f),
                    focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.25f),
                    unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.18f)
                )
            )

            // Auto-detected Hashtag Pills
            if (parsedTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsedTags.forEach { tag ->
                        Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.12f)) {
                            Text(
                                "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Horizontal Multi-Image Preview Carousel
            if (imageUris.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("المرفقات (${imageUris.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { imageUris = emptyList() }) {
                            Text("حذف الكل", color = colors.error, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(imageUris, key = { it }) { uri ->
                            Box(
                                modifier = Modifier
                                    .size(width = 160.dp, height = 190.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surfaceVariant)
                                    .border(0.8.dp, colors.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "صورة مرفقة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    onClick = { imageUris = imageUris - uri },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Close, contentDescription = "إزالة الصورة", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        item(key = "add-more-photo") {
                            Surface(
                                onClick = { pickImage() },
                                enabled = !isPublishing,
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.size(width = 110.dp, height = 190.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, null, tint = colors.primary, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text("إضافة صورة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.primary)
                                }
                            }
                        }
                    }
                }
            }

            if (publishFailedMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(publishFailedMessage, style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }

    // Audience Selector Bottom Sheet
    if (showAudienceSheet) {
        ModalBottomSheet(onDismissRequest = { showAudienceSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("من يمكنه رؤية المنشور؟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                val options = listOf(
                    Triple(Audience.PUBLIC_LOCAL, Icons.Default.Public, "يمكن للجميع على نيكسا رؤية هذا المنشور."),
                    Triple(Audience.FOLLOWERS, Icons.Default.People, "يظهر فقط للأشخاص الذين يتابعونك."),
                    Triple(Audience.ONLY_ME, Icons.Default.Lock, "يبقى هذا المنشور خاصاً بك وحدك.")
                )
                options.forEach { (option, icon, desc) ->
                    val selected = audience == option
                    Card(
                        onClick = {
                            viewModel.setAudience(option)
                            showAudienceSheet = false
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) colors.primary.copy(alpha = 0.12f)
                            else colors.surfaceVariant.copy(alpha = 0.42f)
                        ),
                        border = BorderStroke(
                            if (selected) 1.5.dp else 0.7.dp,
                            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (selected) colors.primary else colors.surfaceVariant,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(icon, null, tint = if (selected) colors.onPrimary else colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(audienceLabel(option), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            if (selected) Icon(Icons.Default.CheckCircle, null, tint = colors.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (active) tint.copy(alpha = 0.18f) else Color.Transparent,
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.35f),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
