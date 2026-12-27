package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaLoadingState
import com.nexa.social.ui.components.NexaTopBar

@Composable
fun ProfileDetailsScreen(
    onBack: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.factory(null),
        key = "profile-details-self"
    )
) {
    val user by profileViewModel.user.collectAsStateWithLifecycle()
    val dataSource = rememberAppContainer().profileExperienceDataSource
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = "تفاصيل الملف الشخصي", onBack = onBack)
        val currentUser = user
        when {
            currentUser == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    NexaLoadingState(label = "جارٍ تحميل تفاصيل الملف الشخصي…")
                }
            }
            dataSource == null -> {
                NexaEmptyState(
                    icon = Icons.Filled.CloudOff,
                    title = "تعذر الوصول إلى البيانات",
                    body = "تحقق من اتصال Supabase ثم أعد المحاولة."
                )
            }
            else -> {
                val completion = remember(currentUser) { computeProfileCompletion(currentUser) }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Identity & Completeness Summary Header Card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.42f)),
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NexaAvatar(
                                    displayName = currentUser.displayName,
                                    avatarUri = currentUser.avatarUri,
                                    size = 56.dp
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = currentUser.displayName.ifBlank { currentUser.username },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${currentUser.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (completion.percent == 100) Color(0xFF10B981).copy(alpha = 0.16f)
                                    else colors.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${completion.percent}٪ مكتمل",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (completion.percent == 100) Color(0xFF10B981) else colors.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { completion.completedCount / completion.totalCount.coerceAtLeast(1).toFloat() },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                                color = if (completion.percent == 100) Color(0xFF10B981) else colors.primary,
                                trackColor = colors.surfaceVariant
                            )
                            completion.nextMissingLabel?.let { next ->
                                Text(
                                    text = "لرفع جاذبية ملفك: أضف $next من شاشة تعديل الملف.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }

                    ProfileExperiencePanel(
                        profileId = currentUser.id,
                        isOwner = true,
                        dataSource = dataSource
                    )
                }
            }
        }
    }
}
