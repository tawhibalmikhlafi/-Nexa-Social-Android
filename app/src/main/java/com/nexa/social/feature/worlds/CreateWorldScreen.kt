package com.nexa.social.feature.worlds

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.ui.LocalSnackbarHostState
import com.nexa.social.core.ui.failureMessageRes
import com.nexa.social.domain.model.CommunityCategory
import com.nexa.social.domain.model.WorldPrivacy
import com.nexa.social.ui.components.NexaConfirmDialog
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.launch

/** A connected world creator: live preview, validated fields and a sticky publish action. */
@Composable
fun CreateWorldScreen(
    communityId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: CreateWorldViewModel = viewModel(
        key = "world-editor-" + (communityId ?: "new"),
        factory = CreateWorldViewModel.factory(communityId)
    )
) {
    val existing by viewModel.existing.collectAsStateWithLifecycle()
    val loading by viewModel.isLoading.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(communityId) { mutableStateOf("") }
    var description by rememberSaveable(communityId) { mutableStateOf("") }
    var category by rememberSaveable(communityId) { mutableStateOf(CommunityCategory.OTHER) }
    var privacy by rememberSaveable(communityId) { mutableStateOf(WorldPrivacy.PUBLIC_LISTED) }
    var rulesText by rememberSaveable(communityId) { mutableStateOf("") }
    var pickedCover by rememberSaveable(communityId) { mutableStateOf<String?>(null) }
    var coverRemoved by rememberSaveable(communityId) { mutableStateOf(false) }
    var prefilled by rememberSaveable(communityId) { mutableStateOf(false) }
    var touched by rememberSaveable(communityId) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val pickCover = com.nexa.social.ui.components.rememberImagePicker { uri ->
        if (uri != null) {
            pickedCover = uri.toString()
            coverRemoved = false
        }
    }
    LaunchedEffect(existing?.id) {
        existing?.let { world ->
            if (!prefilled) {
                name = world.name
                description = world.description
                category = world.category
                privacy = world.privacy
                rulesText = world.rules.joinToString("\n")
                prefilled = true
            }
        }
    }

    val editing = viewModel.isEditing
    val canEdit = !editing || viewModel.canEdit(existing)
    val photoAllowed = privacy != WorldPrivacy.PRIVATE
    val previewPhoto = if (!photoAllowed || coverRemoved) null else pickedCover ?: existing?.coverUri
    val rules = WorldFormValidation.parseRules(rulesText)
    val nameError = WorldFormValidation.nameError(name)
    val rulesError = WorldFormValidation.rulesError(rulesText)
    val valid = WorldFormValidation.canSubmit(name, description, rulesText)
    val savedMessage = stringResource(R.string.world_saved)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        NexaTopBar(
            title = if (editing) "تعديل العالم" else "إنشاء عالم",
            onBack = onBack
        )

        if (editing && loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (editing && !canEdit) {
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Lock, null, modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.primary)
                    Text("لا يمكن تعديل هذا العالم",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Text("قد لا تملك الصلاحية أو تعذر تحميل العالم.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onBack) { Text("رجوع") }
                }
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    if (editing) "اجعل عالمك أقرب إلى فكرتك" else "عالمك يبدأ من هنا",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "صمّم مجتمعك، اختر خصوصيته، وابدأ مشاركة اهتماماتك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    Modifier.fillMaxWidth().height(185.dp).clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(
                            listOf(Color(0xFF352363), Color(0xFF9868EC), Color(0xFF261A56))
                        ))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            RoundedCornerShape(22.dp))
                ) {
                    if (previewPhoto != null) {
                        AsyncImage(
                            model = previewPhoto,
                            contentDescription = "معاينة غلاف العالم",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        listOf(Color(0x35100A27), Color.Transparent, Color(0xDC110A2C))
                    )))
                    Row(
                        Modifier.align(Alignment.TopStart).padding(11.dp)
                            .clip(RoundedCornerShape(40.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Visibility, null, tint = Color.White,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("معاينة العالم", color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold)
                    }
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(name.trim().ifBlank { "اسم عالمك الجديد" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(description.trim().ifBlank { "مكان يجمع أصحاب الاهتمامات المشتركة" },
                            color = Color.White.copy(alpha = 0.96f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(categoryLabel(category) + "  •  " + privacyShortLabel(privacy),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold)
                    }
                }

                if (photoAllowed) {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = pickCover, enabled = !saving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (previewPhoto == null) "إضافة غلاف" else "تغيير الغلاف",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (previewPhoto != null) {
                            TextButton(
                                onClick = {
                                    pickedCover = null
                                    coverRemoved = true
                                }, enabled = !saving
                            ) {
                                Icon(Icons.Filled.Close, null,
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.error)
                                Text("إزالة", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Shield, null,
                            tint = MaterialTheme.colorScheme.primary)
                        Text("العالم الخاص يستخدم غلافًا افتراضيًا لحماية خصوصية الصور.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }

                WorldFieldSection("تفاصيل العالم", "اسم واضح ووصف يساعدان الناس على اكتشاف عالمك") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(WorldFormValidation.NAME_MAX) },
                        label = { Text("اسم العالم *") },
                        placeholder = { Text("مثال: مجتمع المبدعين") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        isError = touched && nameError != null,
                        supportingText = {
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (touched && nameError != null) nameError
                                    else "ثلاثة أحرف على الأقل",
                                    color = if (touched && nameError != null)
                                        MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(name.length.toString() + "/100")
                            }
                        }
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it.take(WorldFormValidation.DESCRIPTION_MAX)
                        },
                        label = { Text("وصف العالم") },
                        placeholder = { Text("ماذا سيتعلم أو يشارك الأعضاء هنا؟") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        supportingText = { Text(description.length.toString() + "/3000") }
                    )
                }

                WorldFieldSection("تصنيف العالم", "حدد المجال الأقرب إلى فكرة المجتمع") {
                    CommunityCategory.entries.chunked(4).forEach { group ->
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            group.forEach { option ->
                                val selected = option == category
                                Surface(
                                    modifier = Modifier.weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .clickable(enabled = !saving) { category = option },
                                    color = if (selected)
                                        MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(13.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Column(
                                        Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(categoryEmoji(option),
                                            style = MaterialTheme.typography.titleMedium)
                                        Text(categoryLabel(option),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold
                                            else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1)
                                    }
                                }
                            }
                            repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                WorldFieldSection("الخصوصية", "اختر من يستطيع اكتشاف العالم أو مشاهدة محتواه") {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        WorldPrivacy.entries.forEach { option ->
                            val selected = option == privacy
                            Surface(
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(13.dp))
                                    .clickable(enabled = !saving) { privacy = option },
                                shape = RoundedCornerShape(13.dp),
                                color = if (selected)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(
                                    Modifier.padding(vertical = 12.dp, horizontal = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        when (option) {
                                            WorldPrivacy.PRIVATE -> Icons.Filled.Lock
                                            WorldPrivacy.PUBLIC_UNLISTED -> Icons.Filled.Shield
                                            WorldPrivacy.PUBLIC_LISTED -> Icons.Filled.Public
                                        },
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(privacyShortLabel(option),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Info, null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp))
                        Text(privacyDescription(privacy),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                WorldFieldSection("قواعد المجتمع", "اختيارية؛ اكتب كل قاعدة في سطر منفصل") {
                    OutlinedTextField(
                        value = rulesText,
                        onValueChange = { rulesText = it.take(2800) },
                        label = { Text("القواعد") },
                        placeholder = { Text("احترام الأعضاء\nعدم نشر المحتوى المسيء") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        isError = touched && rulesError != null,
                        supportingText = {
                            Text(rulesError ?: rules.size.toString() + " من 12 قاعدة",
                                color = if (rulesError != null) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    )
                }

                if (editing) {
                    OutlinedButton(
                        onClick = { showDelete = true }, enabled = !saving && !deleting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Text("حذف العالم نهائيًا",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.CheckCircle, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp))
                    Text(
                        if (editing) "حفظ تغييراتك" else "جاهز لإنشاء عالمك؟",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !saving && !deleting,
                        onClick = {
                            touched = true
                            if (!valid) {
                                scope.launch {
                                    snackbar?.showSnackbar(
                                        nameError ?: rulesError ?: "تحقق من بيانات العالم"
                                    )
                                }
                            } else {
                                saving = true
                                viewModel.submit(
                                    name.trim(), description.trim(), category, privacy, rules,
                                    if (photoAllowed) pickedCover else null,
                                    photoAllowed && coverRemoved
                                ) { reason, id, coverFailed ->
                                    saving = false
                                    if (reason == null && id != null) {
                                        scope.launch {
                                            snackbar?.showSnackbar(
                                                if (coverFailed)
                                                    "حُفظ العالم لكن تعذر تحديث الغلاف"
                                                else savedMessage
                                            )
                                        }
                                        onSaved(id)
                                    } else {
                                        scope.launch {
                                            snackbar?.showSnackbar(
                                                if (reason != null)
                                                    context.getString(failureMessageRes(reason))
                                                else "تعذر حفظ العالم؛ تحقق من الاتصال"
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (saving) CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        ) else Icon(Icons.Filled.Save, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(if (saving) "جارٍ الحفظ…" else if (editing) "حفظ" else "إنشاء",
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDelete) {
        NexaConfirmDialog(
            title = stringResource(R.string.world_delete_title),
            message = stringResource(R.string.world_delete_confirm),
            destructive = true,
            onConfirm = {
                showDelete = false
                deleting = true
                viewModel.delete { success ->
                    deleting = false
                    if (success) {
                        scope.launch {
                            snackbar?.showSnackbar(
                                context.getString(R.string.world_deleted)
                            )
                        }
                        onBack()
                    } else {
                        scope.launch {
                            snackbar?.showSnackbar("تعذر حذف العالم؛ حاول مجددًا")
                        }
                    }
                }
            },
            onDismiss = { showDelete = false }
        )
    }
}

@Composable
private fun WorldFieldSection(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)
        )
    ) {
        Column(Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

private fun privacyShortLabel(privacy: WorldPrivacy): String = when (privacy) {
    WorldPrivacy.PUBLIC_LISTED -> "عام"
    WorldPrivacy.PUBLIC_UNLISTED -> "غير مدرج"
    WorldPrivacy.PRIVATE -> "خاص"
}

private fun privacyDescription(privacy: WorldPrivacy): String = when (privacy) {
    WorldPrivacy.PUBLIC_LISTED ->
        "يمكن للمستخدمين المسجلين العثور على العالم والانضمام إليه ومشاهدة منشوراته."
    WorldPrivacy.PUBLIC_UNLISTED ->
        "لا يظهر في الاكتشاف، لكن يمكن فتحه من الرابط والانضمام إليه."
    WorldPrivacy.PRIVATE ->
        "المنشورات والمساحات للأعضاء المقبولين فقط، وتُدار الطلبات من صفحة العالم."
}

private fun categoryEmoji(category: CommunityCategory): String = when (category) {
    CommunityCategory.GAMING -> "🎮"
    CommunityCategory.TECH -> "💻"
    CommunityCategory.EDUCATION -> "📚"
    CommunityCategory.CREATIVE -> "🎨"
    CommunityCategory.BUSINESS -> "💼"
    CommunityCategory.LOCAL -> "📍"
    CommunityCategory.OTHER -> "🌐"
}
