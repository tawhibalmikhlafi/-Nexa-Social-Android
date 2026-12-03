package com.nexa.social.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.BuildConfig
import com.nexa.social.R
import com.nexa.social.core.common.LocaleManager
import com.nexa.social.domain.model.SessionState
import com.nexa.social.domain.model.FeedType
import com.nexa.social.domain.model.isAccount
import com.nexa.social.ui.components.LegalDialog
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.theme.NexaSpacing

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

    var dialog by remember { mutableStateOf<String?>(null) }
    var showLanguage by remember { mutableStateOf(false) }
    var showFeedType by remember { mutableStateOf(false) }
    var showSignOut by remember { mutableStateOf(false) }
    var showClearCache by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showNexaHelpdesk by remember { mutableStateOf(false) }
    val appContainer = com.nexa.social.core.ui.rememberAppContainer()
    val ownerApi = appContainer.ownerAdminDataSource
    val mfaAuth = appContainer.authSession as? com.nexa.social.data.remote.SupabaseAuthDataSource
    var mfaOpen by remember { mutableStateOf(false) }
    var mfaRevision by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var staffRole by remember { mutableStateOf("") }
    var staffOpen by remember { mutableStateOf(false) }
    LaunchedEffect(session, ownerApi, mfaRevision) { staffRole = runCatching { ownerApi?.helpdeskOperation("staff_role")?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("") }
    if (mfaOpen) {
        com.nexa.social.feature.admin.NexaMfaScreen(mfaAuth, onBack = { mfaOpen = false; mfaRevision++ }, onVerified = { mfaRevision++ })
        return
    }
    if (staffOpen && staffRole in setOf("SUPPORT","REVIEWER")) {
        androidx.activity.compose.BackHandler { staffOpen = false }
        Column(Modifier.fillMaxSize()) {
            NexaTopBar(title = "مهام المشرف", onBack = { staffOpen = false })
            if (staffRole == "SUPPORT") com.nexa.social.feature.admin.OwnerHelpdeskPanel(ownerApi, true, Modifier.weight(1f).padding(12.dp))
            else com.nexa.social.feature.admin.OwnerOperationsPanel(ownerApi, 15, Modifier.weight(1f).padding(12.dp), reviewerOnly = true)
        }
        return
    }
    if (showNexaHelpdesk) {
        androidx.activity.compose.BackHandler { showNexaHelpdesk = false }
        Column(Modifier.fillMaxSize()) {
            NexaTopBar(title = "الدعم والاعتراضات", onBack = { showNexaHelpdesk = false })
            com.nexa.social.feature.admin.OwnerHelpdeskPanel(ownerApi, false, Modifier.weight(1f).padding(12.dp))
        }
        return
    }
    var feedbackMessage by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.settings_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
        ) {
            SettingsSectionHeader(stringResource(R.string.settings_section_account))
            SettingsRow(
                icon = Icons.Filled.AccountCircle,
                title = stringResource(R.string.settings_edit_profile),
                subtitle = stringResource(R.string.settings_edit_profile_summary),
                onClick = onEditProfile
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.xs))
            SettingsSectionHeader(stringResource(R.string.settings_section_privacy))
            SettingsRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.privacy_title),
                subtitle = stringResource(R.string.privacy_section_account_desc),
                onClick = onPrivacy
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.xs))
            SettingsSectionHeader(stringResource(R.string.settings_section_preferences))
            SettingsRow(
                icon = Icons.Filled.DarkMode,
                title = stringResource(R.string.settings_appearance),
                subtitle = stringResource(R.string.settings_appearance_summary),
                onClick = onAppearance
            )
            SettingsRow(
                icon = Icons.Filled.Language,
                title = stringResource(R.string.settings_language),
                subtitle = languageLabel(language),
                onClick = if (action == null) ({ showLanguage = true }) else null
            )
            SettingsRow(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.settings_notification_title),
                subtitle = stringResource(R.string.settings_notification_summary),
                onClick = onNotificationSettings,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.xs))
            SettingsSectionHeader(stringResource(R.string.settings_section_media))
            SettingsRow(
                icon = Icons.Filled.Videocam,
                title = stringResource(R.string.settings_video_autoplay),
                subtitle = stringResource(R.string.settings_video_autoplay_summary),
                trailing = { Switch(checked = videoAutoplay, onCheckedChange = viewModel::setVideoAutoplay) }
            )
            SettingsRow(
                icon = Icons.Filled.Security,
                title = stringResource(R.string.settings_data_saver),
                subtitle = stringResource(R.string.settings_data_saver_summary),
                trailing = { Switch(checked = dataSaver, onCheckedChange = viewModel::setDataSaver) }
            )
            SettingsRow(
                icon = Icons.Filled.Security,
                title = stringResource(R.string.settings_reduce_motion),
                subtitle = stringResource(R.string.settings_reduce_motion_summary),
                trailing = { Switch(checked = reduceMotion, onCheckedChange = viewModel::setReduceMotion) }
            )

            Column(modifier = Modifier.fillMaxWidth().padding(vertical = NexaSpacing.sm)) {
                Text(
                    text = stringResource(R.string.settings_font_size, (fontScale * 100).toInt()),
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = fontScale,
                    onValueChange = viewModel::setFontScale,
                    valueRange = 0.85f..1.30f,
                    steps = 8
                )
            }
            SettingsRow(
                icon = Icons.Filled.DeleteSweep,
                title = stringResource(R.string.settings_clear_cache),
                subtitle = stringResource(R.string.settings_cache_size, formatBytes(cacheSizeBytes)),
                onClick = if (action == null) ({ showClearCache = true }) else null
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.xs))
            SettingsSectionHeader(stringResource(R.string.settings_section_activity))
            SettingsRow(
                icon = Icons.Filled.FilterList,
                title = stringResource(R.string.settings_feed_preference),
                subtitle = feedTypeLabel(feedType),
                onClick = { showFeedType = true }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = NexaSpacing.xs))
            SettingsSectionHeader(stringResource(R.string.settings_section_information))
            SettingsRow(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.settings_about),
                onClick = { dialog = "about" }
            )

            SettingsRow(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.settings_feedback),
                subtitle = stringResource(R.string.settings_feedback_summary),
                onClick = {
                    feedbackMessage = ""
                    showSupportDialog = true
                }
            )
            if (mfaAuth != null && session.isAccount) SettingsRow(icon = Icons.Filled.Security, title = "التحقق بخطوتين", subtitle = "إضافة تطبيق المصادقة أو تأكيد الجلسة الحالية", onClick = { mfaOpen = true })
            if (staffRole in setOf("SUPPORT","REVIEWER")) SettingsRow(icon = Icons.Filled.Security, title = "مهام المشرف", subtitle = "الوصول المحدود بعد التحقق الثنائي", onClick = { staffOpen = true })
            SettingsRow(icon = Icons.Filled.Info, title = "الدعم والاعتراضات داخل نيكسا", subtitle = "متابعة الطلبات والردود والاعتراضات", onClick = { showNexaHelpdesk = true })
            SettingsRow(
                icon = Icons.Filled.Policy,
                title = stringResource(R.string.settings_privacy_policy),
                onClick = { dialog = "privacy" }
            )
            SettingsRow(
                icon = Icons.Filled.Gavel,
                title = stringResource(R.string.settings_terms),
                onClick = { dialog = "terms" }
            )

            Spacer(Modifier.height(NexaSpacing.sm))
            Text(
                text = "${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (session.isAccount || session is SessionState.Guest) {
                SettingsRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = if (session is SessionState.Guest) {
                        stringResource(R.string.settings_sign_out_guest)
                    } else {
                        stringResource(R.string.settings_sign_out)
                    },
                    onClick = if (action == null) ({ showSignOut = true }) else null
                )
            }
            Spacer(Modifier.height(NexaSpacing.xxxl))
        }
    }

    if (showFeedType) {
        AlertDialog(
            onDismissRequest = { showFeedType = false },
            title = { Text(stringResource(R.string.settings_feed_preference)) },
            text = {
                Column {
                    FeedTypeOption(stringResource(R.string.settings_feed_latest), feedType == FeedType.LATEST) {
                        viewModel.setFeedType(FeedType.LATEST); showFeedType = false
                    }
                    FeedTypeOption(stringResource(R.string.settings_feed_engaging), feedType == FeedType.ENGAGING) {
                        viewModel.setFeedType(FeedType.ENGAGING); showFeedType = false
                    }
                    FeedTypeOption(stringResource(R.string.settings_feed_following), feedType == FeedType.FOLLOWING) {
                        viewModel.setFeedType(FeedType.FOLLOWING); showFeedType = false
                    }
                    FeedTypeOption(stringResource(R.string.settings_feed_worlds), feedType == FeedType.WORLDS) {
                        viewModel.setFeedType(FeedType.WORLDS); showFeedType = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFeedType = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showLanguage) {
        AlertDialog(
            onDismissRequest = { showLanguage = false },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column {
                    LanguageOption(
                        label = stringResource(R.string.settings_language_system),
                        selected = language == LocaleManager.SYSTEM,
                        onSelect = {
                            viewModel.setLanguage(LocaleManager.SYSTEM)
                            showLanguage = false
                        }
                    )
                    LanguageOption(
                        label = stringResource(R.string.settings_language_arabic),
                        selected = language == LocaleManager.ARABIC,
                        onSelect = {
                            viewModel.setLanguage(LocaleManager.ARABIC)
                            showLanguage = false
                        }
                    )
                    LanguageOption(
                        label = stringResource(R.string.settings_language_english),
                        selected = language == LocaleManager.ENGLISH,
                        onSelect = {
                            viewModel.setLanguage(LocaleManager.ENGLISH)
                            showLanguage = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguage = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showClearCache) {
        AlertDialog(
            onDismissRequest = { showClearCache = false },
            title = { Text(stringResource(R.string.settings_clear_cache)) },
            text = { Text(stringResource(R.string.settings_clear_cache_confirm, formatBytes(cacheSizeBytes))) },
            confirmButton = {
                TextButton(onClick = {
                    showClearCache = false
                    viewModel.clearCache()
                }) { Text(stringResource(R.string.action_confirm)) }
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
                TextButton(onClick = {
                    viewModel.signOut()
                    showSignOut = false
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOut = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            title = { Text(stringResource(R.string.settings_support_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexaSpacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.settings_support_intro),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.settings_support_quick_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { feedbackMessage = context.getString(R.string.settings_support_preset_love) }) {
                        Text(stringResource(R.string.settings_support_preset_love))
                    }
                    TextButton(onClick = { feedbackMessage = context.getString(R.string.settings_support_preset_suggestion) }) {
                        Text(stringResource(R.string.settings_support_preset_suggestion))
                    }
                    TextButton(onClick = { feedbackMessage = context.getString(R.string.settings_support_preset_problem) }) {
                        Text(stringResource(R.string.settings_support_preset_problem))
                    }
                    TextButton(onClick = { feedbackMessage = context.getString(R.string.settings_support_preset_feature) }) {
                        Text(stringResource(R.string.settings_support_preset_feature))
                    }
                    OutlinedTextField(
                        value = feedbackMessage,
                        onValueChange = { feedbackMessage = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.settings_support_message_label)) },
                        placeholder = { Text(stringResource(R.string.settings_support_message_hint)) },
                        minLines = 3,
                        maxLines = 6
                    )
                    Text(
                        text = stringResource(R.string.settings_support_whatsapp_number),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = feedbackMessage.isNotBlank(),
                    onClick = {
                        val message = feedbackMessage.trim()
                        val url = "https://wa.me/967772738520?text=${Uri.encode(message)}"
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            Toast.makeText(
                                context,
                                context.getString(R.string.settings_support_open_error),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        showSupportDialog = false
                    }
                ) {
                    Text(stringResource(R.string.settings_support_send_whatsapp))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSupportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    dialog?.let { which ->
        when (which) {
            "about" -> LegalDialog(
                title = stringResource(R.string.settings_about),
                body = stringResource(R.string.settings_about_body),
                onDismiss = { dialog = null }
            )
            "privacy" -> LegalDialog(
                title = stringResource(R.string.settings_privacy_policy),
                body = stringResource(R.string.settings_privacy_policy_body),
                onDismiss = { dialog = null }
            )
            "terms" -> LegalDialog(
                title = stringResource(R.string.settings_terms),
                body = stringResource(R.string.settings_terms_body),
                onDismiss = { dialog = null }
            )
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

@Composable
private fun FeedTypeOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onSelect() }.padding(vertical = NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "${bytes} B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = NexaSpacing.md, bottom = NexaSpacing.xs)
    )
}

@Composable
private fun languageLabel(tag: String): String = when (tag) {
    LocaleManager.ARABIC -> stringResource(R.string.settings_language_arabic)
    LocaleManager.ENGLISH -> stringResource(R.string.settings_language_english)
    else -> stringResource(R.string.settings_language_system)
}

@Composable
private fun LanguageOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = NexaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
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
