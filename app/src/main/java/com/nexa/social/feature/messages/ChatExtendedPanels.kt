package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.*
import com.nexa.social.domain.model.Conversation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

internal typealias ChatExtension = suspend (String,JsonObject)->JsonElement?
private fun args(vararg pairs:Pair<String,String>)=JsonObject().apply{pairs.forEach{addProperty(it.first,it.second)}}
private fun JsonObject.str(k:String)=runCatching{get(k)?.asString.orEmpty()}.getOrDefault("")
private fun JsonElement?.rows():List<JsonObject>?=runCatching{this?.asJsonArray?.map{it.asJsonObject}}.getOrNull()
private fun JsonElement?.ok()=this!=null&&!isJsonNull&&(!isJsonPrimitive||!asJsonPrimitive.isBoolean||asBoolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChatExtrasPanel(conversation:String,call:ChatExtension,onDismiss:()->Unit){
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var mode by remember{mutableStateOf("TEMP")}
    var body by remember{mutableStateOf("")}
    var choices by remember{mutableStateOf(listOf("",""))}
    var ttl by remember{mutableStateOf(3600)}
    var now by remember{mutableStateOf(Instant.now())}
    suspend fun refresh(){val r=call("extras",args("conversation" to conversation)).rows();rows=r.orEmpty();error=if(r==null)"تعذر الاتصال؛ لا تُعرض الرسائل المؤقتة دون اتصال" else ""}
    LaunchedEffect(conversation){while(true){if(!busy)refresh();delay(3000)}}
    LaunchedEffect(Unit){while(true){now=Instant.now();delay(1000)}}
    fun action(op:String,a:JsonObject){if(busy)return;busy=true;scope.launch{try{if(call(op,a).ok()){if(op in listOf("temp","poll")){body="";choices=listOf("","")};refresh()}else error="تعذر تنفيذ العملية"}finally{busy=false}}}
    ModalBottomSheet(onDismissRequest=onDismiss){
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=640.dp).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)){
            item{Text("استطلاعات ورسائل مؤقتة",style=MaterialTheme.typography.titleLarge);Text("قسم مباشر مشترك بين طرفي المحادثة. لا تُحفظ الرسائل المؤقتة للتصفح دون اتصال، وقد يستطيع الطرف الآخر نسخها.",style=MaterialTheme.typography.bodySmall)}
            item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=mode=="TEMP",onClick={mode="TEMP"},label={Text("رسالة مؤقتة")});FilterChip(selected=mode=="POLL",onClick={mode="POLL"},label={Text("استطلاع")})}}
            item{OutlinedTextField(body,{body=it.take(if(mode=="POLL")240 else 8000)},Modifier.fillMaxWidth(),label={Text(if(mode=="POLL")"السؤال" else "نص الرسالة")},maxLines=3)}
            if(mode=="TEMP")item{Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf(60 to "دقيقة",3600 to "ساعة",86400 to "يوم",604800 to "أسبوع").forEach{(v,l)->FilterChip(selected=ttl==v,onClick={ttl=v},label={Text(l)})}}}
            else {
                itemsIndexed(choices){i,_->OutlinedTextField(choices[i],{v->choices=choices.mapIndexed{j,s->if(i==j)v.take(100) else s}},Modifier.fillMaxWidth(),label={Text("خيار "+(i+1))})}
                item{TextButton(enabled=choices.size<6,onClick={choices=choices+""}){Text("إضافة خيار")}}
            }
            item{Button(enabled=!busy&&body.isNotBlank()&&(mode=="TEMP"||choices.all{it.isNotBlank()}),onClick={val a=args("conversation" to conversation,"body" to body);if(mode=="TEMP")a.addProperty("ttl",ttl)else a.add("options",JsonArray().apply{choices.forEach{add(it.trim())}});action(if(mode=="TEMP")"temp" else "poll",a)},modifier=Modifier.fillMaxWidth()){Text("إرسال")};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}
            items(rows.filter{it.str("expires_at").isBlank()||runCatching{Instant.parse(it.str("expires_at")).isAfter(now)}.getOrDefault(false)},key={it.str("id")}){r->
                Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(if(r.str("kind")=="TEMP")"رسالة مؤقتة" else "استطلاع",color=MaterialTheme.colorScheme.primary);Text(r.str("body"))
                    if(r.str("kind")=="TEMP")Text("تنتهي: "+r.str("expires_at"),style=MaterialTheme.typography.labelSmall)
                    else r.getAsJsonArray("options")?.forEachIndexed{i,o->val n=r.getAsJsonObject("counts")?.str(i.toString()).orEmpty().ifBlank{"0"};OutlinedButton(enabled=!busy,onClick={action("vote",args("conversation" to conversation,"id" to r.str("id")).apply{addProperty("choice",i)})},modifier=Modifier.fillMaxWidth()){Text((if(r.str("my_vote")==i.toString())"✓ " else "")+o.asString+"  · "+n)}}
                    if(r.str("mine")=="true")TextButton(enabled=!busy,onClick={action("extra_delete",args("conversation" to conversation,"id" to r.str("id")))}){Text("حذف",color=MaterialTheme.colorScheme.error)}
                }}
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChatRoomsPanel(call:ChatExtension,contacts:List<Conversation>,onDismiss:()->Unit,initialRoom:JsonObject?=null,startCreating:Boolean=false){
    val scope=rememberCoroutineScope()
    var rooms by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var messages by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var members by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var selected by remember(initialRoom){mutableStateOf<JsonObject?>(initialRoom?.takeIf{it.str("status")=="ACTIVE"})}
    var input by remember{mutableStateOf("")}
    var title by remember{mutableStateOf("")}
    var creatingRoom by remember(startCreating){mutableStateOf(startCreating)}
    var inviteIds by remember{mutableStateOf(emptySet<String>())}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    suspend fun refresh(){
        val room=selected
        if(room==null){val r=call("rooms",JsonObject()).rows();rooms=r.orEmpty();error=if(r==null)"تعذر تحميل الدردشات الجماعية" else ""}
        else {val a=args("room" to room.str("id"));val r=call("room_read",a).rows();messages=r.orEmpty();members=call("room_members",a).rows().orEmpty();error=if(r==null)"تعذر تحميل الرسائل" else ""}
    }
    LaunchedEffect(selected?.str("id")){messages=emptyList();members=emptyList();while(true){if(!busy)refresh();delay(4000)}}
    fun action(op:String,a:JsonObject,after:()->Unit={}){if(busy)return;busy=true;scope.launch{try{if(call(op,a).ok()){after();refresh()}else error="تعذر تنفيذ العملية"}finally{busy=false}}}
    ModalBottomSheet(onDismissRequest=onDismiss){LazyColumn(Modifier.fillMaxWidth().heightIn(max=640.dp).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(7.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item{Text(selected?.str("title")?:"الدردشات الجماعية",style=MaterialTheme.typography.titleLarge);if(selected!=null)TextButton(onClick={selected=null;input=""}){Text("رجوع للقائمة")};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}
        if(selected==null){
            item{TextButton(onClick={creatingRoom=!creatingRoom},enabled=!busy){Text(if(creatingRoom)"إخفاء نموذج الإنشاء" else "إنشاء دردشة جماعية جديدة")}}
            if(creatingRoom){
                item{OutlinedTextField(title,{title=it.take(80)},Modifier.fillMaxWidth(),label={Text("اسم المجموعة")},enabled=!busy);Text("اختر أشخاصاً لدعوتهم من محادثاتك الحالية")}
                items(contacts.distinctBy{it.participant.id},key={"invite:"+it.participant.id}){contact->
                    val id=contact.participant.id
                    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        Checkbox(checked=id in inviteIds,onCheckedChange={checked->inviteIds=if(checked)inviteIds+id else inviteIds-id},enabled=!busy&&(id in inviteIds||inviteIds.size<49));Text(contact.participant.displayName)
                    }
                }
                item{Button(enabled=!busy&&title.isNotBlank(),modifier=Modifier.fillMaxWidth(),onClick={busy=true;scope.launch{
                    try{
                        val created=call("room_create",args("body" to title))
                        val id=runCatching{created?.asString}.getOrNull()
                        if(id.isNullOrBlank()||id=="false"){error="تعذر إنشاء المجموعة";return@launch}
                        var failed=0
                        inviteIds.forEach{peer->if(!call("room_invite",args("room" to id,"user" to peer)).ok())failed++}
                        selected=JsonObject().apply{addProperty("id",id);addProperty("title",title);addProperty("status","ACTIVE");addProperty("owner",true)}
                        title="";inviteIds=emptySet();creatingRoom=false;refresh()
                        if(failed>0)error="تم إنشاء المجموعة؛ تعذر إرسال "+failed+" دعوة"
                    }finally{busy=false}
                }}){Text("إنشاء وإرسال الدعوات")}}
            }
            items(rooms,key={it.str("id")}){r->Row(Modifier.fillMaxWidth()){Text(r.str("title"),modifier=Modifier.weight(1f));if(r.str("status")=="INVITED"){TextButton(enabled=!busy,onClick={action("room_accept",args("room" to r.str("id")))}){Text("قبول")};TextButton(enabled=!busy,onClick={action("room_leave",args("room" to r.str("id")))}){Text("رفض")}}else TextButton(onClick={selected=r}){Text("فتح")}}}
        }else{
            val room=selected!!
            item{Text("الأعضاء: "+members.joinToString("، "){it.str("name")+(if(it.str("status")=="INVITED")" (دعوة)" else "")},style=MaterialTheme.typography.bodySmall)
                if(room.str("owner")=="true"){Text("دعوة من محادثاتك الحالية");contacts.filter{c->members.none{it.str("id")==c.participant.id}}.take(20).forEach{c->TextButton(enabled=!busy,onClick={action("room_invite",args("room" to room.str("id"),"user" to c.participant.id))}){Text("+ "+c.participant.displayName)}}}
                else TextButton(enabled=!busy,onClick={action("room_leave",args("room" to room.str("id"))){selected=null}}){Text("مغادرة الدردشة")}
            }
            items(messages,key={it.str("id")}){m->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(9.dp)){Text(if(m.str("mine")=="true")"أنت" else m.str("name"),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium);val body=m.str("body");if(body.startsWith("nexasocial://post/")&&!body.contains(' ')&&!body.contains('\n'))TextButton(onClick={onDismiss();com.nexa.social.core.navigation.DeepLinkRouter.handle(android.net.Uri.parse(body))}){Text("فتح المنشور المشترك")}else Text(body)}}}
            item{OutlinedTextField(input,{input=it.take(8000)},Modifier.fillMaxWidth(),label={Text("رسالة")});Button(enabled=!busy&&input.isNotBlank(),onClick={action("room_send",args("room" to room.str("id"),"body" to input)){input=""}}){Text("إرسال")};Text("دردشة جماعية نصية مباشرة؛ آخر 100 رسالة، تتطلب اتصالًا.",style=MaterialTheme.typography.bodySmall)}
        }
    }}
}
