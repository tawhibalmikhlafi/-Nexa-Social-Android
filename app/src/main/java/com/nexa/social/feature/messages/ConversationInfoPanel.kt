package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.Message

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ConversationInfoPanel(conversation:Conversation,messages:List<Message>,attachmentUrls:Map<String,String>,shareActivity:Boolean,onToggleActivity:()->Unit,theme:String,onTheme:(String)->Unit,locked:Boolean,onToggleLock:()->Unit,onSchedule:(()->Unit)?,onDismiss:()->Unit,onSearch:()->Unit,onPin:()->Unit,onMute:()->Unit,onOpenMessage:(String)->Unit){
    var filter by remember{mutableStateOf("MEDIA")}
    val filtered=remember(messages,filter){messages.filter{!it.isDeleted&&when(filter){
        "MEDIA"->it.attachmentMime?.let{m->m.startsWith("image/")||m.startsWith("video/")}==true
        "AUDIO"->it.attachmentMime?.startsWith("audio/")==true
        "FILES"->it.attachmentPath!=null&&it.attachmentMime?.let{m->!m.startsWith("audio/")&&!m.startsWith("video/")&&!m.startsWith("image/")}==true
        "LINKS"->Regex("https?://[^\\s]+").containsMatchIn(it.text)
        else->it.isStarred
    }}.asReversed()}
    ModalBottomSheet(onDismissRequest=onDismiss){
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(conversation.participant.displayName,style=MaterialTheme.typography.headlineSmall)
            Text("@"+conversation.participant.username)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){OutlinedButton(onClick=onPin){Text(if(conversation.pinnedLocally)"إلغاء التثبيت" else "تثبيت")};OutlinedButton(onClick=onMute){Text(if(conversation.mutedLocally)"إلغاء الكتم" else "كتم")};TextButton(onClick=onSearch){Text("بحث")}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("مشاركة حالة الكتابة والتسجيل");Switch(checked=shareActivity,onCheckedChange={onToggleActivity()})}
            Text("مظهر المحادثة",style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("BLUE" to "أزرق","VIOLET" to "بنفسجي","TEAL" to "أخضر").forEach{(k,l)->FilterChip(selected=theme==k,onClick={onTheme(k)},label={Text(l)})}}
            OutlinedButton(onClick=onToggleLock,modifier=Modifier.fillMaxWidth()){Text(if(locked)"إلغاء قفل واجهة المحادثة" else "قفل واجهة المحادثة بالبصمة أو رمز الهاتف")}
            if(onSchedule!=null)OutlinedButton(onClick=onSchedule,modifier=Modifier.fillMaxWidth()){Text("الرسائل المجدولة")}
            Text("الوسائط والرسائل المحمّلة",style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf("MEDIA" to "صور وفيديو","AUDIO" to "صوت","FILES" to "ملفات").forEach{(k,l)->FilterChip(selected=filter==k,onClick={filter=k},label={Text(l)})}}
            Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf("LINKS" to "روابط","STAR" to "مميزة").forEach{(k,l)->FilterChip(selected=filter==k,onClick={filter=k},label={Text(l)})}}
            LazyColumn(Modifier.fillMaxWidth().heightIn(max=320.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(filtered.isEmpty())item{Text("لا توجد عناصر في السجل المحمّل")}
                items(filtered,key={it.id}){m->TextButton(onClick={onOpenMessage(m.id)},modifier=Modifier.fillMaxWidth()){Text(m.attachmentName?:m.text.ifBlank{"مرفق"},maxLines=2,overflow=TextOverflow.Ellipsis)}}
            }
            Text("يعرض هذا القسم الرسائل المحمّلة فقط. الكتم والتثبيت إعدادات محلية.",style=MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
        }
    }
}
