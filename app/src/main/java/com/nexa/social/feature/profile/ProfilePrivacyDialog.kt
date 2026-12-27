package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.launch

internal val personalFields = listOf(
    "bio" to "النبذة",
    "city" to "المدينة",
    "website" to "الموقع الإلكتروني",
    "place_of_origin" to "مكان المنشأ",
    "current_residence" to "مكان الإقامة",
    "birth_date" to "تاريخ الميلاد",
    "skills" to "المهارات",
    "hobbies" to "الهوايات"
)

private fun fieldIcon(key: String): ImageVector = when (key) {
    "bio" -> Icons.Default.Info
    "city" -> Icons.Default.LocationOn
    "website" -> Icons.Default.Language
    "place_of_origin" -> Icons.Default.Place
    "current_residence" -> Icons.Default.Home
    "birth_date" -> Icons.Default.Cake
    "skills" -> Icons.Default.Star
    "hobbies" -> Icons.Default.Favorite
    else -> Icons.Default.PrivacyTip
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfilePrivacyDialog(
    id: String,
    source: SupabaseOwnerAdminDataSource?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var fields by remember(id) { mutableStateOf<JsonObject?>(null) }
    var loading by remember(id) { mutableStateOf(true) }
    val changes = remember(id) { mutableStateMapOf<String, String>() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(id, source) {
        loading = true
        try {
            fields = source?.profilePersonalFields(id)
        } finally {
            loading = false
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
                        Icon(Icons.Default.PrivacyTip, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("خصوصية معلومات الملف", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "تحكم في من يمكنه رؤية كل معلومة في ملفك الشخصي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            if (error.isNotBlank()) Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall)

            if (!loading && fields == null) {
                Text(
                    "تعذر تحميل إعدادات الخصوصية. تحقق من الاتصال وأعد المحاولة.",
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else if (fields != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    personalFields.forEach { (key, label) ->
                        val value = changes[key] ?: fields.profileValue(key + "_audience") ?: "PUBLIC"
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.38f)),
                            border = BorderStroke(
                                0.8.dp,
                                if (key in changes) colors.primary.copy(alpha = 0.55f) else colors.outlineVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(fieldIcon(key), null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "PUBLIC" to "الجميع",
                                        "FOLLOWERS" to "المتابعون",
                                        "ONLY_ME" to "أنا فقط"
                                    ).forEach { (code, name) ->
                                        val selected = value == code
                                        FilterChip(
                                            selected = selected,
                                            onClick = { changes[key] = code },
                                            label = { Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                            enabled = !busy,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.weight(1f),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = !busy,
                                                selected = selected,
                                                borderColor = Color.Transparent,
                                                selectedBorderColor = colors.primary.copy(alpha = 0.4f)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                enabled = !busy && fields != null && changes.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        error = ""
                        try {
                            val patch = JsonObject().apply { changes.forEach { (k, v) -> addProperty(k, v) } }
                            if (source?.profileFieldAudiences(patch) == true) {
                                onSaved()
                                onDismiss()
                            } else {
                                error = "تعذر حفظ إعدادات الخصوصية"
                            }
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text(
                    if (changes.isEmpty()) "لا توجد تغييرات" else "حفظ التغييرات (${changes.size})",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileVisitorPreview(
    id: String,
    source: SupabaseOwnerAdminDataSource?,
    onDismiss: () -> Unit
) {
    var audience by remember { mutableStateOf("PUBLIC") }
    var fields by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(id, audience, source) {
        loading = true
        fields = null
        try {
            fields = source?.profilePersonalFields(id, audience)
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(Icons.Default.Visibility, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("معاينة كما يراك الآخرون", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "محسوبة مباشرةً من الخادم حسب الجمهور المختار.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = audience == "PUBLIC",
                    onClick = { audience = "PUBLIC" },
                    label = { Text("زائر غير متابع", fontWeight = FontWeight.SemiBold) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = audience == "FOLLOWERS",
                    onClick = { audience = "FOLLOWERS" },
                    label = { Text("متابع", fontWeight = FontWeight.SemiBold) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                )
            }

            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.40f)),
                border = BorderStroke(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        !loading && fields == null -> Text("تعذر الاتصال بالخادم.", color = colors.error)
                        !loading && fields?.size() == 0 -> Text(
                            "لا توجد معلومات مسموح بعرضها لهذا الجمهور حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        else -> {
                            val shown = personalFields.mapNotNull { (key, label) ->
                                val v = fields?.get(key)?.takeUnless { it.isJsonNull } ?: return@mapNotNull null
                                val text = if (v.isJsonArray) v.asJsonArray.joinToString("، ") { it.asString } else v.asString
                                if (text.isBlank()) null else Triple(key, label, text)
                            }
                            if (!loading && shown.isEmpty()) {
                                Text(
                                    "لا توجد معلومات ظاهرة لهذا الجمهور.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                shown.forEach { (key, label, value) ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(fieldIcon(key), null, tint = colors.primary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                                        Column {
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
