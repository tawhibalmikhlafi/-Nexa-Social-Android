package com.nexa.social.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nexa.social.core.common.Resource
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.Conversation
import com.nexa.social.domain.model.Message
import com.nexa.social.domain.model.ReportReason
import com.nexa.social.domain.model.ReportTargetType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ConversationInfoPanel(
    conversation:Conversation,messages:List<Message>,attachmentUrls:Map<String,String>,
    shareActivity:Boolean,onToggleActivity:()->Unit,theme:String,onTheme:(String)->Unit,
    locked:Boolean,onToggleLock:()->Unit,onSchedule:(()->Unit)?,onDismiss:()->Unit,
    onSearch:()->Unit,onPin:()->Unit,onMute:()->Unit,onOpenMessage:(String)->Unit,
    hasOlder:Boolean=false,loadingOlder:Boolean=false,onLoadOlder:()->Unit={},onOpenMedia:(String)->Unit=onOpenMessage
){
    val peer=conversation.participant
    val container=rememberAppContainer()
    val safety=container.safetyRepository
    val source=container.ownerAdminDataSource
    val blockedFlow=remember(safety){safety.observeBlockedIds()}
    val blockedIds by blockedFlow.collectAsStateWithLifecycle(initialValue=emptySet())
    val blocked=peer.id in blockedIds
    val scope=rememberCoroutineScope()
    var restricted by remember(peer.id){mutableStateOf<Boolean?>(null)}
    var common by remember(peer.id){mutableStateOf<List<com.google.gson.JsonObject>?>(null)}
    var loaded by remember(peer.id){mutableStateOf(false)}
    var busy by remember(peer.id){mutableStateOf(false)}
    var status by remember(peer.id){mutableStateOf("")}
    var confirm by remember(peer.id){mutableStateOf<String?>(null)}
    var reportReason by remember{mutableStateOf(ReportReason.HARASSMENT)}
    var note by remember{mutableStateOf("")}
    var filter by remember(conversation.id){mutableStateOf("VISUAL")}
    val linkRegex = remember { Regex("(?:https?://|nexasocial://)[^\\s]+") }
    val categoryCounts = remember(messages) {
        val active = messages.filter { !it.isDeleted }
        mapOf(
            "VISUAL" to active.count { it.hasChatMedia() && it.chatMediaKind() in setOf(ChatMediaKind.IMAGE, ChatMediaKind.VIDEO) },
            "IMAGE" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.IMAGE },
            "VIDEO" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.VIDEO },
            "AUDIO" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.AUDIO },
            "FILES" to active.count { it.hasChatMedia() && it.chatMediaKind() == ChatMediaKind.FILE },
            "LINKS" to active.count { linkRegex.containsMatchIn(it.text) },
            "STAR" to active.count { it.isStarred }
        )
    }
    LaunchedEffect(peer.id,source){
        restricted=source?.restrictedChatIds()?.contains(peer.id)
        common=source?.commonChatGroups(peer.id)
        loaded=true
    }
    val filtered=remember(messages,filter){messages.filter{!it.isDeleted&&when(filter){
        "VISUAL"->it.hasChatMedia()&&it.chatMediaKind() in setOf(ChatMediaKind.IMAGE,ChatMediaKind.VIDEO)
        "IMAGE"->it.hasChatMedia()&&it.chatMediaKind()==ChatMediaKind.IMAGE
        "VIDEO"->it.hasChatMedia()&&it.chatMediaKind()==ChatMediaKind.VIDEO
        "AUDIO"->it.hasChatMedia()&&it.chatMediaKind()==ChatMediaKind.AUDIO
        "FILES"->it.hasChatMedia()&&it.chatMediaKind()==ChatMediaKind.FILE
        "LINKS"->linkRegex.containsMatchIn(it.text)
        else->it.isStarred
    }}.sortedByDescending{it.timestamp}}
    fun openProfile(){onDismiss();DeepLinkRouter.handle(android.net.Uri.parse(DeepLinkRouter.userLink(peer.id)))}
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(.94f),contentPadding=PaddingValues(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            item{
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Box(Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),contentAlignment=Alignment.Center){
                        Text(peer.displayName.take(1),style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.onPrimaryContainer)
                        if(!peer.avatarUri.isNullOrBlank()) AsyncImage(peer.avatarUri,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                    }
                    Text(peer.displayName,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    Text("@"+peer.username,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                        InfoShortcut(Icons.Default.Person,"الملف الشخصي",::openProfile)
                        InfoShortcut(Icons.Default.Search,"بحث",onSearch)
                        InfoShortcut(Icons.Default.Notifications,if(conversation.mutedLocally)"إلغاء الكتم" else "كتم",onMute)
                    }
                    if(status.isNotBlank())Text(status,color=MaterialTheme.colorScheme.primary)
                    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            item{InfoSection("تخصيص المحادثة")}
            item{
                InfoRow(Icons.Default.PushPin,if(conversation.pinnedLocally)"إلغاء تثبيت المحادثة" else "تثبيت المحادثة",onClick=onPin)
                InfoRow(Icons.Default.Lock,if(locked)"إلغاء قفل المحادثة" else "قفل المحادثة",onClick=onToggleLock)
                if(onSchedule!=null)InfoRow(Icons.Default.Schedule,"الرسائل المجدولة",onClick=onSchedule)
                Text("لون المحادثة",modifier=Modifier.padding(vertical=6.dp),fontWeight=FontWeight.Medium)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("BLUE" to "أزرق","VIOLET" to "بنفسجي","TEAL" to "أخضر").forEach{(k,l)->FilterChip(selected=theme==k,onClick={onTheme(k)},label={Text(l)})}}
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("مشاركة حالة الكتابة والتسجيل",modifier=Modifier.weight(1f));Switch(checked=shareActivity,onCheckedChange={onToggleActivity()})}
            }
            item{InfoSection("الوسائط والملفات والروابط")}
            item{
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf("VISUAL" to "الوسائط","IMAGE" to "الصور","VIDEO" to "الفيديو","AUDIO" to "الصوت","FILES" to "الملفات","LINKS" to "الروابط","STAR" to "المميزة").forEach{(k,l)->
                        val count = categoryCounts[k] ?: 0
                        FilterChip(
                            selected = filter == k,
                            onClick = { filter = k },
                            label = { Text(if (count > 0) "$l ($count)" else l) }
                        )
                    }
                }
            }
            item{Text("${filtered.size} عنصر في السجل المحمّل",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            if(filtered.isEmpty())item{Text(if(hasOlder)"لا توجد عناصر في السجل المحمّل. يمكنك تحميل سجل أقدم." else "لا توجد عناصر في هذا القسم",color=MaterialTheme.colorScheme.onSurfaceVariant)}
            if(filter in setOf("VISUAL","IMAGE","VIDEO")){
                items(filtered.chunked(3),key={it.first().id}){row->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        row.forEach{m->
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable{onOpenMedia(m.id)},contentAlignment=Alignment.Center){
                                ChatMediaThumbnail(m,attachmentUrls[m.id],Modifier.fillMaxSize())
                                if(m.chatMediaKind()==ChatMediaKind.VIDEO)Surface(color=androidx.compose.ui.graphics.Color.Black.copy(alpha=.72f),modifier=Modifier.align(Alignment.BottomEnd)){Text("فيديو",color=androidx.compose.ui.graphics.Color.White,modifier=Modifier.padding(4.dp),style=MaterialTheme.typography.labelSmall)}
                            }
                        }
                        repeat(3-row.size){Spacer(Modifier.weight(1f))}
                    }
                }
            }else items(filtered,key={it.id}){m->
                val icon=when(filter){"VIDEO"->Icons.Default.PlayCircle;"AUDIO"->Icons.Default.Mic;"LINKS"->Icons.Default.Link;"STAR"->Icons.Default.Star;else->Icons.Default.Description}
                val label=when(filter){"VIDEO"->"فيديو";"AUDIO"->"رسالة صوتية";"FILES"->"ملف";else->"رسالة"}
                InfoRow(icon,m.attachmentName?.takeIf{it.isNotBlank()}?:m.text.ifBlank{label},subtitle=com.nexa.social.core.common.TimeUtils.relativeFromNow(m.timestamp),onClick={if(filter in setOf("AUDIO","FILES"))onOpenMedia(m.id) else onOpenMessage(m.id)})
            }
            if(hasOlder)item{OutlinedButton(onClick=onLoadOlder,enabled=!loadingOlder,modifier=Modifier.fillMaxWidth()){Text(if(loadingOlder)"جارٍ تحميل السجل…" else "تحميل عناصر أقدم")}}
            item{InfoSection("المجموعات المشتركة")}
            if(common==null)item{Text(if(loaded)"تعذر تحميل المجموعات المشتركة" else "جارٍ التحميل…",color=MaterialTheme.colorScheme.onSurfaceVariant)}
            else if(common!!.isEmpty())item{Text("لا توجد مجموعات مشتركة",color=MaterialTheme.colorScheme.onSurfaceVariant)}
            else items(common!!,key={it.get("kind").asString+it.get("id").asString}){g->
                val isGroup=g.get("kind").asString=="GROUP"
                InfoRow(Icons.Default.Groups,g.get("title").asString,if(isGroup)"مجموعة" else "دردشة جماعية",onClick=if(isGroup)({onDismiss();DeepLinkRouter.handle(android.net.Uri.parse(DeepLinkRouter.groupLink(g.get("id").asString)))}) else null)
            }
            item{InfoSection("الخصوصية والأمان")}
            item{
                InfoRow(Icons.Default.VisibilityOff,if(restricted==true)"إلغاء التقييد" else "تقييد",if(restricted==null)"يتطلب اتصالاً للتحقق من الحالة" else "إخفاء المحادثة والتنبيهات وحالة القراءة والكتابة",enabled=!busy&&restricted!=null,onClick={confirm="restrict"})
                InfoRow(Icons.Default.Block,if(blocked)"إلغاء الحظر" else "حظر", "منع التواصل المباشر بين الحسابين",enabled=!busy,danger=true,onClick={confirm="block"})
                InfoRow(Icons.Default.Flag,"إبلاغ عن المستخدم","إرسال بلاغ إلى إدارة نيكسا",enabled=!busy,danger=true,onClick={confirm="report"})
                Text("الوسائط من سجل الرسائل المتاح. التثبيت والكتم ومظهر المحادثة إعدادات محلية.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(vertical=8.dp))
            }
        }
    }
    confirm?.let{action->
        val title=when(action){"block"->if(blocked)"إلغاء الحظر؟" else "حظر "+peer.displayName+"؟";"restrict"->if(restricted==true)"إلغاء التقييد؟" else "تقييد "+peer.displayName+"؟";else->"إبلاغ عن "+peer.displayName}
        AlertDialog(onDismissRequest={if(!busy)confirm=null},title={Text(title)},text={
            if(action=="report"){
                Column(Modifier.heightIn(max=330.dp)){
                    listOf(ReportReason.HARASSMENT to "مضايقة",ReportReason.SPAM to "رسائل مزعجة",ReportReason.IMPERSONATION to "انتحال شخصية",ReportReason.HATE_SPEECH to "خطاب كراهية",ReportReason.OTHER to "سبب آخر").forEach{(r,l)->Row(Modifier.fillMaxWidth().clickable{reportReason=r},verticalAlignment=Alignment.CenterVertically){RadioButton(selected=reportReason==r,onClick={reportReason=r});Text(l)}}
                    OutlinedTextField(note,{note=it.take(1000)},label={Text("تفاصيل اختيارية")},modifier=Modifier.fillMaxWidth())
                }
            }else Text(if(action=="block") "لن يتمكن الحسابان من إرسال رسائل مباشرة أثناء الحظر." else "ستظهر الدردشة في قسم المقيّدة، ولن تصل تنبيهات الرسائل الجديدة من هذا الحساب.")
        },confirmButton={TextButton(enabled=!busy,onClick={
            busy=true
            scope.launch{
                try{
                    val ok=when(action){
                        "block"->(if(blocked)safety.unblock(peer.id) else safety.block(peer)) is Resource.Success<*>
                        "restrict"->source?.setChatRestricted(peer.id,restricted!=true)==true
                        else->safety.submitReport(ReportTargetType.USER,peer.id,reportReason,note) is Resource.Success<*>
                    }
                    if(ok&&action=="restrict")restricted=restricted!=true
                    status=if(ok) "تم تنفيذ الإجراء" else "تعذر تنفيذ الإجراء، تحقق من الاتصال"
                    confirm=null
                }finally{busy=false}
            }
        }){Text("تأكيد")}},dismissButton={TextButton(enabled=!busy,onClick={confirm=null}){Text("إلغاء")}})
    }
}

@Composable private fun InfoSection(title:String){
    HorizontalDivider(Modifier.padding(vertical=6.dp))
    Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
}

@Composable private fun InfoShortcut(icon:ImageVector,title:String,onClick:()->Unit){
    Column(Modifier.clickable(onClick=onClick).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){Icon(icon,null)}
        Text(title,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun InfoRow(icon:ImageVector,title:String,subtitle:String?=null,enabled:Boolean=true,danger:Boolean=false,onClick:(()->Unit)?=null){
    val color=if(danger)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().then(if(onClick!=null)Modifier.clickable(enabled=enabled,onClick=onClick) else Modifier).padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,tint=if(enabled)color else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)){Text(title,color=color,maxLines=2,overflow=TextOverflow.Ellipsis);if(subtitle!=null)Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        if(onClick!=null)Icon(Icons.Default.ChevronLeft,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
