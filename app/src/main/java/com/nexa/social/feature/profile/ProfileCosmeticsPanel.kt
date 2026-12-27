package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.feature.pulse.SupabaseDailyPulseRepository
import kotlinx.coroutines.launch

@Composable
private fun CosmeticSwatch(itemCode: String, category: String) {
    val brush = when (itemCode) {
        "gold_frame" -> Brush.linearGradient(listOf(Color(0xFFFFD66C), Color(0xFFAA7422), Color(0xFFFFE7A0)))
        "aurora_frame" -> Brush.linearGradient(listOf(Color(0xFF63E1F4), Color(0xFFA078FF), Color(0xFF6EE4A0)))
        "ocean_theme" -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF159BB7)))
        "rose_theme" -> Brush.linearGradient(listOf(Color(0xFFF472B6), Color(0xFFE45492)))
        else -> Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF8B5CF6)))
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .then(
                if (category == "frame") Modifier.border(4.dp, brush, CircleShape)
                else Modifier.background(brush)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (category == "badge") {
            Icon(Icons.Default.Star, null, tint = Color.White, modifier = Modifier.size(22.dp))
        } else if (category == "theme") {
            Icon(Icons.Default.Palette, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileCosmeticsSheet(
    repository: SupabaseDailyPulseRepository?,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    var catalog by remember { mutableStateOf<List<JsonObject>?>(null) }
    var orders by remember { mutableStateOf<List<JsonObject>?>(null) }
    var equipped by remember { mutableStateOf<JsonObject?>(null) }
    var balance by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload, repository) {
        if (repository != null) {
            loading = true
            try {
                catalog = repository.cityRows("catalog")
                orders = repository.cityRows("orders")
                equipped = repository.cityRows("equipped")?.firstOrNull()
                balance = repository.cityWallet().profileValue("balance")
            } finally {
                loading = false
            }
        } else {
            loading = false
        }
    }

    val categories = listOf(
        "ALL" to "الكل",
        "frame" to "الإطارات",
        "theme" to "الثيمات",
        "badge" to "الأوسمة"
    )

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
                        Icon(Icons.Default.Palette, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("تخصيص مظهر الملف", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("اختر إطارك وثيمك ووسامك المفضّل.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                balance?.let {
                    Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.14f)) {
                        Text(
                            "🪙 $it",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { (code, label) ->
                    FilterChip(
                        selected = selectedCategory == code,
                        onClick = { selectedCategory = code },
                        label = { Text(label, fontWeight = if (selectedCategory == code) FontWeight.Bold else FontWeight.Normal) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
            if (message.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = colors.primary.copy(alpha = 0.12f)) {
                    Text(
                        message,
                        color = colors.primary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            val itemsList = catalog.orEmpty().filter {
                val cat = it.profileValue("category")
                cat in setOf("frame", "theme", "badge") && (selectedCategory == "ALL" || cat == selectedCategory)
            }

            if (!loading && (catalog == null || orders == null)) {
                Text("تعذر الاتصال بمتجر التخصيص.", color = colors.error, modifier = Modifier.padding(vertical = 18.dp))
            } else if (!loading && itemsList.isEmpty()) {
                Text("لا توجد عناصر متاحة في هذا القسم حالياً.", color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 18.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(itemsList, key = { it.profileValue("id").orEmpty() }) { item ->
                        val id = item.profileValue("id").orEmpty()
                        val code = item.profileValue("code").orEmpty()
                        val category = item.profileValue("category").orEmpty()
                        val owned = orders.orEmpty().any {
                            it.profileValue("item_id") == id && it.profileValue("buyer_id") == it.profileValue("recipient_id")
                        }
                        val active = equipped.profileValue(category + "_id") == id
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (active) colors.primary.copy(alpha = 0.10f)
                                else colors.surfaceVariant.copy(alpha = 0.40f)
                            ),
                            border = BorderStroke(
                                if (active) 1.5.dp else 0.7.dp,
                                if (active) colors.primary.copy(alpha = 0.65f) else colors.outlineVariant.copy(alpha = 0.4f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CosmeticSwatch(code, category)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        item.profileValue("title").orEmpty(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            active -> "مفعّل على ملفك"
                                            owned -> "مملوك · جاهز للتفعيل"
                                            else -> "${item.profileValue("price").orEmpty()} عملة"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) colors.primary else colors.onSurfaceVariant
                                    )
                                }
                                when {
                                    active -> {
                                        Surface(shape = RoundedCornerShape(50), color = colors.primary) {
                                            Row(
                                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Check, null, tint = colors.onPrimary, modifier = Modifier.size(14.dp))
                                                Text("مفعّل", color = colors.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    owned -> {
                                        FilledTonalButton(
                                            enabled = !busy && orders != null,
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            onClick = {
                                                scope.launch {
                                                    busy = true
                                                    try {
                                                        val ok = repository?.cityAction("equip", id) == true
                                                        message = if (ok) "تم تفعيل العنصر على ملفك" else "تعذر التفعيل"
                                                        if (ok) { reload++; onChanged() }
                                                    } finally {
                                                        busy = false
                                                    }
                                                }
                                            }
                                        ) { Text("تفعيل", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                    }
                                    else -> {
                                        Button(
                                            enabled = !busy && orders != null,
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            onClick = {
                                                scope.launch {
                                                    busy = true
                                                    try {
                                                        val ok = repository?.cityAction("buy", id) == true
                                                        message = if (ok) "تم الشراء بنجاح" else "تعذر الشراء — تحقق من الرصيد"
                                                        if (ok) { reload++; onChanged() }
                                                    } finally {
                                                        busy = false
                                                    }
                                                }
                                            }
                                        ) { Text("شراء", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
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

@Composable
internal fun ProfileCosmeticsPanel(
    repository: SupabaseDailyPulseRepository?,
    onChanged: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    TextButton(
        onClick = { open = true },
        enabled = repository != null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("تخصيص الإطار والثيم والوسام")
    }
    if (open) {
        ProfileCosmeticsSheet(
            repository = repository,
            onDismiss = { open = false },
            onChanged = onChanged
        )
    }
}
