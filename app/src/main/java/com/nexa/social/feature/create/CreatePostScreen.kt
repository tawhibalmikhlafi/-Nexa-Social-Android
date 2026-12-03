package com.nexa.social.feature.create

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessage
import com.nexa.social.domain.model.Audience
import com.nexa.social.ui.components.*
import com.nexa.social.ui.theme.NexaSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun extractHashtags(postText: String): List<String> =
    Regex("#([\\p{L}\\p{N}_]+)")
        .findAll(postText)
        .map { it.groupValues[1] }
        .distinctBy { it.lowercase() }
        .toList()

@OptIn(ExperimentalMaterial3Api::class)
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
    // Inherit the app-wide appearance and accent from NexaTheme settings.
    val colorScheme = MaterialTheme.colorScheme
    val NexaBackground = colorScheme.background
    val NexaSurface = colorScheme.surface
    val NexaSurfaceVariant = colorScheme.surfaceVariant
    val NexaPurple = colorScheme.primary
    val NexaLavender = colorScheme.tertiary
    val NexaText = colorScheme.onSurface
    val NexaMuted = colorScheme.onSurfaceVariant

    var text by rememberSaveable { mutableStateOf("") }
    var imageUris by remember { mutableStateOf(emptyList<String>()) }
    var prefilled by remember { mutableStateOf(false) }

    val mentionUsers by viewModel.mentionSuggestions.collectAsStateWithLifecycle()
    var showMentionSuggestions by remember { mutableStateOf(false) }

    val mentionQuery = if (showMentionSuggestions) {
        val lastAt = text.lastIndexOf('@')
        if (lastAt != -1) text.substring(lastAt + 1).trim() else ""
    } else ""

    val filteredUsers = mentionUsers

    LaunchedEffect(mentionQuery, showMentionSuggestions) {
        if (showMentionSuggestions && mentionQuery.isNotBlank()) {
            delay(250)
            viewModel.searchMentionUsers(mentionQuery)
        } else {
            viewModel.clearMentionSuggestions()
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
    val errorMessage = failureMessage(
        (status as? CreatePostStatus.Error)?.reason
    )
    val publishFailedFormat = stringResource(R.string.create_publish_failed_reason)
    val publishFailedMessage = errorMessage?.let { publishFailedFormat.format(it) }
    val isPublishing = publishing || status is CreatePostStatus.Published

    LaunchedEffect(status) {
        when (status) {
            CreatePostStatus.DraftSaved -> {
                snackbarHost?.showSnackbar(draftSavedMessage)
                viewModel.consumeStatus()
            }
            CreatePostStatus.Published -> {
                scope.launch { snackbarHost?.showSnackbar(publishedMessage) }
                delay(1600)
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

    CompositionLocalProvider(LocalLayoutDirection provides LocalLayoutDirection.current) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NexaBackground)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // الشريط العلوي
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(NexaSurface)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPublished) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = NexaLavender
                    )
                }

                Text(
                    text = "إنشاء منشور",
                    color = NexaText,
                    fontSize = 20.sp,
                    style = MaterialTheme.typography.titleLarge
                )

                Button(
                    onClick = {
                        viewModel.publish(text, imageUris, extractHashtags(text))
                    },
                    enabled = (text.isNotBlank() || imageUris.isNotEmpty()) && !isPublishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexaPurple,
                        disabledContainerColor = colorScheme.surfaceVariant
                    ),
                    shape = MaterialTheme.shapes.extraLarge,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("نشر", fontSize = 15.sp)
                }
            }

            if (!remoteMode) {
                LocalDataBanner(text = stringResource(R.string.notice_local_data_body))
            }

            // Compact author and audience selector: one place to change visibility.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(NexaSurface)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(
                        Brush.linearGradient(listOf(NexaPurple, NexaLavender))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "إنشاء منشور",
                    color = NexaText,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = {
                        val nextAudience = when (audience) {
                            Audience.PUBLIC_LOCAL -> Audience.FOLLOWERS
                            Audience.FOLLOWERS -> Audience.ONLY_ME
                            Audience.ONLY_ME -> Audience.PUBLIC_LOCAL
                        }
                        viewModel.setAudience(nextAudience)
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = NexaSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            when (audience) {
                                Audience.PUBLIC_LOCAL -> Icons.Default.Public
                                Audience.FOLLOWERS -> Icons.Default.People
                                Audience.ONLY_ME -> Icons.Default.Lock
                            },
                            contentDescription = null,
                            tint = NexaLavender,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(audienceLabel(audience), color = NexaText, fontSize = 12.sp)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "تغيير الجمهور", tint = NexaMuted, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // بطاقة كتابة المنشور
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                NexaSurface,
                                NexaSurfaceVariant
                            )
                        ),
                        MaterialTheme.shapes.large
                    )
                    .padding(12.dp)
            ) {
                if (showMentionSuggestions && filteredUsers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NexaSurfaceVariant, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredUsers.take(5).forEach { user ->
                            TextButton(onClick = {
                                text = text.substringBeforeLast("@") + "@${user.username} "
                                showMentionSuggestions = false
                            }) {
                                Text("@${user.username}", color = NexaLavender, fontSize = 13.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // A single compact image picker directly beside the writing field.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { pickImage() },
                        enabled = !isPublishing,
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NexaPurple.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "إرفاق صورة بالمنشور",
                            tint = NexaLavender,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        NexaTextField(
                            value = text,
                            onValueChange = { value ->
                                if (value.length <= 500) {
                                    text = value
                                    showMentionSuggestions = value.endsWith("@") ||
                                        (value.contains("@") && !value.endsWith(" "))
                                }
                            },
                            label = "ماذا في بالك؟...",
                            singleLine = false,
                            imeAction = ImeAction.Default
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { text += " 😊" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.SentimentSatisfied, contentDescription = "إيموجي", tint = NexaMuted, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                text += "@"
                                showMentionSuggestions = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.AlternateEmail, contentDescription = "إشارة", tint = NexaMuted, modifier = Modifier.size(20.dp))
                        }
                    }

                    Text(
                        "${text.length}/500",
                        color = NexaMuted,
                        fontSize = 12.sp
                    )
                }
            }

            // معاينة الصور المختارة
            if (imageUris.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("معاينة الصور", color = NexaText, style = MaterialTheme.typography.titleSmall)
                    Text("${imageUris.size} مرفق", color = NexaMuted, fontSize = 12.sp)
                }
            }
            imageUris.forEach { uri ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(NexaSurface)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexaCover(
                        seed = uri.hashCode().toLong(),
                        coverUri = uri,
                        height = 160.dp
                    )
                    TextButton(
                        onClick = { imageUris = imageUris - uri },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("إزالة الصورة", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }

            if (publishFailedMessage != null) {
                Text(
                    text = publishFailedMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (uploadProgress in 1..99) {
                Text(
                    text = stringResource(R.string.create_uploading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { uploadProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            NexaSecondaryButton(
                text = stringResource(R.string.create_save_draft),
                onClick = { viewModel.saveDraft(text, imageUris, extractHashtags(text)) },
                icon = Icons.Filled.Save,
                enabled = !isPublishing,
                modifier = Modifier.fillMaxWidth()
            )
        }


    }
}
