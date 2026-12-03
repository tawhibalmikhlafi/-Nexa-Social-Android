package com.nexa.social.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.nexa.social.data.remote.SupabaseOwnerAdminDataSource
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

internal fun ownerArgs(vararg pairs: Pair<String,String>) = JsonObject().apply { pairs.forEach { (k,v) -> addProperty(k,v) } }
internal fun JsonElement?.asRows(): List<JsonObject>? = runCatching { this?.asJsonArray?.map { it.asJsonObject } }.getOrNull()
internal fun JsonElement?.isTrue() = runCatching { this?.asBoolean == true }.getOrDefault(false)
private fun JsonObject.str(k:String) = runCatching { get(k)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonElement?.confirmed() = this != null && !isJsonNull && (!isJsonPrimitive || !asJsonPrimitive.isBoolean || asBoolean)
private fun validUuid(value:String)=runCatching { java.util.UUID.fromString(value.trim()).toString()==value.trim().lowercase() }.getOrDefault(false)

@Composable internal fun OwnerOperationsPanel(api: SupabaseOwnerAdminDataSource?, section:Int, modifier:Modifier=Modifier, reviewerOnly:Boolean=false) {
    var rows by remember(section) { mutableStateOf<List<JsonObject>?>(null) }
    var health by remember(section) { mutableStateOf<JsonObject?>(null) }
    var crashes by remember(section) { mutableStateOf<List<JsonObject>?>(null) }
    var cleanup by remember(section) { mutableStateOf<JsonObject?>(null) }
    var revision by remember(section) { mutableIntStateOf(0) }
    var busy by remember(section) { mutableStateOf(false) }
    var loading by remember(section) { mutableStateOf(true) }
    var message by remember(section) { mutableStateOf("") }
    var id by remember(section) { mutableStateOf("") }
    var body by remember(section) { mutableStateOf("") }
    var title by remember(section) { mutableStateOf("") }
    var date by remember(section) { mutableStateOf("") }
    var mode by remember(section) { mutableStateOf(if(section==14) "ANNOUNCEMENT" else if(section==17) "SUPPORT" else "POST") }
    var hours by remember(section) { mutableStateOf("24") }
    var action by remember(section) { mutableStateOf("") }
    var args by remember(section) { mutableStateOf(JsonObject()) }
    var appeals by remember(section,reviewerOnly) { mutableStateOf(reviewerOnly) }
    val scope=rememberCoroutineScope()
    val op=when(section){14->"queue";15->if(appeals)"appeals" else "limits";16->"health";else->"delegates"}
    LaunchedEffect(section,revision,appeals) {
        loading=true; message=""
        val result=api?.ownerOperation(op)
        if(section==16) { health=runCatching { result?.asJsonObject }.getOrNull(); cleanup=api?.cleanupStats() } else rows=result.asRows()
        if(section==16) crashes=api?.crashSummary()
        if(result==null) message=api?.lastError ?: "تعذر الاتصال"
        loading=false
    }
    fun confirm(name:String, payload:JsonObject){ action=name;args=payload }
    if(action.isNotBlank()) AlertDialog(onDismissRequest={if(!busy)action=""},title={Text("تأكيد العملية")},text={Text("سيتم تنفيذ الإجراء على الخادم وتسجيله في سجل الإدارة.")},confirmButton={TextButton(enabled=!busy,onClick={
        busy=true
        scope.launch { try {
            val result=api?.ownerOperation(action,args)
            if(result.confirmed()){action="";body="";revision++}else message=api?.lastError?:"لم يؤكد الخادم العملية"
        }finally{busy=false} }
    }){Text("تنفيذ")}},dismissButton={TextButton(enabled=!busy,onClick={action=""}){Text("إلغاء")}})
    LazyColumn(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)){
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ OutlinedButton(onClick={revision++},enabled=!loading&&!busy){Text("تحديث")}; if(loading||busy) CircularProgressIndicator(Modifier.size(24.dp)) }; if(message.isNotBlank()) Text(message,color=MaterialTheme.colorScheme.error) }
        if(section==14) item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("جدولة إعلان أو منشور رسمي؛ ينفذ الخادم المهمة عند حلول الموعد.")
                Row { listOf("ANNOUNCEMENT" to "إعلان","POST" to "منشور").forEach{(v,l)->FilterChip(selected=mode==v,onClick={mode=v},label={Text(l)})} }
                if(mode=="ANNOUNCEMENT") OutlinedTextField(title,{title=it},Modifier.fillMaxWidth(),label={Text("العنوان")})
                OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("النص")})
                OutlinedTextField(date,{date=it},Modifier.fillMaxWidth(),label={Text("الموعد مع المنطقة الزمنية")},placeholder={Text("2026-12-04T12:00:00+03:00")})
                val valid=runCatching{OffsetDateTime.parse(date).toInstant().isAfter(java.time.Instant.now())}.getOrDefault(false)
                Button(enabled=!busy&&valid&&body.isNotBlank()&&(mode=="POST"||title.isNotBlank()),onClick={confirm("schedule",ownerArgs("kind" to mode,"title" to title,"reason" to body,"at" to date))}){Text("جدولة")}
            }
        }
        if(section==15) item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(!reviewerOnly) Row { FilterChip(selected=!appeals,onClick={appeals=false},label={Text("القيود")});FilterChip(selected=appeals,onClick={appeals=true},label={Text("الاعتراضات")}) }
                if(!appeals){
                    Text("معرّف المستخدم من ملفه الإداري")
                    OutlinedTextField(id,{id=it},Modifier.fillMaxWidth(),label={Text("معرّف المستخدم")})
                    listOf("POST" to "النشر","COMMENT" to "التعليق","MESSAGE" to "المراسلة","MEDIA" to "إرفاق الوسائط").chunked(2).forEach{pair->Row { pair.forEach{(v,l)->FilterChip(selected=mode==v,onClick={mode=v},label={Text(l)})} }}
                    OutlinedTextField(hours,{hours=it},label={Text("المدة بالساعات؛ فارغ = دائم")})
                }
                OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("سبب الإجراء أو قرار الاعتراض")})
                if(!appeals) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button(enabled=validUuid(id)&&body.trim().length>=3&&(hours.isBlank()||(hours.toIntOrNull() ?: 0) in 1..8760)&&!busy,onClick={val a=ownerArgs("id" to id,"feature" to mode,"reason" to body);if(hours.isNotBlank())a.addProperty("hours",hours.toInt());confirm("limit",a)}){Text("تقييد")}
                    OutlinedButton(enabled=validUuid(id)&&body.trim().length>=3&&!busy,onClick={confirm("warn",ownerArgs("id" to id,"reason" to body))}){Text("تحذير")}
                }
            }
        }
        if(section==17) item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("تعيين مشرف محدود الصلاحيات يتطلب جلسة تحقق ثنائي AAL2. لا تمنح هذه الأدوار صلاحية المالك.")
                OutlinedTextField(id,{id=it},Modifier.fillMaxWidth(),label={Text("معرّف المستخدم")})
                Row { listOf("SUPPORT" to "الدعم","REVIEWER" to "الاعتراضات").forEach{(v,l)->FilterChip(selected=mode==v,onClick={mode=v},label={Text(l)})} }
                Button(enabled=validUuid(id)&&!busy,onClick={confirm("delegate",ownerArgs("id" to id,"value" to mode))}){Text("تعيين")}
            }
        }
        if(section==16) item {
            Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("حالة قاعدة البيانات",style=MaterialTheme.typography.titleLarge)
                listOf("database" to "الاتصال","server_time" to "وقت الخادم","storage_bytes" to "حجم الوسائط بالبايت","pending_publications" to "عمليات النشر المنتظرة","failed_publications" to "عمليات النشر الفاشلة","pending_appeals" to "الاعتراضات المفتوحة","last_metrics" to "آخر لقطة إحصائية").forEach{(key,label)->Text(label+": "+(health?.str(key).orEmpty().ifBlank{"—"}))}
                listOf("pending" to "تنظيف الوسائط المنتظر","done" to "عمليات التنظيف المكتملة","failed" to "عمليات التنظيف الفاشلة","skipped" to "ملفات محفوظة احتياطًا بسبب التغيير أو وجود مرجع").forEach{(key,label)->Text(label+": "+(cleanup?.str(key).orEmpty().ifBlank{"—"}))}
                Text("التقارير المرسلة بموافقة المستخدم خلال آخر 30 يومًا",style=MaterialTheme.typography.titleMedium)
                if(crashes==null) Text("تعذر تحميل تقارير الأعطال") else if(crashes.orEmpty().isEmpty()) Text("لا توجد تقارير مرسلة")
                crashes.orEmpty().forEach { row -> Text(row.str("category")+" • Android SDK "+row.str("sdk")+" • "+row.str("app_version")+" • "+row.str("events")) }
                Text("هذه التقارير اختيارية ولا تمثل جميع الأعطال أو توفر جميع الخدمات الخارجية.",style=MaterialTheme.typography.bodySmall)
            }}
        }
        if(section!=16) items(rows.orEmpty()){row->
            Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                when(section){
                    14->{Text(row.str("kind")+" • "+row.str("status"));Text(row.str("title"));Text(row.str("body"));Text(row.str("publish_at"));if(row.str("status")=="PENDING") TextButton(onClick={confirm("cancel",ownerArgs("id" to row.str("id")))}){Text("إلغاء الجدولة")}}
                    15->if(appeals){Text(row.str("status")+" • "+row.str("created_at"));Text(row.str("reason"));Text(row.str("decision"));if(row.str("status")=="PENDING")Row{listOf("ACCEPTED" to "قبول","REJECTED" to "رفض").forEach{(v,l)->TextButton(enabled=body.trim().length>=3,onClick={confirm("decide",ownerArgs("id" to row.str("id"),"value" to v,"reason" to body))}){Text(l)}}}}else{Text(row.str("user_id"));Text(row.str("feature")+" • "+row.str("reason"));Text("الانتهاء: "+row.str("expires_at").ifBlank{"دائم"});TextButton(enabled=body.trim().length>=3,onClick={confirm("unlimit",ownerArgs("id" to row.str("user_id"),"feature" to row.str("feature"),"reason" to body))}){Text("رفع القيد")}}
                    17->{Text(row.str("display_name").ifBlank{row.str("user_id")});Text(row.str("role"));TextButton(onClick={confirm("undelegate",ownerArgs("id" to row.str("user_id")))}){Text("إلغاء الصلاحية")}}
                }
            }}
        }
        if(section!=16&&rows?.isEmpty()==true&&!loading)item{Text("لا توجد سجلات")}
    }
}

@Composable internal fun OwnerHistoryPanel(api:SupabaseOwnerAdminDataSource?, stats:JsonObject?,modifier:Modifier=Modifier){
    var history by remember{mutableStateOf<List<JsonObject>?>(null)}
    var range by remember{mutableIntStateOf(7)}
    var metric by remember{mutableStateOf("users")}
    var revision by remember{mutableIntStateOf(0)}
    LaunchedEffect(api,revision){history=api?.ownerOperation("history").asRows()}
    val days=history.orEmpty().takeLast(range)
    val points=days.mapNotNull{row->runCatching{row.str("day") to row.getAsJsonObject("metrics").get(metric).asLong}.getOrNull()}
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(7.dp)){
        Text("سجل النمو اليومي (UTC)",style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(7,30,90).forEach{n->FilterChip(selected=range==n,onClick={range=n},label={Text(n.toString()+" يوم")})};TextButton(onClick={revision++}){Text("تحديث")}}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("users" to "المستخدمون","posts" to "المنشورات","clips" to "الريلز","stories" to "القصص","groups" to "المجموعات","worlds" to "العوالم").forEach{(k,label)->FilterChip(selected=metric==k,onClick={metric=k},label={Text(label)})}}
        if(history==null)Text("لم يتم تحميل السجل")
        else if(points.size<2)Text("بدأ التسجيل اليومي؛ لا توجد نقطتان زمنيتان للمقارنة بعد.")
        else{
            Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("آخر قيمة: "+points.last().second,style=MaterialTheme.typography.headlineSmall)
                val lineColor=MaterialTheme.colorScheme.primary
                val guideColor=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.20f)
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(104.dp)){
                    val lo=points.minOf{it.second}.toDouble()
                    val hi=points.maxOf{it.second}.toDouble()
                    val spread=(hi-lo).coerceAtLeast(1.0)
                    val margin=8.dp.toPx()
                    for(i in 0..3){val y=margin+(size.height-2*margin)*i/3;drawLine(guideColor,androidx.compose.ui.geometry.Offset(margin,y),androidx.compose.ui.geometry.Offset(size.width-margin,y))}
                    val positions=points.mapIndexed{i,v->androidx.compose.ui.geometry.Offset(margin+(size.width-2*margin)*i/(points.size-1),size.height-margin-((v.second-lo)/spread*(size.height-2*margin)).toFloat())}
                    positions.zipWithNext().forEach{(x,y)->drawLine(lineColor,x,y,strokeWidth=3.dp.toPx())}
                    positions.forEach{drawCircle(lineColor,3.dp.toPx(),it)}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(points.first().first,style=MaterialTheme.typography.labelSmall);Text(points.last().first,style=MaterialTheme.typography.labelSmall)}
                Text("البداية: "+points.first().second+" • النهاية: "+points.last().second,style=MaterialTheme.typography.bodySmall)
            }}
        }
        OwnerMetricsPanel(stats,Modifier.weight(1f))
    }
}

@Composable internal fun OwnerHelpdeskPanel(api:SupabaseOwnerAdminDataSource?,owner:Boolean,modifier:Modifier=Modifier){
    var tickets by remember{mutableStateOf<List<JsonObject>?>(null)}
    var thread by remember{mutableStateOf<List<JsonObject>?>(null)}
    var selected by remember{mutableStateOf<JsonObject?>(null)}
    var appeals by remember{mutableStateOf(false)}
    var appealRows by remember{mutableStateOf<List<JsonObject>?>(null)}
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var title by remember{mutableStateOf("")}
    var body by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("IN_PROGRESS")}
    val scope=rememberCoroutineScope()
    suspend fun call(op:String,args:JsonObject=JsonObject()):JsonElement?=if(owner)api?.ownerOperation(op,args)else api?.helpdeskOperation(op,args)
    LaunchedEffect(revision,selected,appeals){
        loading=true;error=""
        if(appeals) appealRows=call("appeals").asRows()
        else if(selected==null)tickets=call("tickets").asRows()
        else thread=call("thread",ownerArgs("id" to selected!!.str("id"))).asRows()
        if((if(appeals)appealRows else if(selected==null)tickets else thread)==null)error=api?.lastError?:"تعذر تحميل البيانات"
        loading=false
    }
    fun send(op:String,args:JsonObject){if(busy)return;busy=true;scope.launch{try{val result=call(op,args);if(result.confirmed()){body="";title="";revision++}else error=api?.lastError?:"تعذر تنفيذ العملية"}finally{busy=false}}}
    LazyColumn(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
        item{Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){OutlinedButton(onClick={revision++},enabled=!busy){Text("تحديث")};if(selected!=null)TextButton(onClick={selected=null;body=""}){Text("الطلبات")};if(!owner)TextButton(onClick={appeals=!appeals;selected=null;body=""}){Text(if(appeals)"الدعم" else "الاعتراضات")}};if(loading||busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}
        if(appeals){
            item{OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("سبب الاعتراض")});Button(enabled=body.trim().length in 10..2000&&!busy,onClick={send("appeal",ownerArgs("body" to body))}){Text("إرسال اعتراض")}}
            items(appealRows.orEmpty()){row->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(row.str("status"));Text(row.str("reason"));Text(row.str("decision"))}}}
        }else if(selected==null){
            if(!owner)item{Column{OutlinedTextField(title,{title=it},Modifier.fillMaxWidth(),label={Text("موضوع الطلب")});OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("التفاصيل")});Button(enabled=title.isNotBlank()&&body.isNotBlank()&&!busy,onClick={send("create",ownerArgs("title" to title,"body" to body))}){Text("فتح تذكرة")}}}
            items(tickets.orEmpty(),key={it.str("id")}){row->Card(onClick={selected=row;body="";thread=null},modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(row.str("subject"),style=MaterialTheme.typography.titleMedium);Text(row.str("status")+" • "+row.str("created_at"));Text(row.str("message").take(160))}}}
        }else{
            val ticket=selected!!
            item{Text(ticket.str("subject"),style=MaterialTheme.typography.titleLarge);Text(ticket.str("message"));if(ticket.str("admin_reply").isNotBlank()&&thread.orEmpty().none{it.str("body")==ticket.str("admin_reply")})Text("رد سابق: "+ticket.str("admin_reply"))}
            item { SupportAttachmentPanel(api, ticket.str("id"), enabled = !busy) }
            items(thread.orEmpty(),key={it.str("id")}){row->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(if(row.str("sender_kind")=="STAFF")"دعم Nexa" else "المستخدم",style=MaterialTheme.typography.labelLarge);Text(row.str("body"));Text(row.str("created_at"),style=MaterialTheme.typography.labelSmall)}}}
            item{if(owner)Row{listOf("IN_PROGRESS" to "معالجة","RESOLVED" to "محلول","CLOSED" to "مغلق").forEach{(v,l)->FilterChip(selected=status==v,onClick={status=v},label={Text(l)})}};OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("رد جديد")});Button(enabled=body.isNotBlank()&&!busy,onClick={send("reply",if(owner)ownerArgs("id" to ticket.str("id"),"reason" to body,"value" to status)else ownerArgs("id" to ticket.str("id"),"body" to body))}){Text("إرسال")}}
        }
    }
}
