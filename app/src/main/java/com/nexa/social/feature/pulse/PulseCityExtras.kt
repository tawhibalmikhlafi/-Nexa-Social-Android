package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

internal val pulseCitySections = listOf(
    Triple("radar","📡","رادار النبض"), Triple("identity","🪪","بصمة النبض"),
    Triple("shop","🛍️","متجر النبض"), Triple("wallet","🪙","عملات نيكسا"),
    Triple("gifts","🎁","الهدايا الرقمية"), Triple("map","🌍","نبض العالم"),
    Triple("lightning","⚡","تحديات البرق"), Triple("private","🔒","تحديات خاصة"),
    Triple("charity","🤝","نبض الخير"), Triple("talent","🎭","نبض المواهب"),
    Triple("creative","🎨","تحديات الإبداع"), Triple("collab","🧩","نبض التعاون"),
    Triple("country","🌐","نبض الثقافات"), Triple("opinion","🗳️","نبض الرأي"), Triple("quiz","🧠","معركة العقول"), Triple("polls","📊","استطلاعات النبض"), Triple("anon","🎭","النبض المجهول"), Triple("cup","🏆","كأس نيكسا"), Triple("cup_bracket","🏅","شجرة الكأس"), Triple("world_league","🌐","دوري العوالم")
)
private val cityGold = Color(0xFFFFD27C)
private val cityCyan = Color(0xFF75E5FF)
private val cityPink = Color(0xFFFF81D3)
private fun JsonObject.txt(k:String)=runCatching { get(k)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonObject.number(k:String)=runCatching { get(k)?.asLong ?: 0L }.getOrDefault(0L)
private fun rank(xp:Long)=when {
    xp>=5000 -> "الأسطورة"
    xp>=2000 -> "النخبة"
    xp>=1000 -> "المحترف"
    xp>=500 -> "المبدع"
    xp>=100 -> "النشيط"
    else -> "المبتدئ"
}
private val countryNames=linkedMapOf("YE" to "اليمن","SA" to "السعودية","AE" to "الإمارات","EG" to "مصر","JO" to "الأردن","OM" to "عُمان","IQ" to "العراق","MA" to "المغرب","DZ" to "الجزائر","TN" to "تونس","SD" to "السودان","PS" to "فلسطين","LB" to "لبنان","QA" to "قطر","KW" to "الكويت","BH" to "البحرين","OTHER" to "دولة أخرى")
private fun eventSection(kind:String)=when(kind){"weekly","monthly"->"season";"cup","cup_qualifier"->"cup";else->kind}

@Composable
internal fun PulseCityExtras(section:String, repository:SupabaseDailyPulseRepository?, onBack:()->Unit, onSection:(String)->Unit) {
    var revision by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf<Long?>(null) }
    var catalog by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var orders by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var competitionAwards by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var equipped by remember { mutableStateOf<JsonObject?>(null) }
    var progress by remember { mutableStateOf<JsonObject?>(null) }
    var radar by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var countries by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var country by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf<List<PulseFriend>>(emptyList()) }
    var quiz by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var quizBoard by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var showQuizBoard by rememberSaveable { mutableStateOf(false) }
    var socialRows by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupSeasons by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupMatches by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var cupByes by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var worldLeague by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var seasonId by rememberSaveable { mutableStateOf("") }
    var pollId by rememberSaveable { mutableStateOf("") }
    var pollTotals by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var pollMine by remember { mutableStateOf<Int?>(null) }
    var socialText by rememberSaveable(section) { mutableStateOf("") }
    var optionA by rememberSaveable { mutableStateOf("") }
    var optionB by rememberSaveable { mutableStateOf("") }
    var optionC by rememberSaveable { mutableStateOf("") }
    var optionD by rememberSaveable { mutableStateOf("") }
    var reportId by rememberSaveable { mutableStateOf("") }
    var reportReason by rememberSaveable { mutableStateOf("") }
    var recipient by rememberSaveable { mutableStateOf("") }
    var countryPicker by rememberSaveable { mutableStateOf(false) }
    var pendingItem by rememberSaveable { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val back:()->Unit={if(pollId.isNotBlank()){pollId=""}else onBack()}
    BackHandler(onBack=back)
    LaunchedEffect(section,revision,pollId) {
        loading=true; error=false
        val repo=repository
        if(repo==null){ error=true; loading=false; return@LaunchedEffect }
        uid=repo.leagueUid().orEmpty()
        if(uid.isBlank()){ error=true; loading=false; return@LaunchedEffect }
        do {
            if(!busy){
                var failed=false
                suspend fun read(key:String):List<JsonObject>{
                    val rows=repo.cityRows(key)
                    if(rows==null)failed=true
                    return rows.orEmpty()
                }
                when(section){
                    "shop","wallet","gifts","identity" -> {
                        val wallet=repo.cityWallet(); balance=wallet?.number("balance"); if(wallet==null)failed=true
                        catalog=read("catalog"); orders=read("orders"); equipped=read("equipped").firstOrNull()
                        if(section=="wallet")competitionAwards=read("competition_awards")
                        if(section=="identity"){progress=repo.leagueProgress(); if(progress==null)failed=true}
                        if(section=="gifts"){val f=repo.loadMutualFriends(); if(f==null)failed=true; friends=f.orEmpty()}
                    }
                    "radar" -> radar=read("radar")
                    "cup_bracket" -> {
                        cupSeasons=read("cup_seasons");cupMatches=read("cup_bracket");cupByes=read("cup_byes")
                        if(seasonId.isBlank())seasonId=cupSeasons.firstOrNull()?.txt("id").orEmpty()
                    }
                    "world_league" -> worldLeague=read("world_league")
                    "polls","anon" -> {
                        val list=repo.citySocialRows(section)
                        if(list==null)failed=true
                        socialRows=list.orEmpty()
                        if(section=="polls" && pollId.isNotBlank()){
                            val totals=repo.citySocialRows("poll_results",pollId)
                            val own=repo.citySocialRows("poll_mine",pollId)
                            if(totals==null||own==null)failed=true
                            pollTotals=totals.orEmpty();pollMine=own?.firstOrNull()?.number("choice")?.toInt()
                        }
                    }
                    "quiz" -> {
                        val questions=repo.cityQuizRows(false)
                        val leaderboard=repo.cityQuizRows(true)
                        if(questions==null||leaderboard==null)failed=true
                        quiz=questions.orEmpty();quizBoard=leaderboard.orEmpty()
                    }
                    "map" -> {countries=read("countries"); country=read("country").firstOrNull()?.txt("country").orEmpty()}
                }
                error=failed; loading=false
            }
            if(section=="radar")delay(15000) else break
        }while(true)
    }
    fun perform(action:String,value:String,extra:String=""){
        val repo=repository?:return
        if(busy)return
        busy=true; message=""
        scope.launch{
            val ok=repo.cityAction(action,value,extra)
            busy=false
            message=if(ok)"تم تنفيذ العملية" else "لم تنجح العملية؛ تحقق من الرصيد والاتصال والشروط."
            if(ok){pendingItem=""; revision++}
        }
    }
    fun socialAction(action:String,id:String="",text:String="",options:List<String> = emptyList(),choice:Int=0,done:()->Unit={}){
        val repo=repository?:return
        if(busy)return
        busy=true;message=""
        scope.launch{
            val ok=repo.citySocialWrite(action,id,text,options,choice)
            busy=false
            message=if(ok)"تم تنفيذ العملية" else "تعذر التنفيذ؛ تحقق من الاتصال والشروط."
            if(ok){done();revision++}
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0B22))){
        NexaTopBar(title=pulseCitySections.firstOrNull{it.first==section}?.third?:"مدينة النبض",onBack=back,
            actions={TextButton(onClick={revision++},enabled=!busy){Text("تحديث")}})
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(loading||busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            if(error)item{PulseGlassCard(accent=cityPink){Text("تعذر تحميل بعض البيانات."); TextButton(onClick={revision++}){Text("إعادة المحاولة")}}}
            if(message.isNotBlank())item{Text(message,color=cityCyan)}
            if(section in setOf("shop","wallet","gifts","identity")){
                item{PulseGlassCard(accent=cityGold){
                    Text("🪙 رصيد عملات نيكسا",color=cityGold,fontWeight=FontWeight.Bold)
                    Text(balance?.toString()?:"—",style=MaterialTheme.typography.headlineLarge,color=cityGold)
                    Text("عملات رقمية تجميلية غير قابلة للتحويل إلى نقود. تحصل عليها باستلام مكافآت الإنجازات.")
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        TextButton(onClick={onSection("rewards")}){Text("المكافآت")}
                        TextButton(onClick={onSection("shop")}){Text("المتجر")}
                        TextButton(onClick={onSection("gifts")}){Text("الهدايا")}
                    }
                }}
            }
            if(section=="identity"){
                item{PulseGlassCard(accent=cityCyan){
                    val xp=progress?.number("xp")
                    Text("🪪 بصمتي الشخصية",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    if(xp!=null){
                        Text(rank(xp),style=MaterialTheme.typography.headlineMedium,color=cityGold,fontWeight=FontWeight.ExtraBold)
                        Text("المستوى ${xp/100+1} • ${xp} XP")
                        Text("الانتصارات: ${progress?.number("wins")} • السلسلة: ${progress?.number("streak")} يوم")
                        LinearProgressIndicator(progress={(xp%100).toFloat()/100f},modifier=Modifier.fillMaxWidth())
                    }
                    Text("المظهر المجهّز",color=cityCyan)
                    listOf("frame_id" to "الإطار","theme_id" to "الثيم","badge_id" to "الشارة").forEach{(key,label)->
                        val item=catalog.firstOrNull{it.txt("id")==equipped?.txt(key)}
                        val tint=runCatching{Color(android.graphics.Color.parseColor(item?.txt("color")))}.getOrDefault(cityCyan)
                        Text(label+": "+(item?.txt("title")?:"افتراضي"),color=tint,fontWeight=FontWeight.Bold)
                    }
                    TextButton(onClick={onSection("shop")}){Text("تخصيص الهوية")}
                }}
                item{PulseGlassCard{
                    Text("سُلّم الرتب",fontWeight=FontWeight.Bold)
                    listOf(0L,100L,500L,1000L,2000L,5000L).forEach{threshold->
                        Text(rank(threshold)+" • "+threshold+" XP",color=if((progress?.number("xp")?:0)>=threshold)cityGold else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }}
            }
            if(section=="shop"){
                items(catalog.filter{it.txt("category")!="gift"},key={it.txt("id")}){item->
                    val id=item.txt("id")
                    val owned=orders.any{it.txt("item_id")==id&&it.txt("buyer_id")==uid&&it.txt("recipient_id")==uid}
                    val active=listOf("frame_id","theme_id","badge_id").any{equipped?.txt(it)==id}
                    val accent=runCatching{Color(android.graphics.Color.parseColor(item.txt("color")))}.getOrDefault(cityCyan)
                    PulseGlassCard(accent=accent){
                        Text(when(item.txt("category")){"frame"->"🖼️";"theme"->"🎨";else->"🏅"}+"  "+item.txt("title"),style=MaterialTheme.typography.titleLarge,color=accent,fontWeight=FontWeight.Bold)
                        Text("${item.number("price")} عملة")
                        PulseActionButton(onClick={if(owned)perform("equip",id)else pendingItem=id},enabled=!busy&&!error&&!active&&(owned||(balance?:0)>=item.number("price")),modifier=Modifier.fillMaxWidth()){
                            Text(if(active)"مجهّز" else if(owned)"تجهيز" else "شراء")
                        }
                    }
                }
            }
            if(section=="wallet"){
                item{Text("الجوائز التلقائية",style=MaterialTheme.typography.titleLarge)}
                if(competitionAwards.isEmpty())item{Text("لا توجد جوائز منافسات مستلمة بعد")}
                items(competitionAwards,key={it.txt("source_kind")+":"+it.txt("source_id")}){award->PulseGlassCard(accent=cityGold){Text(when(award.txt("source_kind")){"DUEL_DAILY"->"🏆 فوز بتحدي صديق";"CUP"->"🏆 كأس نيكسا";else->"🏅 جائزة منافسة"});Text("+${award.number("coins")} عملة • ${award.txt("created_at").take(10)}",color=cityGold)}}
                item{Text("سجل المشتريات",style=MaterialTheme.typography.titleLarge)}
                if(orders.none{it.txt("buyer_id")==uid})item{Text("لا توجد عمليات شراء بعد.")}
                items(orders.filter{it.txt("buyer_id")==uid},key={it.txt("id")}){o->PulseGlassCard{
                    Text(catalog.firstOrNull{it.txt("id")==o.txt("item_id")}?.txt("title")?:o.txt("item_id"),fontWeight=FontWeight.Bold)
                    Text("-${o.number("cost")} عملة • ${o.txt("created_at").take(10)}",color=cityGold)
                }}
            }
            if(section=="gifts"){
                item{PulseGlassCard{
                    Text("اختر صديقًا من المتابعة المتبادلة",fontWeight=FontWeight.Bold)
                    if(friends.isEmpty())Text("لا يوجد أصدقاء متبادلون متاحون.")
                    friends.forEach{f->FilterChip(selected=recipient==f.id,onClick={recipient=f.id},label={Text(f.displayName)})}
                }}
                items(catalog.filter{it.txt("category")=="gift"},key={it.txt("id")}){item->PulseGlassCard(accent=cityPink){
                    Text("🎁 "+item.txt("title"),style=MaterialTheme.typography.titleLarge)
                    Text("${item.number("price")} عملة",color=cityGold)
                    PulseActionButton(onClick={pendingItem=item.txt("id")},enabled=recipient.isNotBlank()&&!busy&&!error&&(balance?:0)>=item.number("price"),modifier=Modifier.fillMaxWidth()){Text("إرسال الهدية")}
                }}
                item{Text("الهدايا الواردة",style=MaterialTheme.typography.titleLarge)}
                items(orders.filter{it.txt("recipient_id")==uid&&it.txt("buyer_id")!=uid},key={it.txt("id")}){o->PulseGlassCard{
                    Text("🎁 "+(catalog.firstOrNull{it.txt("id")==o.txt("item_id")}?.txt("title")?:"هدية"))
                    Text(o.txt("created_at").take(10),color=cityCyan)
                }}
            }
            if(section=="cup_bracket"){
                item{PulseGlassCard(accent=cityGold){
                    Text("🏆 كأس نيكسا",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=cityGold)
                    Text("تصفيات مفتوحة ثم مباريات إقصائية لعدد 2 أو 4 أو 8 متأهلين. تتقدم الجولات تلقائيًا بعد انتهاء التصويت؛ ويُحسم التعادل لصالح الطرف الأول في الجدول.")
                    cupSeasons.forEach{season->FilterChip(selected=seasonId==season.txt("id"),onClick={seasonId=season.txt("id")},label={Text(season.txt("season").take(7))})}
                    val selected=cupSeasons.firstOrNull{it.txt("id")==seasonId}
                    if(selected!=null)Text(if(selected.txt("finished")=="true")"انتهت البطولة" else if(selected.number("stage")==0L)"التصفيات جارية" else "الجولة "+selected.number("stage"))
                    PulseActionButton(onClick={onSection("cup")},modifier=Modifier.fillMaxWidth()){Text("فتح التصفيات والمباريات")}
                }}
                val matches=cupMatches.filter{it.txt("season_id")==seasonId}
                if(matches.isEmpty()&&!loading)item{Text("تظهر شجرة المباريات بعد إغلاق التصفيات.")}
                matches.groupBy{it.number("round")}.toSortedMap().forEach{(round,rows)->
                    item{Text("الجولة "+round,style=MaterialTheme.typography.titleLarge,color=cityGold,fontWeight=FontWeight.Bold)}
                    items(rows,key={it.txt("event_id")}){match->PulseGlassCard(accent=cityCyan){
                        Text("مباراة "+match.number("slot"),color=cityCyan)
                        Text(match.txt("player_a_name")+"  VS  "+match.txt("player_b_name"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                        Text(if(match.txt("finalized")=="true")if(match.txt("winner").isBlank())"لا فائز" else "الفائز: "+match.txt("winner_name") else "تنتهي: "+match.txt("ends_at").take(10),color=cityGold)
                    }}
                    val byes=cupByes.count{it.txt("season_id")==seasonId&&it.number("round")==round}
                    if(byes>0)item{Text("تأهل مباشر: "+byes+" بسبب عدم اكتمال عدد المتأهلين")}
                }
            }
            if(section=="world_league"){
                item{PulseGlassCard(accent=cityGold){
                    Text("🌐 دوري العوالم",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    Text("جدول الشهر الجاري من البطولات الأسبوعية المنتهية: 3 نقاط للفوز المنفرد ونقطة للتعادل على المركز الأول مع أصوات.")
                    PulseActionButton(onClick={onSection("world")},modifier=Modifier.fillMaxWidth()){Text("فتح بطولة العوالم")}
                }}
                items(worldLeague.size){index->val row=worldLeague[index];PulseGlassCard(accent=cityCyan){
                    Text("#"+(index+1)+"  "+row.txt("group_name"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text("النقاط: "+row.number("points")+" • المشاركات في البطولات: "+row.number("played")+" • الأصوات: "+row.number("votes"),color=cityGold)
                }}
                if(worldLeague.isEmpty()&&!loading)item{Text("لا توجد بطولات عوالم مكتملة هذا الشهر حتى الآن.")}
            }
            if(section=="anon"){
                item{PulseGlassCard(accent=cityPink){
                    Text("🎭 شارك دون إظهار اسمك",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text("هويتك مخفية عن المستخدمين، وليست مخفية عن إدارة المنصة. لا تنشر معلومات شخصية أو إساءات. 3 مشاركات يوميًا.")
                    OutlinedTextField(value=socialText,onValueChange={socialText=it.take(500)},label={Text("اكتب فكرتك")},modifier=Modifier.fillMaxWidth(),minLines=3)
                    PulseActionButton(onClick={socialAction("anon_publish",text=socialText){socialText=""}},enabled=!busy&&!error&&socialText.trim().length>=3,modifier=Modifier.fillMaxWidth()){Text("نشر دون اسم")}
                }}
                items(socialRows,key={it.txt("id")}){post->PulseGlassCard(accent=cityCyan){
                    Text("🎭 مشارك مجهول",fontWeight=FontWeight.Bold)
                    Text(post.txt("body"));Text(post.txt("created_at").take(10),color=cityCyan)
                    if(post.txt("is_mine")=="true")TextButton(onClick={socialAction("anon_remove",post.txt("id"))},enabled=!busy){Text("حذف مشاركتي")}
                    else TextButton(onClick={reportId=post.txt("id")},enabled=!busy&&post.txt("reported")!="true"){Text(if(post.txt("reported")=="true")"تم الإبلاغ" else "إبلاغ")}
                }}
            }
            if(section=="polls"){
                val selectedPoll=socialRows.firstOrNull{it.txt("id")==pollId}
                if(pollId.isBlank()){
                    item{PulseGlassCard(accent=cityGold){
                        Text("📊 أنشئ استطلاعًا لمدة 24 ساعة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        OutlinedTextField(value=socialText,onValueChange={socialText=it.take(160)},label={Text("السؤال")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(value=optionA,onValueChange={optionA=it.take(80)},label={Text("الخيار الأول")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(value=optionB,onValueChange={optionB=it.take(80)},label={Text("الخيار الثاني")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(value=optionC,onValueChange={optionC=it.take(80)},label={Text("الخيار الثالث (اختياري)")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(value=optionD,onValueChange={optionD=it.take(80)},label={Text("الخيار الرابع (اختياري)")},modifier=Modifier.fillMaxWidth())
                        val choices=listOf(optionA,optionB,optionC,optionD).map{it.trim()}.filter{it.isNotBlank()}
                        PulseActionButton(onClick={socialAction("poll_create",text=socialText,options=choices){socialText="";optionA="";optionB="";optionC="";optionD=""}},enabled=!busy&&!error&&socialText.trim().length>=5&&choices.size>=2&&choices.distinctBy{it.lowercase()}.size==choices.size,modifier=Modifier.fillMaxWidth()){Text("نشر الاستطلاع")}
                    }}
                    items(socialRows,key={it.txt("id")}){poll->PulseGlassCard(onClick={pollId=poll.txt("id");pollTotals=emptyList();pollMine=null},accent=cityPink){
                        Text(poll.txt("question"),fontWeight=FontWeight.Bold);Text("عرض التصويت والنتائج ←",color=cityCyan)
                    }}
                }else if(selectedPoll!=null){
                    item{PulseGlassCard(accent=cityGold){
                        Text(selectedPoll.txt("question"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        val open=runCatching{java.time.Instant.parse(selectedPoll.txt("ends_at")).isAfter(java.time.Instant.now())}.getOrDefault(false)
                        Text(if(open)"مفتوح للتصويت" else "انتهى التصويت",color=cityCyan)
                        val choices=runCatching{selectedPoll.getAsJsonArray("options").map{it.asString}}.getOrDefault(emptyList())
                        val total=pollTotals.sumOf{it.number("votes")}
                        choices.forEachIndexed{index,choice->
                            val votes=pollTotals.firstOrNull{it.number("choice")==index.toLong()}?.number("votes")?:0
                            val fraction=if(total>0)votes.toFloat()/total else 0f
                            Text(choice+" • "+votes+" صوت"+if(pollMine==index)" ✓" else "",fontWeight=FontWeight.Bold)
                            LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth())
                            if(open&&pollMine==null)OutlinedButton(onClick={socialAction("poll_vote",pollId,choice=index)},enabled=!busy&&!error&&!loading,modifier=Modifier.fillMaxWidth()){Text("تصويت")}
                        }
                        Text("إجمالي الأصوات: "+total)
                        if(open&&pollMine!=null)TextButton(onClick={socialAction("poll_remove",pollId)},enabled=!busy){Text("إلغاء تصويتي")}
                    }}
                }else if(!loading)item{Text("لم يعد الاستطلاع متاحًا.")}
            }
            if(section=="quiz"){
                item{PulseGlassCard(accent=cityGold){
                    Text("🧠 معركة العقول",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    Text("خمسة أسئلة يومية بتوقيت UTC. محاولة واحدة لكل سؤال؛ النتيجة تُحتسب على الخادم.")
                    Text("أجبت عن "+quiz.count{it.txt("answered")=="true"}+" / "+quiz.size+" سؤال",color=cityCyan)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        FilterChip(selected=!showQuizBoard,onClick={showQuizBoard=false},label={Text("الأسئلة")})
                        FilterChip(selected=showQuizBoard,onClick={showQuizBoard=true},label={Text("المتصدرون")})
                    }
                }}
                if(!showQuizBoard){
                    items(quiz,key={it.txt("id")}){q->
                        val answered=q.txt("answered")=="true"
                        val choices=runCatching{q.getAsJsonArray("options").map{it.asString}}.getOrDefault(emptyList())
                        PulseGlassCard(accent=cityCyan){
                            Text(q.txt("question"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                            if(answered)Text("✓ تمت الإجابة",color=cityGold)
                            else choices.forEachIndexed{index,choice->
                                OutlinedButton(onClick={
                                    val repo=repository
                                    if(repo!=null&&!busy){
                                        busy=true
                                        scope.launch{
                                            val result=repo.cityQuizAnswer(q.number("id").toInt(),index)
                                            busy=false
                                            message=when(result){true->"إجابة صحيحة!";false->"إجابة غير صحيحة.";null->"تعذر تسجيل الإجابة أو سبق إرسالها."}
                                            revision++
                                        }
                                    }
                                },enabled=!busy&&!loading&&!error,modifier=Modifier.fillMaxWidth()){Text(choice)}
                            }
                        }
                    }
                }else{
                    items(quizBoard.size){index->
                        val row=quizBoard[index]
                        PulseGlassCard(accent=cityGold){
                            Text("#${index+1}  "+row.txt("display_name"),fontWeight=FontWeight.Bold)
                            Text("${row.number("score")} صحيحة من ${row.number("answered")} إجابات",color=cityCyan)
                        }
                    }
                    if(quizBoard.isEmpty()&&!loading)item{Text("لا توجد نتائج عامة اليوم.")}
                }
            }
            if(section=="radar"){
                item{PulseGlassCard(accent=cityCyan){
                    Text("📡 رادار الأنشطة",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Canvas(Modifier.fillMaxWidth().height(190.dp)){
                        val center=Offset(size.width/2,size.height/2)
                        val radius=size.height*.45f
                        for(i in 1..4)drawCircle(cityCyan.copy(alpha=.35f),radius*i/4f,center,style=Stroke(2f))
                        drawLine(cityCyan.copy(alpha=.4f),Offset(center.x-radius,center.y),Offset(center.x+radius,center.y))
                        drawLine(cityCyan.copy(alpha=.4f),Offset(center.x,center.y-radius),Offset(center.x,center.y+radius))
                        radar.take(12).forEachIndexed{i,_->
                            val angle=i*2*Math.PI/12
                            val r=radius*(.35f+(i%3)*.25f)
                            val pt=Offset(center.x+(kotlin.math.cos(angle)*r).toFloat(),center.y+(kotlin.math.sin(angle)*r).toFloat())
                            drawCircle(cityPink.copy(alpha=.25f),14f,pt);drawCircle(cityCyan,6f,pt)
                        }
                    }
                    Text("${radar.size} نشاطًا محمّلًا • تحديث كل 15 ثانية",color=cityCyan)
                    Text("رسم تخطيطي للأنشطة، وليس مواقع جغرافية.")
                }}
                items(radar,key={it.txt("id")}){e->PulseGlassCard(onClick={onSection(eventSection(e.txt("kind")))},accent=cityPink){
                    Text(e.txt("title"),fontWeight=FontWeight.Bold);Text(e.txt("description"));Text("فتح قسم النشاط",color=cityCyan)
                }}
            }
            if(section=="map"){
                item{PulseGlassCard(accent=cityCyan){
                    Text("🌍 نبض الدول",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    Text("إحصاءات مجمعة لآخر 30 يومًا. اختيار الدولة اختياري، ولا نطلب الموقع الجغرافي. لا تظهر دولة بأقل من 5 مشاركين.")
                    Text("اختيارك: "+(countryNames[country]?:"غير محدد"))
                    TextButton(onClick={countryPicker=true}){Text("اختيار الدولة")}
                    if(country.isNotBlank())TextButton(onClick={perform("country_clear","")},enabled=!busy){Text("إلغاء المشاركة في إحصاءات الدول")}
                    TextButton(onClick={onSection("country")}){Text("فتح تحديات الثقافات")}
                }}
                if(countries.isEmpty()&&!loading)item{Text("لا توجد بيانات مجمعة كافية للعرض.")}
                items(countries.sortedByDescending{it.number("entries")},key={it.txt("country")}){c->PulseGlassCard{
                    Text(countryNames[c.txt("country")]?:c.txt("country"),style=MaterialTheme.typography.titleLarge)
                    Text("${c.number("participants")} مشارك • ${c.number("entries")} نبضة",color=cityCyan)
                }}
            }
            item{Spacer(Modifier.height(30.dp))}
        }
    }
    if(countryPicker)AlertDialog(onDismissRequest={countryPicker=false},title={Text("اختر الدولة اختياريًا")},text={
        LazyColumn(Modifier.heightIn(max=360.dp)){items(countryNames.entries.toList()){(key,label)->TextButton(onClick={countryPicker=false;perform("country",key)},enabled=!busy){Text(label)}}}
    },confirmButton={TextButton(onClick={countryPicker=false}){Text("إغلاق")}})
    if(pendingItem.isNotBlank()){
        val item=catalog.firstOrNull{it.txt("id")==pendingItem}
        if(item!=null)AlertDialog(onDismissRequest={pendingItem=""},title={Text("تأكيد العملية")},text={Text(item.txt("title")+" • "+item.number("price")+" عملة"+if(section=="gifts")" إلى "+(friends.firstOrNull{it.id==recipient}?.displayName?:"") else "")},
            confirmButton={TextButton(onClick={perform(if(section=="gifts")"gift" else "buy",pendingItem,recipient)},enabled=!busy){Text("تأكيد")}},
            dismissButton={TextButton(onClick={pendingItem=""},enabled=!busy){Text("إلغاء")}})
    }
    if(reportId.isNotBlank())AlertDialog(onDismissRequest={reportId=""},title={Text("إبلاغ عن المحتوى")},text={OutlinedTextField(value=reportReason,onValueChange={reportReason=it.take(300)},label={Text("سبب الإبلاغ")})},
        confirmButton={TextButton(onClick={socialAction("anon_report",reportId,reportReason){reportId="";reportReason=""}},enabled=!busy&&reportReason.trim().length>=3){Text("إرسال البلاغ")}},
        dismissButton={TextButton(onClick={reportId=""}){Text("إلغاء")}})

}
