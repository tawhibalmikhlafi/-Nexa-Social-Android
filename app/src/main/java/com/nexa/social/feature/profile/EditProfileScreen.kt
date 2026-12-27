package com.nexa.social.feature.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.rememberRemoteMode
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaCover
import com.nexa.social.ui.components.NexaTextField
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.rememberImagePicker
import com.nexa.social.ui.theme.NexaSpacing
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SKILL_SUGGESTIONS = listOf("التصميم", "البرمجة", "التصوير", "الكتابة", "التسويق", "مونتاج")
private val HOBBY_SUGGESTIONS = listOf("القراءة", "السفر", "الرياضة", "الألعاب", "القهوة", "التقنية")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    viewModel: EditProfileViewModel = viewModel(factory = EditProfileViewModel.Factory)
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val coverPostFailed by viewModel.coverPostFailed.collectAsStateWithLifecycle()

    val remoteMode = rememberRemoteMode()
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val savedMessage = stringResource(R.string.edit_profile_saved)
    val photoSavedMessage = stringResource(R.string.edit_profile_photo_saved)
    val coverSavedMessage = stringResource(R.string.edit_profile_cover_saved)

    var displayName by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var website by rememberSaveable { mutableStateOf("") }
    var confirmExit by remember { mutableStateOf(false) }
    var available by remember { mutableStateOf<Boolean?>(null) }
    var placeOfOrigin by rememberSaveable { mutableStateOf("") }
    var currentResidence by rememberSaveable { mutableStateOf("") }
    var birthDate by rememberSaveable { mutableStateOf<String?>(null) }
    var skills by remember { mutableStateOf(emptyList<String>()) }
    var hobbies by remember { mutableStateOf(emptyList<String>()) }
    var showBirthDatePicker by remember { mutableStateOf(false) }
    var avatarUri by rememberSaveable { mutableStateOf<String?>(null) }
    var coverUri by rememberSaveable { mutableStateOf<String?>(null) }
    var originalAvatarUri by rememberSaveable { mutableStateOf<String?>(null) }
    var originalCoverUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showCoverMenu by remember { mutableStateOf(false) }
    var showAvatarMenu by remember { mutableStateOf(false) }
    var showCoverPreview by remember { mutableStateOf(false) }
    var coverPreviewPage by remember { mutableStateOf(0) }
    var shareCoverToProfile by rememberSaveable { mutableStateOf(false) }
    var coverCaption by rememberSaveable { mutableStateOf("") }
    var coverSelectedForPost by rememberSaveable { mutableStateOf(false) }
    var prefilled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(user) {
        val current = user
        if (!prefilled && current != null) {
            displayName = current.displayName
            username = current.username
            bio = current.bio
            city = current.city.orEmpty()
            website = current.website.orEmpty()
            placeOfOrigin = current.placeOfOrigin.orEmpty()
            currentResidence = current.currentResidence.orEmpty()
            birthDate = current.birthDate
            skills = current.skills.orEmpty()
            hobbies = current.hobbies.orEmpty()
            avatarUri = current.avatarUri
            coverUri = current.coverUri
            originalAvatarUri = current.avatarUri
            originalCoverUri = current.coverUri
            prefilled = true
        }
    }

    LaunchedEffect(saved) {
        if (saved) {
            val message = when {
                coverPostFailed -> "تم حفظ الملف، ولكن تعذر نشر الغلاف كمنشور"
                avatarUri != originalAvatarUri -> photoSavedMessage
                coverUri != originalCoverUri -> coverSavedMessage
                else -> savedMessage
            }
            scope.launch { snackbarHost?.showSnackbar(message) }
            delay(1400)
            viewModel.consumeSaved()
            onBack()
        }
    }

    val errorMessage = error?.let { stringResource(it) }
    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            snackbarHost?.showSnackbar(errorMessage)
            viewModel.consumeError()
        }
    }

    val dirty = user?.let { u ->
        displayName != u.displayName ||
            username != u.username ||
            bio != u.bio ||
            city != u.city.orEmpty() ||
            website != u.website.orEmpty() ||
            avatarUri != u.avatarUri ||
            coverUri != u.coverUri ||
            placeOfOrigin != u.placeOfOrigin.orEmpty() ||
            currentResidence != u.currentResidence.orEmpty() ||
            birthDate != u.birthDate ||
            skills != u.skills.orEmpty() ||
            hobbies != u.hobbies.orEmpty()
    } == true

    val websiteValid = website.isBlank() || website.trim().startsWith("https://")
    val liveChecks = listOf(
        displayName.isNotBlank(),
        !avatarUri.isNullOrBlank(),
        !coverUri.isNullOrBlank(),
        bio.isNotBlank(),
        city.isNotBlank(),
        !birthDate.isNullOrBlank(),
        skills.isNotEmpty(),
        hobbies.isNotEmpty()
    )
    val liveCompletionDone = liveChecks.count { it }
    val liveCompletionPercent = (liveCompletionDone * 100) / liveChecks.size

    val exit: () -> Unit = {
        if (!saving) {
            if (prefilled && dirty && !saved) confirmExit = true else onBack()
        }
    }
    BackHandler(enabled = true) { exit() }

    LaunchedEffect(username) {
        available = null
        if (username.isNotBlank()) {
            delay(350)
            available = viewModel.usernameAvailable(username)
        }
    }

    var cropTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var cropCover by rememberSaveable { mutableStateOf(false) }
    val pickAvatar = rememberImagePicker { uri ->
        uri?.let { cropCover = false; cropTarget = it.toString() }
    }
    val pickCover = rememberImagePicker { uri ->
        uri?.let { cropCover = true; cropTarget = it.toString() }
    }

    cropTarget?.let { uri ->
        ProfileCropDialog(
            uri = uri,
            cover = cropCover,
            onDismiss = { cropTarget = null },
            onSave = { result ->
                if (cropCover) {
                    coverUri = result
                    coverSelectedForPost = true
                    shareCoverToProfile = false
                    coverCaption = ""
                } else {
                    avatarUri = result
                }
                cropTarget = null
            }
        )
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("تعديلات غير محفوظة") },
            text = { Text("لديك تغييرات لم تُحفظ بعد. هل تريد الخروج دون حفظها؟") },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; onBack() }) {
                    Text("خروج دون حفظ", color = colors.error)
                }
            },
            dismissButton = {
                Button(onClick = { confirmExit = false }) { Text("متابعة التعديل") }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        containerColor = colors.background,
        topBar = {
            NexaTopBar(
                title = stringResource(R.string.edit_profile_title),
                onBack = exit
            )
        },
        bottomBar = {
            Surface(
                color = colors.surface,
                shadowElevation = 6.dp,
                tonalElevation = 2.dp
            ) {
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                    if (saving && uploadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { uploadProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (saving) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (saving && uploadProgress in 1..99) {
                            Text(
                                text = stringResource(R.string.edit_profile_upload_progress, uploadProgress),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        } else if (dirty) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colors.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "تعديلات غير محفوظة",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        Button(
                            enabled = displayName.isNotBlank() && !saving && !saved && available != false && websiteValid,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            onClick = {
                                viewModel.save(
                                    displayName = displayName,
                                    username = username,
                                    bio = bio,
                                    avatarUri = avatarUri,
                                    coverUri = coverUri,
                                    shareCoverToProfile = shareCoverToProfile,
                                    coverCaption = coverCaption,
                                    placeOfOrigin = placeOfOrigin,
                                    currentResidence = currentResidence,
                                    birthDate = birthDate,
                                    skills = skills,
                                    hobbies = hobbies,
                                    city = city,
                                    website = website
                                )
                            }
                        ) {
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ الحفظ…", fontWeight = FontWeight.Bold)
                            } else {
                                Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold)
                            }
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Overlapping Cover + Avatar Live Hero Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) {
                NexaCover(
                    seed = (user?.id ?: "cover").hashCode().toLong(),
                    coverUri = coverUri,
                    height = 166.dp,
                    corner = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp)
                        .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f))))
                )
                // Cover Camera Menu Button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Surface(
                        onClick = { showCoverMenu = true },
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.56f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.CameraAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("تغيير الغلاف", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    DropdownMenu(expanded = showCoverMenu, onDismissRequest = { showCoverMenu = false }) {
                        if (!coverUri.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("عرض الصورة") },
                                leadingIcon = { Icon(Icons.Filled.Visibility, null) },
                                onClick = { showCoverMenu = false; coverPreviewPage = 0; showCoverPreview = true }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (coverUri.isNullOrBlank()) "إضافة غلاف" else "تغيير الغلاف") },
                            leadingIcon = { Icon(Icons.Filled.AddPhotoAlternate, null) },
                            onClick = { showCoverMenu = false; pickCover() }
                        )
                        if (!coverUri.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("حذف الغلاف", color = colors.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = colors.error) },
                                onClick = {
                                    showCoverMenu = false
                                    coverUri = null
                                    coverSelectedForPost = false
                                    shareCoverToProfile = false
                                    coverCaption = ""
                                }
                            )
                        }
                    }
                }

                // Overlapping Avatar + Camera Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp)
                        .size(100.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(colors.background)
                            .border(3.dp, colors.background, CircleShape)
                            .clickable { showAvatarMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        NexaAvatar(
                            displayName = displayName.ifBlank { "N" },
                            avatarUri = avatarUri,
                            size = 94.dp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .border(2.dp, colors.background, CircleShape)
                            .clickable { showAvatarMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "تغيير الصورة الشخصية", tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = showAvatarMenu, onDismissRequest = { showAvatarMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_profile_pick_image)) },
                            leadingIcon = { Icon(Icons.Filled.AddPhotoAlternate, null) },
                            onClick = { showAvatarMenu = false; pickAvatar() }
                        )
                        if (!avatarUri.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit_profile_remove_image), color = colors.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = colors.error) },
                                onClick = { showAvatarMenu = false; avatarUri = null }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Completion Indicator
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.40f),
                    border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("اكتمال الملف الشخصي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "$liveCompletionPercent٪",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (liveCompletionPercent == 100) Color(0xFF10B981) else colors.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { liveCompletionDone / liveChecks.size.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                            color = if (liveCompletionPercent == 100) Color(0xFF10B981) else colors.primary,
                            trackColor = colors.surfaceVariant
                        )
                    }
                }

                // Optional Publish New Cover as Post
                if (coverSelectedForPost && coverUri != null) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.primary.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = shareCoverToProfile, onCheckedChange = { shareCoverToProfile = it })
                                Column(Modifier.weight(1f)) {
                                    Text("مشاركة الصورة في الملف الشخصي", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("عند التفعيل ستُحفظ كغلاف وتُنشر أيضاً كمنشور", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                            if (shareCoverToProfile) {
                                NexaTextField(
                                    value = coverCaption,
                                    onValueChange = { coverCaption = it },
                                    label = "اكتب نصاً مع الصورة (اختياري)",
                                    singleLine = false,
                                    imeAction = ImeAction.Default
                                )
                            }
                        }
                    }
                }

                // Section 1: Identity & Bio
                EditSectionCard("الهوية والنبذة", Icons.Filled.Person) {
                    NexaTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = stringResource(R.string.label_display_name)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexaTextField(
                            value = bio,
                            onValueChange = { bio = it.take(250) },
                            label = stringResource(R.string.edit_profile_bio),
                            singleLine = false,
                            imeAction = ImeAction.Default
                        )
                        Text(
                            text = "${bio.length} / 250",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }

                // Section 2: Username & Links
                EditSectionCard("اسم المستخدم والروابط", Icons.Filled.AlternateEmail) {
                    NexaTextField(
                        value = username,
                        onValueChange = {
                            username = it.removePrefix("@").filter { ch ->
                                ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_'
                            }.take(20)
                        },
                        label = stringResource(R.string.label_username),
                        singleLine = true,
                        imeAction = ImeAction.Next
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        when (available) {
                            true -> {
                                Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                                Text("اسم المستخدم متاح", style = MaterialTheme.typography.labelSmall, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                            }
                            false -> {
                                Icon(Icons.Filled.Error, null, tint = colors.error, modifier = Modifier.size(16.dp))
                                Text("اسم المستخدم غير متاح أو غير صالح", style = MaterialTheme.typography.labelSmall, color = colors.error, fontWeight = FontWeight.SemiBold)
                            }
                            null -> {
                                Text(stringResource(R.string.edit_profile_username_hint), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.outlineVariant.copy(alpha = 0.35f))

                    NexaTextField(value = city, onValueChange = { city = it.take(60) }, label = "المدينة")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexaTextField(value = website, onValueChange = { website = it.trim().take(200) }, label = "الموقع الإلكتروني (https://)")
                        if (!websiteValid) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Language, null, tint = colors.error, modifier = Modifier.size(14.dp))
                                Text("يجب أن يبدأ الرابط بـ https://", style = MaterialTheme.typography.labelSmall, color = colors.error)
                            }
                        }
                    }
                }

                // Section 3: Personal Info
                EditSectionCard("معلومات عنك", Icons.Filled.LocationOn) {
                    Text(
                        "أضف تفاصيل تساعد الآخرين على التعرف عليك. يمكنك ترك أي حقل فارغاً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    NexaTextField(value = placeOfOrigin, onValueChange = { placeOfOrigin = it.take(80) }, label = "مكان المنشأ")
                    NexaTextField(value = currentResidence, onValueChange = { currentResidence = it.take(80) }, label = "مكان الإقامة الحالية")
                    OutlinedButton(
                        onClick = { showBirthDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Cake, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            birthDate?.let {
                                runCatching {
                                    LocalDate.parse(it).format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale("ar")))
                                }.getOrDefault(it)
                            } ?: "اختيار تاريخ الميلاد"
                        )
                    }
                    if (birthDate != null) {
                        TextButton(onClick = { birthDate = null }) {
                            Text("إزالة تاريخ الميلاد", color = colors.error)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarMonth, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("تاريخ الانضمام", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(
                                user?.createdAt?.takeIf { it > 0L }?.let {
                                    SimpleDateFormat("dd MMMM yyyy", Locale("ar")).format(Date(it))
                                } ?: "سيظهر بعد إنشاء الحساب",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.12f)) {
                            Text("تلقائي", style = MaterialTheme.typography.labelSmall, color = colors.primary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }

                // Section 4: Skills & Hobbies with Quick Suggestions
                ProfileTagEditor(
                    title = "المهارات",
                    placeholder = "مثلاً: التصميم، البرمجة",
                    items = skills,
                    suggestions = SKILL_SUGGESTIONS,
                    onAdd = { value -> skills = (skills + value).distinct() },
                    onRemove = { value -> skills = skills - value },
                    icon = Icons.Filled.Star
                )
                ProfileTagEditor(
                    title = "الهوايات",
                    placeholder = "مثلاً: القراءة، التصوير",
                    items = hobbies,
                    suggestions = HOBBY_SUGGESTIONS,
                    onAdd = { value -> hobbies = (hobbies + value).distinct() },
                    onRemove = { value -> hobbies = hobbies - value },
                    icon = Icons.Filled.Favorite
                )

                if (!remoteMode) {
                    LocalDataBanner(text = stringResource(R.string.notice_local_account))
                }
            }
        }
    }

    if (showCoverPreview && !coverUri.isNullOrBlank()) {
        val previewUris = listOfNotNull(coverUri, originalCoverUri?.takeIf { it != coverUri })
        val displayedCover = previewUris.getOrNull(coverPreviewPage.coerceIn(0, previewUris.lastIndex)) ?: coverUri
        var horizontalDrag by remember(showCoverPreview) { mutableStateOf(0f) }
        Dialog(onDismissRequest = { showCoverPreview = false }) {
            Surface(shape = RoundedCornerShape(22.dp), color = colors.surface) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(
                        model = displayedCover,
                        contentDescription = if (coverPreviewPage == 0) "الغلاف الحالي المختار" else "الغلاف السابق",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(previewUris) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { _, dragAmount -> horizontalDrag += dragAmount },
                                    onDragEnd = {
                                        if (horizontalDrag < -50f && previewUris.size > 1) coverPreviewPage = 1
                                        else if (horizontalDrag > 50f) coverPreviewPage = 0
                                        horizontalDrag = 0f
                                    },
                                    onDragCancel = { horizontalDrag = 0f }
                                )
                            },
                        contentScale = ContentScale.Fit
                    )
                    if (previewUris.size > 1) {
                        Text(
                            text = if (coverPreviewPage == 0) "الغلاف الجديد  •  اسحب لعرض السابق" else "الغلاف السابق  •  اسحب للعودة للجديد",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showCoverPreview = false }, modifier = Modifier.align(Alignment.End)) {
                        Text("إغلاق")
                    }
                }
            }
        }
    }

    if (showBirthDatePicker) {
        ProfileDatePickerDialog(
            title = "تاريخ الميلاد",
            selectedDate = birthDate,
            onDismiss = { showBirthDatePicker = false },
            onSelect = { selected ->
                birthDate = selected
                showBirthDatePicker = false
            }
        )
    }
}

@Composable
private fun EditSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.34f)),
        border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    }
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileDatePickerDialog(
    title: String,
    selectedDate: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val initialMillis = remember(selectedDate) {
        selectedDate?.let {
            runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        }
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { millis ->
                    onSelect(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                } ?: onDismiss()
            }) { Text("تأكيد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    ) {
        DatePicker(state = pickerState, title = { Text(title, modifier = Modifier.padding(NexaSpacing.md)) })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileTagEditor(
    title: String,
    placeholder: String,
    items: List<String>,
    suggestions: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    icon: ImageVector
) {
    var input by rememberSaveable(title) { mutableStateOf("") }
    EditSectionCard(title, icon) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(40) },
                modifier = Modifier.weight(1f),
                placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            FilledIconButton(
                onClick = {
                    val value = input.trim()
                    if (value.isNotBlank() && items.none { it.equals(value, ignoreCase = true) }) onAdd(value)
                    input = ""
                },
                enabled = input.isNotBlank()
            ) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة")
            }
        }
        val remainingSuggestions = suggestions.filter { s -> items.none { it.equals(s, ignoreCase = true) } }
        if (remainingSuggestions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                remainingSuggestions.forEach { suggestion ->
                    SuggestionChip(
                        onClick = { onAdd(suggestion) },
                        shape = RoundedCornerShape(50),
                        label = { Text("+ $suggestion", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
        if (items.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { item ->
                    AssistChip(
                        onClick = { onRemove(item) },
                        shape = RoundedCornerShape(50),
                        label = { Text("$item  ×", fontWeight = FontWeight.Medium) }
                    )
                }
            }
        }
    }
}
