package com.nexa.social.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import com.nexa.social.domain.model.User
import kotlinx.coroutines.launch

internal fun JsonObject?.profileValue(key:String):String? = this?.get(key)?.takeUnless{it.isJsonNull}?.asString

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileOverviewCard(user:User,overview:JsonObject?,owner:Boolean,onAchievements:()->Unit,onDetails:()->Unit){
    val badges=overview?.getAsJsonArray("badges")?.mapNotNull{it.asJsonObject.profileValue("code")}.orEmpty()
    val names=mapOf("FIRST_POST" to "أول منشور","ACTIVE_CREATOR" to "صانع محتوى","HELPFUL_VOICE" to "صوت مؤثر","WORLD_EXPLORER" to "مستكشف","WORLD_BUILDER" to "منشئ مجتمع","SOCIAL_CONNECTOR" to "متواصل","CLIP_MAKER" to "صانع ريلز","STORYTELLER" to "راوي قصص","RISING_STAR" to "نجم صاعد")
    val completion=listOf(user.displayName.isNotBlank(),user.bio.isNotBlank(),!user.avatarUri.isNullOrBlank(),!user.coverUri.isNullOrBlank(),!user.city.isNullOrBlank(),!user.birthDate.isNullOrBlank(),!user.skills.isNullOrEmpty(),!user.hobbies.isNullOrEmpty()).count{it}
    if(badges.isEmpty()&&!owner&&overview.profileValue("mutual_count")==null)return
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.34f)),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (badges.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("الأوسمة والإنجازات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (owner) TextButton(onClick = onAchievements, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("عرض الكل") }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    badges.take(4).forEach { code ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "🏅 " + (names[code] ?: code),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
            if (owner) {
                overview.profileValue("balance")?.let {
                    Text("🪙 محفظة نبض نيكسا: $it", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                val percent = completion * 100 / 8
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("اكتمال الملف", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        Text("$percent٪", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                    LinearProgressIndicator(
                        progress = { completion / 8f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant
                    )
                }
                TextButton(onClick = onDetails, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                    Text("تفاصيل الملف والإنجازات", fontWeight = FontWeight.SemiBold)
                }
            } else {
                overview.profileValue("mutual_count")?.toIntOrNull()?.takeIf { it > 0 }?.let {
                    Text("حسابات تتابعانها معاً: $it", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun ProfileArchiveDialog(source:SupabaseOwnerAdminDataSource?,onDismiss:()->Unit,onChanged:()->Unit){
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<JsonObject>?>(null)}
    var loading by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    LaunchedEffect(source){rows=source?.profileArchive();loading=false}
    AlertDialog(onDismissRequest={if(!busy)onDismiss()},title={Text("أرشيف المنشورات")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(loading||busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(!loading&&rows==null)Text("تعذر تحميل الأرشيف")
            if(rows?.isEmpty()==true)Text("لا توجد منشورات مؤرشفة")
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            LazyColumn(Modifier.heightIn(max=330.dp)){
                items(rows.orEmpty(),key={it.profileValue("id").orEmpty()}){row->
                    Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){Text(row.profileValue("text").orEmpty().ifBlank{"منشور مصور"},maxLines=2);Text(row.profileValue("archived_at").orEmpty().take(10),style=MaterialTheme.typography.labelSmall)}
                        TextButton(enabled=!busy,onClick={scope.launch{busy=true;try{if(source?.profilePostAction(row.profileValue("id").orEmpty(),"RESTORE")==true){rows=source.profileArchive();onChanged()}else error="تعذرت الاستعادة"}finally{busy=false}}}){Text("استعادة")}
                    }
                }
            }
        }
    },confirmButton={TextButton(enabled=!busy,onClick=onDismiss){Text("إغلاق")}})
}
