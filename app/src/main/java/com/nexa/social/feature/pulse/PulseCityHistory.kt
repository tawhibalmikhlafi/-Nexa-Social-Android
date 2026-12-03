package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun JsonObject.s(key:String)=runCatching{get(key)?.takeUnless{it.isJsonNull}?.asString.orEmpty()}.getOrDefault("")
private fun JsonObject.child(key:String)=runCatching{getAsJsonObject(key)}.getOrNull()
private fun JsonObject.n(key:String)=runCatching{get(key)?.asLong?:0L}.getOrDefault(0L)
private fun date(raw:String)=runCatching{DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(raw))}.getOrDefault(raw.take(10))
private fun eventRoute(kind:String)=when(kind){"weekly","monthly"->"season";"cup","cup_qualifier"->"cup";else->kind}
@Composable
internal fun PulseCityHistory(section:String,repository:SupabaseDailyPulseRepository?,onBack:()->Unit,onOpen:(String)->Unit){
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(true)}
    var error by remember{mutableStateOf(false)}
    var rows by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var second by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var claims by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var progress by remember{mutableStateOf<JsonObject?>(null)}
    var catalog by remember{mutableStateOf<List<JsonObject>>(emptyList())}
    var equipped by remember{mutableStateOf<JsonObject?>(null)}
    var uid by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    val title=when(section){"calendar"->"تقويم النبض";"missions"->"المهام اليومية والأسبوعية";"passport"->"جواز سفر النبض";"museum"->"متحف الإنجازات";else->"مشترياتي وتخصيص الهوية"}
    BackHandler(onBack=onBack)
    LaunchedEffect(section,revision){
        loading=true;error=false
        val repo=repository
        if(repo==null){loading=false;error=true;return@LaunchedEffect}
        uid=repo.leagueUid().orEmpty()
        if(uid.isBlank()){loading=false;error=true;return@LaunchedEffect}
        suspend fun read(key:String):List<JsonObject>{
            val result=repo.cityRows(key)
            if(result==null)error=true
            return result.orEmpty()
        }
        when(section){
            "calendar"->{rows=read("radar");second=read("calendar_saves")}
            "passport"->{rows=read("passport");second=read("daily_history")}
            "museum"->{rows=read("museum");second=repo.leagueRows("rewards")?:emptyList();progress=repo.leagueProgress();if(progress==null)error=true}
            "missions"->{rows=read("mission_today");second=read("mission_week");claims=read("mission_claims")}
            "inventory"->{catalog=read("catalog");rows=read("orders");equipped=read("equipped").firstOrNull()}
        }
        loading=false
    }
    fun perform(action:String,value:String){
        val repo=repository?:return
        if(busy)return
        busy=true
        scope.launch{
            val ok=repo.cityAction(action,value)
            busy=false;message=if(ok)"تم تنفيذ العملية" else "تعذر التنفيذ أو سبق الاستلام"
            if(ok)revision++
        }
    }
    Column(Modifier.fillMaxSize().background(PulseCityDesign.background)){
        NexaTopBar(title=title,onBack=onBack,actions={TextButton(onClick={revision++},enabled=!busy){Text("تحديث")}})
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(loading||busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            if(error)item{PulseGlassCard(accent=PulseCityDesign.pink){Text("تعذر تحميل بعض البيانات.");TextButton(onClick={revision++}){Text("إعادة المحاولة")}}}
            if(message.isNotBlank())item{Text(message,color=PulseCityDesign.cyan)}
            when(section){
                "calendar"->{
                    item{PulseGlassCard(accent=PulseCityDesign.gold){Text("المنافسات الحالية والقادمة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("توقيت البداية والنهاية حسب المنطقة الزمنية للجهاز. افتح قسم المسابقة للانضمام.")}}
                    items(rows.sortedBy{it.s("starts_at")},key={it.s("id")}){row->
                        PulseGlassCard(accent=PulseCityDesign.cyan){
                            Text(row.s("title"),fontWeight=FontWeight.Bold);Text("البداية: "+date(row.s("starts_at")));Text("النهاية: "+date(row.s("ends_at")));TextButton(onClick={onOpen(eventRoute(row.s("kind")))}){Text("فتح قسم المنافسة")}
                            val saved=second.any{it.s("event_id")==row.s("id")}
                            TextButton(onClick={perform(if(saved)"calendar_remove" else "calendar_save",row.s("id"))},enabled=!busy&&!error){Text(if(saved)"✓ محفوظ • إزالة" else "حفظ في تقويمي")}
                        }
                    }
                    if(!loading&&!error&&rows.isEmpty())item{Text("لا توجد فعاليات متاحة الآن.")}
                }
                "passport"->{
                    item{PulseGlassCard(accent=PulseCityDesign.purple){Text("سجل رحلتك",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("آخر 100 انضمام وآخر 100 مشاركة يومية. سجل خاص بك.")}}
                    item{Text("المنافسات التي انضممت إليها",fontWeight=FontWeight.Bold)}
                    items(rows,key={it.s("event_id")}){row->PulseGlassCard{Text(row.child("pulse_league_events")?.s("title")?:"منافسة",fontWeight=FontWeight.Bold);Text("تاريخ الانضمام: "+date(row.s("joined_at")),color=PulseCityDesign.cyan)}}
                    if(rows.isEmpty()&&!loading)item{Text("لا توجد منافسات مسجلة.")}
                    item{Text("مشاركات التحدي اليومي",fontWeight=FontWeight.Bold)}
                    items(second,key={it.s("id")}){row->PulseGlassCard{Text(row.child("pulse_prompts")?.s("title")?:"نبضة يومية");Text(date(row.s("created_at")),color=PulseCityDesign.muted)}}
                    if(second.isEmpty()&&!loading)item{Text("لا توجد مشاركات يومية بعد.")}
                }
                "museum"->{
                    item{PulseGlassCard(accent=PulseCityDesign.gold){Text("🏆 إنجازاتي",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("الانتصارات: "+(progress?.n("wins")?.toString()?:"—"));Text("أفضل سلسلة: "+(progress?.n("best_streak")?.toString()?:"—"));Text("الخبرة: "+(progress?.n("xp")?.toString()?:"—")+" XP")}}
                    item{Text("الأوسمة المكتسبة",fontWeight=FontWeight.Bold)}
                    items(rows,key={it.s("badge_id")}){row->PulseGlassCard{Text("🏅 "+when(row.s("badge_id")){"first_entry"->"أول مشاركة";"first_comment"->"أول تعليق";else->row.s("badge_id")});Text(date(row.s("earned_at")),color=PulseCityDesign.gold)}}
                    item{Text("المكافآت المستلمة",fontWeight=FontWeight.Bold)}
                    items(second,key={it.s("reward")}){row->PulseGlassCard{Text(when(row.s("reward")){"xp100"->"مئة نقطة خبرة";"streak3"->"ثلاثة أيام متتالية";"firstwin"->"أول انتصار";else->row.s("reward")});Text(date(row.s("claimed_at")))}}
                    if(!loading&&rows.isEmpty()&&second.isEmpty())item{Text("ستظهر إنجازاتك المكتسبة هنا.")}
                }
                "missions"->{
                    item{PulseGlassCard(accent=PulseCityDesign.gold){
                        Text("المهام الاختيارية",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        Text("حسب التوقيت العالمي UTC؛ لا عقوبة على الغياب. استلم العملات بعد تحقق الخادم من الإنجاز.")
                        val today=java.time.LocalDate.now(java.time.ZoneOffset.UTC)
                        val week=today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                        val dailyClaimed=claims.any{it.s("mission")=="daily"&&it.s("period_start")==today.toString()}
                        val weeklyClaimed=claims.any{it.s("mission")=="weekly"&&it.s("period_start")==week.toString()}
                        Text("يومية: شارك في نبض اليوم • "+rows.size+"/1",fontWeight=FontWeight.Bold)
                        LinearProgressIndicator(progress={rows.size.coerceAtMost(1).toFloat()},modifier=Modifier.fillMaxWidth())
                        PulseActionButton(onClick={onOpen("daily")},modifier=Modifier.fillMaxWidth()){Text("فتح تحدي اليوم")}
                        TextButton(onClick={perform("mission_claim","daily")},enabled=rows.isNotEmpty()&&!dailyClaimed&&!busy&&!error){Text(if(dailyClaimed)"✓ تم استلام 5 عملات" else "استلام 5 عملات")}
                        Text("أسبوعية: شارك في ثلاث منافسات • "+second.size+"/3",fontWeight=FontWeight.Bold)
                        LinearProgressIndicator(progress={second.size.coerceAtMost(3)/3f},modifier=Modifier.fillMaxWidth())
                        PulseActionButton(onClick={onOpen("custom")},modifier=Modifier.fillMaxWidth()){Text("استكشاف المنافسات")}
                        TextButton(onClick={perform("mission_claim","weekly")},enabled=second.size>=3&&!weeklyClaimed&&!busy&&!error){Text(if(weeklyClaimed)"✓ تم استلام 15 عملة" else "استلام 15 عملة")}
                        TextButton(onClick={onOpen("rewards")}){Text("المكافآت المتاحة")}
                    }}
                }
                "inventory"->{
                    val owned=catalog.filter{item->item.s("category")!="gift"&&rows.any{it.s("item_id")==item.s("id")&&it.s("buyer_id")==uid&&it.s("recipient_id")==uid}}
                    item{PulseGlassCard(accent=PulseCityDesign.purple){Text("مظهري في نبض",fontWeight=FontWeight.Bold);Text("جهز المنتجات التي اشتريتها. تظهر في بصمة النبض.");TextButton(onClick={onOpen("shop")}){Text("فتح المتجر")}}}
                    items(owned,key={it.s("id")}){item->
                        val active=listOf("frame_id","theme_id","badge_id").any{equipped?.s(it)==item.s("id")}
                        PulseGlassCard{
                            Text(item.s("title"),fontWeight=FontWeight.Bold)
                            PulseActionButton(onClick={
                                val repo=repository
                                if(repo!=null&&!busy){
                                    busy=true
                                    scope.launch{
                                        val ok=repo.cityAction("equip",item.s("id"));busy=false
                                        message=if(ok)"تم تجهيز المظهر" else "تعذر التجهيز"
                                        if(ok)revision++
                                    }
                                }
                            },enabled=!active&&!busy&&!error,modifier=Modifier.fillMaxWidth()){Text(if(active)"مجهز" else "تجهيز")}
                        }
                    }
                    if(!loading&&owned.isEmpty())item{Text("لم تشترِ عناصر تجميلية بعد.")}
                }
            }
        }
    }
}
