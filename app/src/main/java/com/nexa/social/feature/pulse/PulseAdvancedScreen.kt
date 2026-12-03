package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.Instant

private fun JsonObject.value(k:String)=runCatching{get(k)?.takeUnless{it.isJsonNull}?.asString.orEmpty()}.getOrDefault("")
private fun JsonObject.list(k:String)=runCatching{getAsJsonArray(k).map{it.asJsonObject}}.getOrDefault(emptyList())
private fun params(vararg values:Pair<String,String>)=JsonObject().apply{values.forEach{(k,v)->addProperty(k,v)}}
private fun String.emblem()=when(this){"star"->"★";"shield"->"🛡";"flame"->"🔥";else->"👑"}
@Composable
internal fun PulseAdvancedScreen(section:String,repo:SupabaseDailyPulseRepository?,onBack:()->Unit,onOpen:(String)->Unit){
    var selected by rememberSaveable{mutableStateOf("")}
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var uid by remember{mutableStateOf("")}
    var rows by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var other by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var third by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var flags by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var owner by remember{mutableStateOf<JsonObject?>(null)}
    var friends by remember{mutableStateOf<List<PulseFriend>>(emptyList())}
    var title by rememberSaveable{mutableStateOf("")}
    var body by rememberSaveable{mutableStateOf("")}
    var emblem by rememberSaveable{mutableStateOf("crown")}
    var privateKingdom by rememberSaveable{mutableStateOf(false)}
    var track by rememberSaveable{mutableStateOf("")}
    var choice by rememberSaveable{mutableIntStateOf(-1)}
    var editing by rememberSaveable{mutableStateOf(false)}
    var ownerTab by rememberSaveable{mutableStateOf("reports")}
    var actionId by rememberSaveable{mutableStateOf("")}
    var actionValue by rememberSaveable{mutableStateOf("")}
    var confirmAction by rememberSaveable{mutableStateOf("")}
    var eventKind by rememberSaveable{mutableStateOf("custom")}
    var eventDelay by rememberSaveable{mutableIntStateOf(0)}
    var eventDuration by rememberSaveable{mutableIntStateOf(1440)}
    var upcoming by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    val scope=rememberCoroutineScope()
    val back:()->Unit={if(selected.isNotBlank()||editing){selected="";editing=false;body="";title="";choice=-1}else onBack()}
    BackHandler(onBack=back)
    LaunchedEffect(section,selected,revision){
        loading=true;error=false
        val r=repo
        if(r==null){error=true;loading=false;return@LaunchedEffect}
        uid=r.leagueUid().orEmpty()
        if(uid.isBlank()){error=true;loading=false;return@LaunchedEffect}
        do{
            if(!busy){
                suspend fun read(name:String,id:String=""):List<JsonObject>{
                    val result=r.pulseModuleRows(name,id)
                    if(result==null)error=true
                    return result.orEmpty()
                }
                flags=read("flags")
                when(section){
                    "kingdoms"->{rows=read("kingdoms");other=read("kingdom_mine");third=if(selected.isBlank())read("kingdom_invites") else read("kingdom_members",selected);friends=r.loadMutualFriends().orEmpty()}
                    "academy"->{rows=read("academy");other=read("academy_progress")}
                    "justice"->{rows=read("appeals");val history=r.cityRows("passport");if(history==null)error=true;other=history.orEmpty()}
                    "pulse_notices"->{rows=read("notices");other=read("preferences")}
                    "projects"->{rows=read("projects");other=if(selected.isBlank())emptyList() else read("parts",selected)}
                    "pulse_admin"->{owner=runCatching{r.pulseModuleRpc("pulse_owner_data")?.asJsonObject}.getOrNull();if(owner==null)error=true;else{rows=read("live_events");other=read("live_streams");upcoming=runCatching{r.pulseModuleRpc("pulse_owner_upcoming_events")?.asJsonArray?.map{it.asJsonObject}}.getOrNull().orEmpty()}}
                }
                loading=false
            }
            if(section=="pulse_notices"||section=="projects"&&selected.isNotBlank())delay(15000)else break
        }while(true)
    }
    fun run(action:suspend ()->Boolean,done:()->Unit={}){
        if(busy||repo==null)return
        busy=true;message=""
        scope.launch{
            val ok=action();busy=false
            message=if(ok)"تم تنفيذ العملية" else "تعذر التنفيذ؛ تحقق من الشروط والاتصال."
            if(ok){done();revision++}
        }
    }
    fun write(action:String,id:String="",v:String="",extra:String="",done:()->Unit={}){
        val r=repo?:return
        run({r.pulseModuleWrite(action,id,v,extra)},done)
    }
    fun kingdom(action:String,id:String="",user:String="",done:()->Unit={}){
        val r=repo?:return
        val args=params("p_action" to action,"p_name" to title,"p_description" to body,"p_emblem" to emblem).apply{
            addProperty("p_private",privateKingdom)
            if(id.isNotBlank())addProperty("p_id",id)
            if(user.isNotBlank())addProperty("p_user",user)
        }
        run({runCatching{r.pulseModuleRpc("pulse_kingdom_action",args)?.asBoolean==true}.getOrDefault(false)},done)
    }
    fun admin(action:String,id:String,v:String="",extra:String="",done:()->Unit={}){
        val r=repo?:return
        run({runCatching{r.pulseModuleRpc("pulse_owner_action",params("p_action" to action,"p_id" to id,"p_value" to v,"p_extra" to extra))?.asBoolean==true}.getOrDefault(false)},done)
    }
    val heading=when(section){"kingdoms"->"ممالك النبض";"academy"->"أكاديمية النبض";"justice"->"مركز العدالة";"pulse_notices"->"إشعارات النبض";"projects"->"مشاريع التعاون";else->"إدارة نبض نيكسا"}
    val flagKey=if(section=="projects")"collab" else section
    val paused=flags.any{it.value("key")==flagKey&&it.value("enabled")=="false"}
    Column(Modifier.fillMaxSize().background(PulseCityDesign.background)){
        NexaTopBar(title=heading,onBack=back,actions={TextButton(onClick={revision++},enabled=!busy){Text("تحديث")}})
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(loading||busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            if(error)item{PulseGlassCard(accent=PulseCityDesign.pink){Text(if(section=="pulse_admin")"اللوحة متاحة لمالك التطبيق فقط، أو تعذر الاتصال." else "تعذر تحميل بعض البيانات.");TextButton(onClick={revision++}){Text("إعادة المحاولة")}}}
            if(message.isNotBlank())item{Text(message,color=PulseCityDesign.cyan)}
            if(paused)item{Text("هذه الميزة متوقفة مؤقتًا من الإدارة.",color=PulseCityDesign.gold)}
            when(section){
                "kingdoms"->{
                    val k=rows.firstOrNull{it.value("id")==selected}
                    if(selected.isBlank()){
                        item{PulseGlassCard(accent=PulseCityDesign.gold){
                            Text("👑 ممالك دائمة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                            Text("أنشئ فريقًا أو انضم إلى مملكة. الحد الأقصى 100 عضو للمملكة.")
                            if(!editing)PulseActionButton(onClick={title="";body="";editing=true},enabled=!paused&&!busy,modifier=Modifier.fillMaxWidth()){Text("إنشاء مملكة")}
                        }}
                        if(editing)item{PulseGlassCard{
                            OutlinedTextField(title,{title=it.take(60)},label={Text("اسم المملكة")},modifier=Modifier.fillMaxWidth())
                            OutlinedTextField(body,{body=it.take(500)},label={Text("الوصف")},modifier=Modifier.fillMaxWidth())
                            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("crown","star","shield","flame")){e->FilterChip(selected=emblem==e,onClick={emblem=e},label={Text(e.emblem())})}}
                            Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){Text("خاصة بالدعوة");Switch(checked=privateKingdom,onCheckedChange={privateKingdom=it})}
                            PulseActionButton(onClick={kingdom("create"){editing=false;title="";body=""}},enabled=!paused&&!busy&&!error&&title.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text("إنشاء")}
                        }}
                        items(rows,key={it.value("id")}){row->
                            val id=row.value("id")
                            PulseGlassCard(onClick={selected=id;editing=false;body="";title=""}){
                                Text(row.value("emblem").emblem()+" "+row.value("name"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                                Text(row.value("description"))
                                Text(if(other.any{it.value("kingdom_id")==id})"عضو" else if(third.any{it.value("kingdom_id")==id})"دعوة واردة" else if(row.value("private")=="true")"خاصة" else "عامة",color=PulseCityDesign.cyan)
                            }
                        }
                        if(!loading&&!error&&rows.isEmpty())item{Text("لا توجد ممالك متاحة بعد.")}
                    }else if(k!=null){
                        val leader=k.value("owner_id")==uid
                        val member=other.any{it.value("kingdom_id")==selected}
                        item{PulseGlassCard(accent=PulseCityDesign.gold){
                            Text(k.value("emblem").emblem()+" "+k.value("name"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(k.value("description"))
                            Text(if(leader)"أنت قائد المملكة" else if(member)"أنت عضو" else "لست عضوًا",color=PulseCityDesign.cyan)
                            if(!member)PulseActionButton(onClick={kingdom("join",selected)},enabled=!paused&&!busy&&!error,modifier=Modifier.fillMaxWidth()){Text("الانضمام / قبول الدعوة")}
                            if(!member&&k.value("private")=="true")TextButton(onClick={kingdom("decline",selected){selected=""}},enabled=!busy){Text("رفض الدعوة")}
                            if(member&&!leader)TextButton(onClick={confirmAction="leave";actionId=selected},enabled=!busy){Text("مغادرة المملكة")}
                            if(leader)TextButton(onClick={editing=!editing;title=k.value("name");body=k.value("description");emblem=k.value("emblem");privateKingdom=k.value("private")=="true"}){Text("تعديل المملكة")}
                            if(member)TextButton(onClick={onOpen("team")}){Text("تحديات الفرق العامة")}
                        }}
                        if(leader&&editing)item{PulseGlassCard{
                            OutlinedTextField(title,{title=it.take(60)},label={Text("الاسم")},modifier=Modifier.fillMaxWidth());OutlinedTextField(body,{body=it.take(500)},label={Text("الوصف")},modifier=Modifier.fillMaxWidth())
                            LazyRow{items(listOf("crown","star","shield","flame")){e->FilterChip(selected=emblem==e,onClick={emblem=e},label={Text(e.emblem())})}}
                            Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){Text("خاصة");Switch(privateKingdom,{privateKingdom=it})}
                            PulseActionButton(onClick={kingdom("edit",selected){editing=false}},enabled=!busy&&title.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text("حفظ التعديلات")}
                        }}
                        if(member){
                            item{Text("الأعضاء ("+third.size+")",fontWeight=FontWeight.Bold)}
                            items(third,key={it.value("user_id")}){m->PulseGlassCard{
                                Text(m.value("display_name"),fontWeight=FontWeight.Bold);Text(if(m.value("role")=="leader")"قائد" else "عضو")
                                if(leader&&m.value("user_id")!=uid)TextButton(onClick={confirmAction="remove";actionId=m.value("user_id")},enabled=!busy){Text("إزالة العضو")}
                            }}
                        }
                        if(leader)item{PulseGlassCard{Text("دعوة الأصدقاء",fontWeight=FontWeight.Bold);friends.filter{f->third.none{it.value("user_id")==f.id}}.forEach{f->TextButton(onClick={kingdom("invite",selected,f.id)},enabled=!paused&&!busy){Text(f.displayName)}}}}
                    }
                }
                "academy"->{
                    val lesson=rows.firstOrNull{it.value("id")==selected}
                    if(lesson==null){
                        item{PulseGlassCard(accent=PulseCityDesign.cyan){Text("أكاديمية النبض",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("أكمل الدروس بالتدرج. يمكن إعادة محاولة الاختبار للتعلم.");Text("أكملت "+other.size+" من "+rows.size+" درسًا");if(rows.isNotEmpty())LinearProgressIndicator(progress={other.size.toFloat()/rows.size},modifier=Modifier.fillMaxWidth())}}
                        item{LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("")+rows.map{it.value("track")}.distinct()){name->FilterChip(selected=track==name,onClick={track=name},label={Text(name.ifBlank{"الكل"})})}}}
                        items(rows.filter{track.isBlank()||it.value("track")==track},key={it.value("id")}){l->
                            val passed=other.any{it.value("lesson_id")==l.value("id")}
                            val locked=rows.any{it.value("track")==l.value("track")&&(it.value("level").toIntOrNull()?:0)<(l.value("level").toIntOrNull()?:0)&&other.none{p->p.value("lesson_id")==it.value("id")}}
                            PulseGlassCard(onClick=if(locked||paused)null else {{selected=l.value("id");choice=-1}}){
                                Text(l.value("title"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge);Text(l.value("track")+" • المستوى "+l.value("level"));Text(if(passed)"✓ مكتمل" else if(locked)"أكمل المستوى السابق" else "ابدأ الدرس",color=PulseCityDesign.cyan)
                            }
                        }
                    }else item{PulseGlassCard(accent=PulseCityDesign.purple){
                        Text(lesson.value("title"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(lesson.value("lesson"))
                        Text(lesson.value("question"),fontWeight=FontWeight.Bold)
                        val choices=runCatching{lesson.getAsJsonArray("options").map{it.asString}}.getOrDefault(emptyList())
                        choices.forEachIndexed{i,label->OutlinedButton(onClick={choice=i},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text((if(choice==i)"✓  " else "")+label)}}
                        val r=repo
                        PulseActionButton(onClick={
                            if(r!=null&&!busy){busy=true;scope.launch{
                                val result=runCatching{r.pulseModuleRpc("pulse_academy_answer",params("p_lesson" to selected).apply{addProperty("p_choice",choice)})?.asJsonObject?.get("correct")?.asBoolean}.getOrNull()
                                busy=false;message=when(result){true->"إجابة صحيحة؛ تم حفظ تقدمك.";false->"إجابة غير صحيحة، حاول مجددًا.";null->"تعذر التحقق من الإجابة."};if(result==true)revision++
                            }}
                        },enabled=choice>=0&&!paused&&!busy&&!error,modifier=Modifier.fillMaxWidth()){Text("تأكيد الإجابة")}
                    }}
                }
                "justice"->{
                    item{PulseGlassCard(accent=PulseCityDesign.gold){
                        Text("مراجعة عادلة للنتائج",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        Text("يمكن للمشاركين تقديم اعتراض واحد خلال 14 يومًا من انتهاء المنافسة. القرار يراجعه المالك.")
                        val eligible=other.filter{r->val e=runCatching{r.getAsJsonObject("pulse_league_events")}.getOrNull();val end=runCatching{Instant.parse(e?.value("ends_at"))}.getOrNull();end!=null&&end<=Instant.now()&&end>Instant.now().minusSeconds(14*86400)&&rows.none{it.value("event_id")==r.value("event_id")}}
                        eligible.forEach{r->FilterChip(selected=selected==r.value("event_id"),onClick={selected=r.value("event_id")},label={Text(runCatching{r.getAsJsonObject("pulse_league_events").value("title")}.getOrDefault("منافسة"))})}
                        if(eligible.isEmpty())Text("لا توجد منافسات مؤهلة للاعتراض حاليًا.")
                        OutlinedTextField(body,{body=it.take(500)},label={Text("سبب الاعتراض")},modifier=Modifier.fillMaxWidth(),minLines=3)
                        PulseActionButton(onClick={write("appeal",selected,body){selected="";body=""}},enabled=selected.isNotBlank()&&body.trim().length>=10&&!busy&&!error,modifier=Modifier.fillMaxWidth()){Text("إرسال الاعتراض")}
                    }}
                    items(rows,key={it.value("id")}){a->PulseGlassCard{Text(a.value("reason"));Text(when(a.value("status")){"accepted"->"مقبول";"rejected"->"مرفوض";else->"قيد المراجعة"},color=PulseCityDesign.gold);if(a.value("decision").isNotBlank())Text(a.value("decision"))}}
                }
                "pulse_notices"->{
                    item{PulseGlassCard{
                        Text("تفضيلات التنبيهات داخل التطبيق",fontWeight=FontWeight.Bold)
                        listOf("reminders" to "مواعيد الفعاليات","invites" to "الدعوات","gifts" to "الهدايا","results" to "النتائج والاعتراضات").forEach{(key,label)->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Switch(checked=other.firstOrNull()?.value(key)!="false",onCheckedChange={write("preference",key,it.toString())},enabled=!busy&&!error)}
                        }
                    }}
                    items(rows,key={it.value("id")}){n->PulseGlassCard(accent=if(n.value("read_at").isBlank())PulseCityDesign.cyan else PulseCityDesign.outline){
                        Text(n.value("title"),fontWeight=FontWeight.Bold);Text(n.value("body"));Text(n.value("created_at").take(10),color=PulseCityDesign.muted)
                        TextButton(onClick={write("notice_read",n.value("id")){onOpen(n.value("route"))}},enabled=!busy){Text("فتح")}
                    }}
                    if(!loading&&!error&&rows.isEmpty())item{Text("لا توجد إشعارات جديدة.")}
                    item{TextButton(onClick={onOpen("global_notifications")}){Text("إشعارات نيكسا العامة")}}
                }
                "projects"->{
                    val project=rows.firstOrNull{it.value("id")==selected}
                    if(project==null){
                        item{PulseGlassCard(accent=PulseCityDesign.purple){
                            Text("مشاريع وقصص مشتركة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("أضف مساهمات متتابعة في مشروع عام.")
                            OutlinedTextField(title,{title=it.take(100)},label={Text("اسم المشروع")},modifier=Modifier.fillMaxWidth())
                            OutlinedTextField(body,{body=it.take(500)},label={Text("الوصف")},modifier=Modifier.fillMaxWidth())
                            PulseActionButton(onClick={write("project",v=title,extra=body){title="";body=""}},enabled=!paused&&!busy&&!error&&title.trim().length>=3&&body.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text("إنشاء مشروع")}
                            TextButton(onClick={onOpen("collab")}){Text("تحديات التعاون")}
                        }}
                        items(rows,key={it.value("id")}){p->PulseGlassCard(onClick={selected=p.value("id");body=""}){Text(p.value("title"),fontWeight=FontWeight.Bold);Text(p.value("description"));Text(if(p.value("closed")=="true")"مغلق" else "مفتوح للمساهمات",color=PulseCityDesign.cyan)}}
                    }else{
                        item{PulseGlassCard(accent=PulseCityDesign.cyan){Text(project.value("title"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(project.value("description"));if(project.value("owner_id")==uid&&project.value("closed")!="true")TextButton(onClick={confirmAction="close";actionId=selected}){Text("إغلاق المشروع")}}}
                        items(other,key={it.value("id")}){part->PulseGlassCard{Text(part.value("display_name"),fontWeight=FontWeight.Bold);Text(part.value("body"));Text(part.value("created_at").take(10),color=PulseCityDesign.muted)}}
                        if(project.value("closed")!="true")item{PulseGlassCard{
                            OutlinedTextField(body,{body=it.take(1000)},label={Text("أضف مساهمتك")},modifier=Modifier.fillMaxWidth(),minLines=3)
                            PulseActionButton(onClick={write("part",selected,body){body=""}},enabled=!paused&&!busy&&!error&&body.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text("إضافة مساهمة")}
                        }}
                    }
                }
                "pulse_admin"->{
                    val data=owner
                    if(data!=null){
                        item{PulseGlassCard(accent=PulseCityDesign.gold){
                            Text("لوحة المالك",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("المنافسات: "+data.value("events")+" • المشاركات: "+data.value("entries"));Text("الممالك: "+data.value("kingdoms")+" • الطلاب: "+data.value("students"))
                            LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("reports" to "البلاغات","appeals" to "الاعتراضات","catalog" to "المتجر","flags" to "الميزات","events" to "الفعاليات","streams" to "البث","audit" to "السجل")){(key,label)->FilterChip(selected=ownerTab==key,onClick={ownerTab=key},label={Text(label)})}}
                        }}
                        when(ownerTab){
                            "reports"->items(data.list("reports")){r->PulseGlassCard{Text(r.value("body"));Text("البلاغ: "+r.value("reason"));Text(r.value("status"));if(r.value("status")=="pending"){TextButton(onClick={confirmAction="hide_anon";actionId=r.value("post_id")}){Text("إخفاء المنشور")};TextButton(onClick={admin("dismiss_anon",r.value("post_id"),r.value("reporter_id"))},enabled=!busy){Text("رفض البلاغ")}}}}
                            "appeals"->items(data.list("appeals")){a->PulseGlassCard{Text(a.value("reason"));Text(a.value("status"));if(a.value("status")=="pending"){TextButton(onClick={confirmAction="resolve_appeal";actionId=a.value("id");actionValue="accepted";body=""}){Text("قبول")};TextButton(onClick={confirmAction="resolve_appeal";actionId=a.value("id");actionValue="rejected";body=""}){Text("رفض")}}}}
                            "catalog"->items(data.list("catalog")){c->PulseGlassCard{Text(c.value("title"),fontWeight=FontWeight.Bold);Text(c.value("price")+" عملة");Switch(checked=c.value("active")=="true",onCheckedChange={admin("catalog_toggle",c.value("id"),it.toString())},enabled=!busy);TextButton(onClick={confirmAction="catalog_price";actionId=c.value("id");body=c.value("price")}){Text("تعديل السعر")}}}
                            "flags"->items(data.list("flags")){f->PulseGlassCard{Text(f.value("key"));Switch(checked=f.value("enabled")=="true",onCheckedChange={admin("feature",f.value("key"),it.toString())},enabled=!busy)}}
                            "events"->{
                                item{PulseGlassCard{
                                    Text("جدولة منافسة رسمية",fontWeight=FontWeight.Bold)
                                    LazyRow{items(listOf("custom" to "عام","world" to "عوالم","team" to "فرق","creative" to "إبداع","live" to "تفاعلي","lightning" to "برق","talent" to "مواهب","opinion" to "رأي","country" to "دول","collab" to "تعاون","charity" to "مبادرة")){(key,label)->FilterChip(selected=eventKind==key,onClick={eventKind=key;eventDuration=if(key=="lightning")15 else 1440},label={Text(label)})}}
                                    OutlinedTextField(title,{title=it.take(100)},label={Text("العنوان")},modifier=Modifier.fillMaxWidth())
                                    OutlinedTextField(body,{body=it.take(500)},label={Text("الوصف")},modifier=Modifier.fillMaxWidth())
                                    Text("وقت بدء المنافسة")
                                    LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){items(listOf(0 to "الآن",15 to "بعد 15 دقيقة",60 to "بعد ساعة",1440 to "غداً",10080 to "بعد أسبوع")){(value,label)->FilterChip(selected=eventDelay==value,onClick={eventDelay=value},label={Text(label)})}}
                                    Text("مدة المنافسة")
                                    LazyRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){items(if(eventKind=="lightning")listOf(5 to "5 دقائق",15 to "15 دقيقة",30 to "30 دقيقة") else listOf(60 to "ساعة",1440 to "يوم",10080 to "أسبوع",43200 to "30 يوماً")){(value,label)->FilterChip(selected=eventDuration==value,onClick={eventDuration=value},label={Text(label)})}}
                                    PulseActionButton(onClick={
                                        val r=repo
                                        if(r!=null)run({runCatching{r.pulseModuleRpc("pulse_owner_schedule_event",params("p_kind" to eventKind,"p_title" to title.trim(),"p_description" to body.trim()).apply{addProperty("p_delay_minutes",eventDelay);addProperty("p_duration_minutes",eventDuration)})?.asBoolean==true}.getOrDefault(false)}){title="";body=""}
                                    },enabled=!busy&&title.trim().length>=3&&body.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text(if(eventDelay==0)"نشر الفعالية" else "جدولة الفعالية")}
                                }}
                                item{Text("الفعاليات الحالية والقادمة",fontWeight=FontWeight.Bold)}
                                if(upcoming.isEmpty())item{Text("لا توجد فعاليات مجدولة متاحة")}
                                items(upcoming,key={it.value("id")}){e->PulseGlassCard{
                                    Text(e.value("title"),fontWeight=FontWeight.Bold)
                                    Text("النوع: "+e.value("kind"))
                                    val start=runCatching{Instant.parse(e.value("starts_at"))}.getOrNull()
                                    val end=runCatching{Instant.parse(e.value("ends_at"))}.getOrNull()
                                    val format=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(java.time.ZoneId.systemDefault())
                                    Text(if(start?.isAfter(Instant.now())==true)"مجدولة" else "نشطة",color=PulseCityDesign.cyan)
                                    Text("البدء: "+(start?.let{format.format(it)}?:e.value("starts_at")))
                                    Text("الانتهاء: "+(end?.let{format.format(it)}?:e.value("ends_at")))
                                }}
                            }
                            "streams"->{
                                item{PulseGlassCard{Text("مصدر بث خارجي HLS",fontWeight=FontWeight.Bold);Text("أدخل رابط مشاهدة HTTPS ينتهي بامتداد m3u8 من مزود بث موثوق. لا تدخل مفاتيح النشر أو كلمات المرور.")}}
                                items(rows,key={it.value("id")}){e->
                                    val stream=other.firstOrNull{it.value("event_id")==e.value("id")}
                                    PulseGlassCard{
                                        Text(e.value("title"),fontWeight=FontWeight.Bold);Text(if(stream?.value("enabled")=="true")"مصدر مفعّل" else "لا يوجد مصدر مفعّل")
                                        if(actionId==e.value("id")){
                                            OutlinedTextField(body,{body=it.take(1000)},label={Text("رابط HLS للمشاهدة")},modifier=Modifier.fillMaxWidth())
                                            TextButton(onClick={
                                                val r=repo
                                                if(r!=null)run({runCatching{r.pulseModuleRpc("pulse_set_live_stream",params("p_event" to e.value("id"),"p_url" to body.trim()).apply{addProperty("p_enabled",true)})?.asBoolean==true}.getOrDefault(false)}){body="";actionId=""}
                                            },enabled=!busy&&body.startsWith("https://")&&body.contains(".m3u8")){Text("حفظ المصدر")}
                                        }else TextButton(onClick={actionId=e.value("id");body=stream?.value("stream_url").orEmpty()}){Text("ضبط المصدر")}
                                        if(stream?.value("enabled")=="true")TextButton(onClick={
                                            val r=repo
                                            if(r!=null)run({runCatching{r.pulseModuleRpc("pulse_set_live_stream",params("p_event" to e.value("id")).apply{addProperty("p_enabled",false)})?.asBoolean==true}.getOrDefault(false)})
                                        },enabled=!busy){Text("إيقاف المشاهدة")}
                                    }
                                }
                            }
                            "audit"->items(data.list("audit")){a->PulseGlassCard{Text(a.value("action"));Text(a.value("created_at"))}}
                        }
                    }
                }
            }
        }
    }
    if(confirmAction.isNotBlank())AlertDialog(onDismissRequest={confirmAction=""},title={Text("تأكيد العملية")},text={
        if(confirmAction in setOf("resolve_appeal","catalog_price"))OutlinedTextField(body,{body=it.take(500)},label={Text(if(confirmAction=="catalog_price")"السعر الجديد" else "قرار المراجعة")})else Text("هل تريد متابعة هذه العملية؟")
    },confirmButton={TextButton(onClick={
        val action=confirmAction;confirmAction=""
        when(action){"leave"->kingdom("leave",actionId){selected=""};"remove"->kingdom("remove",selected,actionId);"close"->write("close",actionId);"resolve_appeal"->admin(action,actionId,actionValue,body){"".also{body=it}};"catalog_price"->admin(action,actionId,body);"hide_anon"->admin(action,actionId)}
    },enabled=!busy&&(confirmAction!="resolve_appeal"||body.trim().length>=5)&&(confirmAction!="catalog_price"||(body.toIntOrNull()?:0) in 1..10000)){Text("تأكيد")}},dismissButton={TextButton(onClick={confirmAction=""}){Text("إلغاء")}})
}
