package com.nexa.social.feature.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.BuildConfig
import com.nexa.social.R
import com.nexa.social.core.common.LocaleManager
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.data.remote.SupabaseAuthDataSource
import com.nexa.social.domain.model.FeedType
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.isAccount
import com.nexa.social.feature.admin.NexaMfaScreen
import com.nexa.social.feature.admin.OwnerHelpdeskPanel
import com.nexa.social.feature.admin.OwnerOperationsPanel
import com.nexa.social.ui.components.LegalDialog
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    onNotificationSettings: () -> Unit,
    onSignedOut: () -> Unit,
    onPrivacy: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val videoAutoplay by viewModel.videoAutoplay.collectAsStateWithLifecycle()
    val dataSaver by viewModel.dataSaver.collectAsStateWithLifecycle()
    val reduceMotion by viewModel.reduceMotion.collectAsStateWithLifecycle()
    val fontScale by viewModel.fontScale.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val feedType by viewModel.feedType.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val action by viewModel.action.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(viewModel) { viewModel.refreshCacheSize() }

    LaunchedEffect(action) {
        when (action) {
            SettingsAction.RecreateForLanguage -> {
                viewModel.consumeAction()
                context.activity()?.recreate()
            }
            SettingsAction.SignedOut -> {
                viewModel.consumeAction()
                onSignedOut()
            }
            SettingsAction.CacheCleared, SettingsAction.CacheFailed,
            SettingsAction.LanguageFailed, SettingsAction.SignOutFailed -> {
                val message = when (action) {
                    SettingsAction.CacheCleared -> R.string.settings_cache_cleared
                    SettingsAction.CacheFailed -> R.string.settings_cache_failed
                    SettingsAction.LanguageFailed -> R.string.settings_language_failed
                    else -> R.string.settings_signout_failed
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                viewModel.consumeAction()
            }
            else -> Unit
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dialog by remember { mutableStateOf<String?>(null) }
    var showLanguage by remember { mutableStateOf(false) }
    var showFeedType by remember { mutableStateOf(false) }
    var showSignOut by remember { mutableStateOf(false) }
    var showClearCache by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showNexaHelpdesk by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf("") }

    val appContainer = rememberAppContainer()
    val ownerApi = appContainer.ownerAdminDataSource
    val mfaAuth = appContainer.authSession as? SupabaseAuthDataSource
    var mfaOpen by remember { mutableStateOf(false) }
    var mfaRevision by remember { mutableIntStateOf(0) }
    var staffRole by remember { mutableStateOf("") }
    var staffOpen by remember { mutableStateOf(false) }

    LaunchedEffect(session, ownerApi, mfaRevision) {
        staffRole = runCatching {
            ownerApi?.helpdeskOperation("staff_role")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
        }.getOrDefault("")
    }

    if (mfaOpen) {
        NexaMfaScreen(mfaAuth, onBack = { mfaOpen = false; mfaRevision++ }, onVerified = { mfaRevision++ })
        return
    }
    if (staffOpen && staffRole in setOf("SUPPORT", "REVIEWER")) {
        BackHandler { staffOpen = false }
        Column(Modifier.fillMaxSize()) {
            NexaTopBar(title = "مهام المشرف", onBack = { staffOpen = false })
            if (staffRole == "SUPPORT") OwnerHelpdeskPanel(ownerApi, true, Modifier.weight(1f).padding(12.dp))
            else OwnerOperationsPanel(ownerApi, 15, Modifier.weight(1f).padding(12.dp), reviewerOnly = true)
        }
        return
    }
    if (showNexaHelpdesk) {
        BackHandler { showNexaHelpdesk = false }
        Column(Modifier.fillMaxSize()) {
            NexaTopBar(title = "الدعم والاعتراضات", onBack = { showNexaHelpdesk = false })
            OwnerHelpdeskPanel(ownerApi, false, Modifier.weight(1f).padding(12.dp))
        }
        return
    }

    fun matches(vararg texts: String): Boolean =
        searchQuery.isBlank() || texts.any { it.contains(searchQuery, ignoreCase = true) }

    val editProfileTitle = stringResource(R.string.settings_edit_profile)
    val privacyTitle = stringResource(R.string.privacy_title)
    val appearanceTitle = stringResource(R.string.settings_appearance)
    val languageTitle = stringResource(R.string.settings_language)
    val notifTitle = stringResource(R.string.settings_notification_title)
    val videoTitle = stringResource(R.string.settings_video_autoplay)
    val dataSaverTitle = stringResource(R.string.settings_data_saver)
    val reduceMotionTitle = stringResource(R.string.settings_reduce_motion)
    val cacheTitle = stringResource(R.string.settings_clear_cache)
    val feedPrefTitle = stringResource(R.string.settings_feed_preference)
    val aboutTitle = stringResource(R.string.settings_about)
    val feedbackTitle = stringResource(R.string.settings_feedback)
    val policyTitle = stringResource(R.string.settings_privacy_policy)
    val termsTitle = stringResource(R.string.settings_terms)

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.settings_title), onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Instant Settings Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                singleLine = true,
                placeholder = { Text("ابحث في الإعدادات…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                    focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = colors.primary.copy(alpha = 0.45f)
                )
            )

            // Account & Privacy Group
            val showAccount = matches(editProfileTitle, "ملف", "حساب")
            val showPrivacy = matches(privacyTitle, "خصوصية", "حساب")
            val showMfa = mfaAuth != null && session.isAccount && matches("التحقق بخطوتين", "أمان", "مصادقة")
            val showStaff = staffRole in setOf("SUPPORT", "REVIEWER") && matches("مهام المشرف", "إشراف")
            if (showAccount || showPrivacy || showMfa || showStaff) {
                SettingsGroupCard(stringResource(R.string.settings_section_account)) {
                    if (showAccount) {
                        SettingsCardRow(Icons.Filled.AccountCircle, Color(0xFF6366F1), editProfileTitle, stringResource(R.string.settings_edit_profile_summary), onClick = onEditProfile)
                    }
                    if (showPrivacy) {
                        SettingsCardRow(Icons.Filled.Lock, Color(0xFF10B981), privacyTitle, stringResource(R.string.privacy_section_account_desc), onClick = onPrivacy)
                    }
                    if (showMfa) {
                        SettingsCardRow(Icons.Filled.Security, Color(0xFF0EA5E9), "التحقق بخطوتين", "إضافة تطبيق المصادقة أو تأكيد الجلسة الحالية", onClick = { mfaOpen = true })
                    }
                    if (showStaff) {
                        SettingsCardRow(Icons.Filled.Security, Color(0xFFF59E0B), "مهام المشرف", "الوصول المحدود بعد التحقق الثنائي", onClick = { staffOpen = true })
                    }
                }
            }

            // Preferences Group
            val showAppearance = matches(appearanceTitle, "مظهر", "لون", "داكن", "ثيم")
            val showLang = matches(languageTitle, "لغة", "عربي", "english")
            val showNotif = matches(notifTitle, "إشعارات", "تنبيه")
            val showFeed = matches(feedPrefTitle, "آخر الأخبار", "تفاعل", "منشورات")
            if (showAppearance || showLang || showNotif || showFeed) {
                SettingsGroupCard(stringResource(R.string.settings_section_preferences)) {
                    if (showAppearance) {
                        SettingsCardRow(Icons.Filled.DarkMode, Color(0xFF8B5CF6), appearanceTitle, stringResource(R.string.settings_appearance_summary), onClick = onAppearance)
                    }
                    if (showLang) {
                        SettingsCardRow(Icons.Filled.Language, Color(0xFF0EA5E9), languageTitle, languageLabel(language), onClick = if (action == null) ({ showLanguage = true }) else null)
                    }
                    if (showNotif) {
                        SettingsCardRow(Icons.Filled.Notifications, Color(0xFFEF4444), notifTitle, stringResource(R.string.settings_notification_summary), onClick = onNotificationSettings)
                    }
                    if (showFeed) {
                        SettingsCardRow(Icons.Filled.FilterList, Color(0xFFF59E0B), feedPrefTitle, feedTypeLabel(feedType), onClick = { showFeedType = true })
                    }
                }
            }

            // Media, Display & Storage Group
            val showVideo = matches(videoTitle, "فيديو", "تشغيل تلقائي")
            val showData = matches(dataSaverTitle, "بيانات", "توفير")
            val showMotion = matches(reduceMotionTitle, "حركة", "تقليل")
            val showFont = matches("حجم الخط", "خط")
            val showCache = matches(cacheTitle, "تخزين مؤقت", "مساحة", "كاش")
            if (showVideo || showData || showMotion || showFont || showCache) {
                SettingsGroupCard(stringResource(R.string.settings_section_media)) {
                    if (showVideo) {
                        SettingsCardRow(
                            Icons.Filled.Videocam, Color(0xFFEC4899), videoTitle, stringResource(R.string.settings_video_autoplay_summary),
                            trailing = { Switch(checked = videoAutoplay, onCheckedChange = viewModel::setVideoAutoplay) }
                        )
                    }
                    if (showData) {
                        SettingsCardRow(
                            Icons.Filled.DataSaverOn, Color(0xFF10B981), dataSaverTitle, stringResource(R.string.settings_data_saver_summary),
                            trailing = { Switch(checked = dataSaver, onCheckedChange = viewModel::setDataSaver) }
                        )
                    }
                    if (showMotion) {
                        SettingsCardRow(
                            Icons.Filled.MotionPhotosOff, Color(0xFF64748B), reduceMotionTitle, stringResource(R.string.settings_reduce_motion_summary),
                            trailing = { Switch(checked = reduceMotion, onCheckedChange = viewModel::setReduceMotion) }
                        )
                    }
                    if (showFont) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(shape = CircleShape, color = Color(0xFF6366F1).copy(alpha = 0.14f), modifier = Modifier.size(34.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.FormatSize, null, tint = Color(0xFF6366F1), modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(stringResource(R.string.settings_font_size, (fontScale * 100).toInt()), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = fontScale,
                                onValueChange = viewModel::setFontScale,
                                valueRange = 0.85f..1.30f,
                                steps = 8
                            )
                            Text(
                                text = "معاينة حجم النص داخل نيكسا",
                                fontSize = (14 * fontScale).sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (showCache) {
                        SettingsCardRow(
                            Icons.Filled.DeleteSweep, Color(0xFFF97316), cacheTitle,
                            stringResource(R.string.settings_cache_size, formatBytes(cacheSizeBytes)),
                            onClick = if (action == null) ({ showClearCache = true }) else null,
                            trailing = {
                                Surface(shape = RoundedCornerShape(50), color = colors.surfaceVariant) {
                                    Text(formatBytes(cacheSizeBytes), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        )
                    }
                }
            }

            // Support & Legal Group
            val showHelp = matches("الدعم", "اعتراض")
            val showFeedback = matches(feedbackTitle, "تواصل", "واتساب", "ملاحظات")
            val showAbout = matches(aboutTitle, "حول", "نيكسا")
            val showPolicy = matches(policyTitle, "سياسة", "خصوصية")
            val showTerms = matches(termsTitle, "شروط")
            if (showHelp || showFeedback || showAbout || showPolicy || showTerms) {
                SettingsGroupCard(stringResource(R.string.settings_section_information)) {
                    if (showHelp) {
                        SettingsCardRow(Icons.Filled.SupportAgent, Color(0xFF0EA5E9), "الدعم والاعتراضات داخل نيكسا", "متابعة الطلبات والردود والاعتراضات", onClick = { showNexaHelpdesk = true })
                    }
                    if (showFeedback) {
                        SettingsCardRow(Icons.Filled.Info, Color(0xFF22C55E), feedbackTitle, stringResource(R.string.settings_feedback_summary), onClick = { feedbackMessage = ""; showSupportDialog = true })
                    }
                    if (showAbout) {
                        SettingsCardRow(Icons.Filled.Info, Color(0xFF6366F1), aboutTitle, onClick = { dialog = "about" })
                    }
                    if (showPolicy) {
                        SettingsCardRow(Icons.Filled.Policy, Color(0xFF64748B), policyTitle, onClick = { dialog = "privacy" })
                    }
                    if (showTerms) {
                        SettingsCardRow(Icons.Filled.Gavel, Color(0xFF64748B), termsTitle, onClick = { dialog = "terms" })
                    }
                }
            }

            // Sign Out Card
            if ((session.isAccount || session is SessionState.Guest) && matches("تسجيل الخروج", "خروج")) {
                Surface(
                    onClick = { if (action == null) showSignOut = true },
                    shape = RoundedCornerShape(18.dp),
                    color = colors.errorContainer.copy(alpha = 0.28f),
                    border = BorderStroke(0.8.dp, colors.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(shape = CircleShape, color = colors.error.copy(alpha = 0.14f), modifier = Modifier.size(34.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Logout, null, tint = colors.error, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = if (session is SessionState.Guest) stringResource(R.string.settings_sign_out_guest)
                            else stringResource(R.string.settings_sign_out),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.error
                        )
                    }
                }
            }

            // Version Badge Footer
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(50), color = colors.surfaceVariant.copy(alpha = 0.55f)) {
                    Text(
                        text = "Nexa · ${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showFeedType) {
        ModalBottomSheet(onDismissRequest = { showFeedType = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_feed_preference), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                SheetChoiceRow(stringResource(R.string.settings_feed_latest), feedType == FeedType.LATEST) { viewModel.setFeedType(FeedType.LATEST); showFeedType = false }
                SheetChoiceRow(stringResource(R.string.settings_feed_engaging), feedType == FeedType.ENGAGING) { viewModel.setFeedType(FeedType.ENGAGING); showFeedType = false }
                SheetChoiceRow(stringResource(R.string.settings_feed_following), feedType == FeedType.FOLLOWING) { viewModel.setFeedType(FeedType.FOLLOWING); showFeedType = false }
                SheetChoiceRow(stringResource(R.string.settings_feed_worlds), feedType == FeedType.WORLDS) { viewModel.setFeedType(FeedType.WORLDS); showFeedType = false }
            }
        }
    }

    if (showLanguage) {
        ModalBottomSheet(onDismissRequest = { showLanguage = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                SheetChoiceRow(stringResource(R.string.settings_language_system), language == LocaleManager.SYSTEM) { viewModel.setLanguage(LocaleManager.SYSTEM); showLanguage = false }
                SheetChoiceRow(stringResource(R.string.settings_language_arabic), language == LocaleManager.ARABIC) { viewModel.setLanguage(LocaleManager.ARABIC); showLanguage = false }
                SheetChoiceRow(stringResource(R.string.settings_language_english), language == LocaleManager.ENGLISH) { viewModel.setLanguage(LocaleManager.ENGLISH); showLanguage = false }
            }
        }
    }

    if (showClearCache) {
        AlertDialog(
            onDismissRequest = { showClearCache = false },
            title = { Text(stringResource(R.string.settings_clear_cache)) },
            text = { Text(stringResource(R.string.settings_clear_cache_confirm, formatBytes(cacheSizeBytes))) },
            confirmButton = {
                Button(onClick = { showClearCache = false; viewModel.clearCache() }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCache = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showSignOut) {
        AlertDialog(
            onDismissRequest = { showSignOut = false },
            title = { Text(stringResource(R.string.settings_sign_out)) },
            text = { Text(stringResource(R.string.settings_sign_out_confirm)) },
            confirmButton = {
                TextButton(onClick = { viewModel.signOut(); showSignOut = false }) {
                    Text(stringResource(R.string.action_confirm), color = colors.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOut = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showSupportDialog) {
        ModalBottomSheet(onDismissRequest = { showSupportDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.settings_support_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.settings_support_intro), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        R.string.settings_support_preset_love,
                        R.string.settings_support_preset_suggestion,
                        R.string.settings_support_preset_problem,
                        R.string.settings_support_preset_feature
                    ).forEach { res ->
                        val preset = stringResource(res)
                        SuggestionChip(
                            onClick = { feedbackMessage = preset },
                            shape = RoundedCornerShape(50),
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = feedbackMessage,
                    onValueChange = { feedbackMessage = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    label = { Text(stringResource(R.string.settings_support_message_label)) },
                    placeholder = { Text(stringResource(R.string.settings_support_message_hint)) },
                    minLines = 3,
                    maxLines = 5
                )
                Text(stringResource(R.string.settings_support_whatsapp_number), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                Button(
                    enabled = feedbackMessage.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = {
                        val message = feedbackMessage.trim()
                        val url = "https://wa.me/967772738520?text=${Uri.encode(message)}"
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            Toast.makeText(context, context.getString(R.string.settings_support_open_error), Toast.LENGTH_LONG).show()
                        }
                        showSupportDialog = false
                    }
                ) {
                    Text(stringResource(R.string.settings_support_send_whatsapp), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    dialog?.let { which ->
        when (which) {
            "about" -> LegalDialog(stringResource(R.string.settings_about), stringResource(R.string.settings_about_body)) { dialog = null }
            "privacy" -> LegalDialog(stringResource(R.string.settings_privacy_policy), stringResource(R.string.settings_privacy_policy_body)) { dialog = null }
            "terms" -> LegalDialog(stringResource(R.string.settings_terms), stringResource(R.string.settings_terms_body)) { dialog = null }
        }
    }
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.34f)),
            border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f))
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsCardRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = iconTint.copy(alpha = 0.14f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) trailing()
        else if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SheetChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onSelect,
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            if (selected) Icon(Icons.Filled.CheckCircle, null, tint = colors.primary)
        }
    }
}

@Composable
private fun feedTypeLabel(type: FeedType): String = when (type) {
    FeedType.LATEST -> stringResource(R.string.settings_feed_latest)
    FeedType.ENGAGING -> stringResource(R.string.settings_feed_engaging)
    FeedType.FOLLOWING -> stringResource(R.string.settings_feed_following)
    FeedType.WORLDS -> stringResource(R.string.settings_feed_worlds)
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "${bytes} B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun languageLabel(tag: String): String = when (tag) {
    LocaleManager.ARABIC -> stringResource(R.string.settings_language_arabic)
    LocaleManager.ENGLISH -> stringResource(R.string.settings_language_english)
    else -> stringResource(R.string.settings_language_system)
}

@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = NexaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = NexaSpacing.md)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) trailing() else if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private tailrec fun Context.activity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
