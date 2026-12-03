package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonObject
import com.nexa.social.ui.components.NexaTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.Duration

private fun JsonObject.str(key: String) = runCatching { get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty() }.getOrDefault("")
private fun JsonObject.num(key: String) = runCatching { get(key)?.asLong ?: 0L }.getOrDefault(0L)
private fun JsonObject.endTime() = runCatching { Instant.parse(str("ends_at")) }.getOrNull()
private fun JsonObject.started() = runCatching { Instant.parse(str("starts_at")) <= Instant.now() }.getOrDefault(false)
private fun JsonObject.open() = started() && endTime()?.isAfter(Instant.now()) == true
private val gold = Color(0xFFFFD27C)
private val cyan = Color(0xFF75E5FF)
private val pink = Color(0xFFFF81D3)

internal val pulseLeagueSections = listOf(
    Triple("challenges","🎯","كل التحديات"), Triple("my_challenges","👤","تحدياتي"), Triple("live","🔴","النبض المباشر"), Triple("duel","⚔️","المواجهات"),
    Triple("world","🌐","بطولات العوالم"), Triple("team","👥","تحديات الفرق"),
    Triple("season","🏆","البطولات الموسمية"), Triple("board","📊","لوحة المتصدرين"),
    Triple("xp","💎","نقاط الخبرة"), Triple("streak","🔥","سلسلة النبض"),
    Triple("rewards","🎁","صندوق المكافآت"), Triple("hall","👑","قاعة المشاهير"),
    Triple("create","➕","إنشاء تحدٍّ"),
    Triple("votes","🗳️","التصويت المباشر"), Triple("custom","🎯","تحديات المجتمع")
) + pulseCitySections

@Composable
internal fun PulseLeagueLauncher(onOpen: (String) -> Unit) {
    PulseGlassCard(accent = cyan, emphasized = true) {
        Text("مدينة النبض", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text("تحديات حية • منافسات • مكافآت", color = cyan, style = MaterialTheme.typography.bodySmall)
        var expanded by rememberSaveable { mutableStateOf(false) }
        val featured = if (expanded) pulseLeagueSections else pulseLeagueSections.filter { it.first in setOf("live","duel","season","radar","identity","shop") }
        featured.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { item ->
                    PulseShortcut(item.second, item.third, Modifier.weight(1f)) { onOpen(item.first) }
                }
            }
        }
        TextButton(onClick = { expanded = !expanded }) { Text(if(expanded) "عرض أقل" else "عرض جميع أقسام المدينة") }
    }
}

@Composable
internal fun PulseLeagueScreen(
    section: String,
    repository: SupabaseDailyPulseRepository?,
    onBack: () -> Unit,
    onSection: (String) -> Unit,
    onProfile: (String) -> Unit,
    onFriendChallenges: () -> Unit,
    onAI: () -> Unit
) {
    if (section in setOf("radar","identity","shop","wallet","gifts","map","quiz","polls","anon","cup_bracket","world_league")) {
        PulseCityExtras(section, repository, onBack, onSection)
        return
    }
    var selectedId by rememberSaveable(section) { mutableStateOf("") }
    var period by rememberSaveable(section) { mutableStateOf(if (section == "hall") "all" else "week") }
    var revision by remember { mutableIntStateOf(0) }
    var events by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var entries by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var groups by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var board by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var duels by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var progress by remember { mutableStateOf<JsonObject?>(null) }
    var rewards by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var worlds by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var mine by remember { mutableStateOf<JsonObject?>(null) }
    var ownEntry by remember { mutableStateOf<JsonObject?>(null) }
    var stream by remember { mutableStateOf<JsonObject?>(null) }
    var finalResult by remember { mutableStateOf<JsonObject?>(null) }
    var myEventAward by remember { mutableStateOf(0L) }
    var vote by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var challengeStatus by rememberSaveable(section) { mutableStateOf(if(section=="my_challenges")"ALL" else "OPEN") }
    var query by rememberSaveable(section) { mutableStateOf("") }
    var onlyMine by rememberSaveable(section) { mutableStateOf(section=="my_challenges") }
    var personalRank by remember(selectedId) { mutableStateOf<JsonObject?>(null) }
    var offset by rememberSaveable(section, selectedId, period, challengeStatus, query, onlyMine) { mutableIntStateOf(0) }
    var hasMore by remember(section, selectedId, period, challengeStatus, query, onlyMine) { mutableStateOf(false) }
    var entryOrder by rememberSaveable(selectedId){mutableStateOf("TOP")}
    var now by remember{mutableStateOf(Instant.now())}
    LaunchedEffect(Unit){while(true){delay(1000);now=Instant.now()}}
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("custom") }
    var hours by rememberSaveable { mutableStateOf(24L) }
    var body by rememberSaveable(selectedId) { mutableStateOf("") }
    var entryImage by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var entryVideo by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var entryAudio by rememberSaveable(selectedId) { mutableStateOf<String?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){entryImage=uri.toString();entryVideo=null;entryAudio=null}}
    val videoPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){entryVideo=uri.toString();entryImage=null;entryAudio=null}}
    val audioPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){entryAudio=uri.toString();entryVideo=null;entryImage=null}}
    var minutes by rememberSaveable { mutableStateOf(15L) }
    var invitePicker by rememberSaveable { mutableStateOf(false) }
    var inviteFriends by remember { mutableStateOf<List<PulseFriend>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val selected = events.firstOrNull { it.str("id") == selectedId }
    val eventKinds = when(section) {
        "challenges","my_challenges" -> emptySet()
        "season" -> setOf("weekly","monthly")
        "cup" -> setOf("cup","cup_qualifier")
        "live","duel","world","team","custom","lightning","private","charity","talent","creative","collab","country","opinion" -> setOf(section)
        else -> setOf("custom","live","duel","team","world","weekly","monthly","lightning","private","charity","talent","creative","collab","country","opinion")
    }
    val isEventSection = section in setOf("challenges","my_challenges","live","duel","world","team","season","custom","votes","lightning","private","charity","talent","creative","collab","country","opinion","cup")
    val back: () -> Unit = { if (selectedId.isNotBlank()) { selectedId = ""; offset = 0 } else onBack() }
    BackHandler(onBack = back)

    LaunchedEffect(section, selectedId) {
        mine = null
        ownEntry = null
        stream = null
        vote = ""
        entries = emptyList()
        groups = emptyList()
        worlds = emptyList()
        notice = ""
    }

    LaunchedEffect(section, selectedId, period, revision, offset, challengeStatus, query, onlyMine) {
        loading = true
        error = false
        val repo = repository
        if (repo == null) { error = true; loading = false; return@LaunchedEffect }
        uid = repo.leagueUid().orEmpty()
        if (uid.isBlank()) { error = true; loading = false; return@LaunchedEffect }
        if(query.isNotBlank() && selectedId.isBlank())delay(300)
        do {
            if (!busy) {
                var failed = false
                suspend fun read(resource: String, id: String? = null, page: Int = 0): List<JsonObject> {
                    val rows = repo.leagueRows(resource, id, period, page, eventKinds)
                    if (rows == null) failed = true
                    return rows.orEmpty()
                }
                when {
                    isEventSection && selectedId.isBlank() -> {
                        val list = repo.challengeCatalog(challengeStatus,query,eventKinds,onlyMine,offset)
                        if(list==null)failed=true
                        events = list.orEmpty()
                        hasMore = list?.size == 40
                        if (section == "duel") duels = read("duels")
                    }
                    isEventSection -> {
                        val currentEvent = read("event", selectedId).firstOrNull()
                        if (currentEvent == null) failed = true
                        else events = (events.filterNot { it.str("id") == selectedId } + currentEvent)
                        finalResult=if(currentEvent?.endTime()?.isBefore(Instant.now())==true)read("final_result",selectedId).firstOrNull() else null
                        myEventAward=if(finalResult!=null)runCatching{repo.pulseModuleRpc("pulse_my_event_award",JsonObject().apply{addProperty("p_event",selectedId)})?.asLong?:0L}.getOrDefault(0L) else 0L
                        entries = read("entries", selectedId, offset)
                        hasMore = entries.size == 40
                        mine = read("members", selectedId).firstOrNull()
                        ownEntry = read("mine", selectedId).firstOrNull()
                        personalRank=if(ownEntry!=null)repo.challengeRank(selectedId) else null
                        vote = read("votes", selectedId).firstOrNull()?.str("entry_id").orEmpty()
                        groups = if (currentEvent?.str("kind") in setOf("team","world")) read("groups", selectedId) else emptyList()
                        worlds = if (currentEvent?.str("kind") == "world") read("worlds") else emptyList()
                        stream = if(currentEvent?.str("kind")=="live") repo.pulseModuleRows("live_stream",selectedId)?.firstOrNull() else null
                    }
                    section in setOf("board","hall") -> { board = read("board", page = offset); hasMore = board.size == 40 }
                    section in setOf("xp","streak","rewards") -> {
                        progress = repo.leagueProgress()
                        if (progress == null) failed = true
                        if (section == "rewards") rewards = read("rewards")
                    }
                    else -> Unit
                }
                error = failed
                loading = false
            }
            if (isEventSection) delay(15000) else break
        } while (true)
    }
    fun action(name: String, value: String = "", extra: String = "", actionKind: String = selected?.str("kind").orEmpty(), done: () -> Unit = {}) {
        if (busy || repository == null) return
        busy = true
        notice = ""
        scope.launch {
            val ok = repository.leagueWrite(name, selectedId, value, extra, actionKind, hours, if(actionKind=="lightning") minutes else null)
            busy = false
            notice = if (ok) "تم بنجاح" else "تعذر التنفيذ؛ تحقق من الاتصال أو شروط التحدي."
            if (ok) { done(); revision++ }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0B0B22))) {
        NexaTopBar(title = selected?.str("title") ?: pulseLeagueSections.firstOrNull { it.first == section }?.third ?: "التحديات", onBack = back,
            actions = { TextButton(onClick = { revision++ }, enabled = !busy) { Text("تحديث") } })
        if(selectedId.isBlank()) LazyRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(pulseLeagueSections, key = { it.first }) { item ->
                FilterChip(selected = item.first == section, onClick = { onSection(item.first) }, label = { Text(item.second + " " + item.third) })
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error) item { PulseGlassCard(accent = pink) {
                Text("تعذر جلب بعض البيانات من الخادم.", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { revision++ }) { Text("إعادة المحاولة") }
            } }
            if (notice.isNotBlank()) item { Text(notice, color = if (notice == "تم بنجاح") cyan else pink) }
            if (isEventSection && selectedId.isBlank()) {
                item {
                    PulseGlassCard(accent = cyan, emphasized=true) {
                        Text(if(onlyMine)"منافساتي" else "ساحة التحديات",color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.headlineSmall)
                        Text("اختر منافسة، انضم إليها، شارك وصوّت وفق قواعدها.",color=PulseCityDesign.muted)
                        OutlinedTextField(value=query,onValueChange={query=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("ابحث عن تحدٍّ")},trailingIcon={if(query.isNotBlank())TextButton(onClick={query=""}){Text("مسح")}})
                        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            items(listOf("OPEN" to "نشطة","UPCOMING" to "قادمة","ENDED" to "منتهية","ALL" to "الكل")){(code,label)->FilterChip(selected=challengeStatus==code,onClick={challengeStatus=code},label={Text(label)})}
                        }
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text("منافساتي فقط",modifier=Modifier.weight(1f),color=Color.White)
                            Switch(checked=onlyMine,onCheckedChange={onlyMine=it})
                        }
                        if(section=="cup")TextButton(onClick={onSection("cup_bracket")}){Text("شجرة البطولة")}
                        if(section=="world")TextButton(onClick={onSection("world_league")}){Text("ترتيب دوري العوالم")}
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            PulseActionButton(onClick=onFriendChallenges,modifier=Modifier.weight(1f)){Text("تحدَّ صديقاً")}
                            OutlinedButton(onClick={onSection("create")},modifier=Modifier.weight(1f)){Text("إنشاء تحدٍّ")}
                        }
                    }
                }
                items(events,key={it.str("id")}){event->
                    ChallengeCatalogCard(event,onOpen={selectedId=event.str("id")},onBoundary={revision++})
                }
                if(!loading&&!error&&events.isEmpty())item{
                    PulseGlassCard{Text("لا توجد تحديات مطابقة",fontWeight=FontWeight.Bold);Text("جرّب تغيير التصنيف أو البحث.",color=PulseCityDesign.muted);TextButton(onClick={query="";challengeStatus="ALL";onlyMine=false}){Text("عرض جميع التحديات")}}
                }
                if(section=="duel"&&duels.isNotEmpty()){
                    item{Text("مواجهات الأصدقاء",style=MaterialTheme.typography.titleLarge,color=Color.White,fontWeight=FontWeight.Bold)}
                    items(duels,key={"duel"+it.str("id")}){d->ChallengeDuelScore(d,onProfile)}
                }
            }
            if (isEventSection && selected != null) {
                val event = selected
                val state=challengeState(event.str("starts_at"),event.str("ends_at"),now)
                val open = state=="OPEN"
                item {
                    PulseGlassCard(accent = gold) {
                        Text(event.str("title"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(event.str("description"))
                        ChallengeStatusPill(challengeKind(event.str("kind")))
                        ChallengeCountdown(event.str("starts_at"),event.str("ends_at"),onBoundary={revision++})
                        if(state=="UPCOMING")Text("تُفتح المشاركة عند بدء المنافسة.",color=cyan)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            ChallengeStatusPill(if(mine!=null)"منضم" else "لم تنضم")
                            ChallengeStatusPill(if(ownEntry!=null)"نشرت مشاركتك" else "لم تنشر")
                            if(vote.isNotBlank())ChallengeStatusPill("صوّتت",gold)
                        }
                        personalRank?.let{r->Text("ترتيب مشاركتك الحالي: "+r.num("rank")+" من "+r.num("total")+" • "+r.num("votes")+" صوت",color=gold,fontWeight=FontWeight.Bold)}
                        if(state=="ENDED" && event.str("kind") !in setOf("cup","cup_qualifier","private")){
                            val result=finalResult ?: JsonObject()
                            Text(when(result.str("outcome")){
                                "WIN"->if(result.str("winner_id")==uid)"🏆 فزت بالمنافسة" else if(result.str("winning_group").isNotBlank())"🏆 المجموعة الفائزة: "+(groups.firstOrNull{it.str("group_id")==result.str("winning_group")}?.str("group_name")?:result.str("winning_group")) else "🏆 فائز المنافسة: "+(entries.firstOrNull{it.str("user_id")==result.str("winner_id")}?.str("display_name")?:"مشارك مؤهل")
                                "DRAW"->"تعادل — النتيجة مثبتة"
                                "NO_CONTEST"->"لا فائز: لا أصوات مؤهلة"
                                else->"بانتظار اعتماد النتيجة"
                            },color=gold,fontWeight=FontWeight.Bold)
                        }
                        if(myEventAward>0 && !open) Text("تمت إضافة "+myEventAward+" عملة إلى محفظتك",color=gold,fontWeight=FontWeight.Bold)
                        if(event.str("kind")=="live"){
                            val url=stream?.takeIf{it.str("enabled")=="true"}?.str("stream_url").orEmpty()
                            if(open&&url.isNotBlank()){
                                Text("● بث مباشر من المصدر المعتمد",color=cyan,fontWeight=FontWeight.Bold)
                                PulseVideoPreview(url)
                            }else Text("لا يوجد مصدر بث حي مفعّل الآن. المشاركة والتصويت متاحان حسب وقت الفعالية.",color=cyan)
                        }
                        if(open && event.str("kind")=="private" && event.str("creator_id")==uid){
                            Text("هذا التحدي مرئي لك وللأصدقاء المدعوين فقط.",color=cyan)
                            TextButton(onClick={
                                scope.launch {
                                    val friends=repository?.loadMutualFriends()
                                    inviteFriends=friends.orEmpty()
                                    invitePicker=true
                                }
                            },enabled=!busy){Text("دعوة أصدقاء")}
                        }
                        if (open && mine == null && !loading && !error) {
                            when (event.str("kind")) {
                                "team" -> {
                                    Text("اختر فريقًا واحدًا")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { action("join","aurora") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("أورورا") }
                                        Button(onClick = { action("join","nova") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("نوفا") }
                                    }
                                }
                                "world" -> {
                                    Text("اختر عالمًا تنتمي إليه")
                                    worlds.forEach { w ->
                                        val name = runCatching { w.getAsJsonObject("nexa_worlds").str("name") }.getOrDefault("عالم")
                                        TextButton(onClick = { action("join",w.str("world_id")) }, enabled = !busy) { Text(name) }
                                    }
                                    if (worlds.isEmpty()) Text("انضم إلى عالم عام مدرج أولًا.")
                                }
                                else -> PulseActionButton(onClick = { action("join") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if(event.str("kind")=="cup")"انضم إذا كنت متأهلًا" else "انضم الآن") }
                            }
                        }
                        if (mine != null) {
                            Text("✓ أنت مشارك", color = cyan)
                            if (ownEntry == null && open) {
                                OutlinedTextField(value = body, onValueChange = { body = it.take(1000) }, modifier = Modifier.fillMaxWidth(), minLines = 3, label = { Text("مشاركتك في المنافسة") })
                                if(event.str("kind")!="private"){
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                        TextButton(onClick={imagePicker.launch("image/*")},enabled=!busy){Text("📷 صورة")}
                                        TextButton(onClick={videoPicker.launch("video/*")},enabled=!busy){Text("🎬 فيديو")}
                                        TextButton(onClick={audioPicker.launch("audio/*")},enabled=!busy){Text("🎙️ صوت")}
                                    }
                                    entryImage?.let{AsyncImage(model=it,contentDescription="الصورة المختارة",modifier=Modifier.fillMaxWidth().heightIn(max=250.dp).clip(RoundedCornerShape(16.dp)))}
                                    entryVideo?.let{PulseVideoPreview(it)}
                                    PulseVoiceRecorder(enabled=!busy,onReady={uri->entryAudio=uri;entryImage=null;entryVideo=null},onError={notice=it})
                                    entryAudio?.let{PulseAudioPreview(it)}
                                    if(entryImage!=null||entryVideo!=null||entryAudio!=null)TextButton(onClick={entryImage=null;entryVideo=null;entryAudio=null},enabled=!busy){Text("إزالة الوسائط")}
                                }
                                PulseActionButton(onClick={
                                    val repo=repository
                                    if(repo!=null&&!busy){
                                        busy=true;uploadProgress=0f;notice=""
                                        scope.launch{
                                            val ok=repo.leaguePublishMedia(selectedId,body,entryImage,entryVideo,entryAudio){p->uploadProgress=p}
                                            busy=false
                                            notice=if(ok)"تم نشر المشاركة" else "تعذر نشر المشاركة؛ تحقق من الاتصال وحجم الملف."
                                            if(ok){body="";entryImage=null;entryVideo=null;entryAudio=null;revision++}
                                        }
                                    }
                                }, enabled = !busy && !error && (PulseInputRules.validEntry(body,entryImage,entryVideo)||(entryAudio!=null && body.trim().length<=1000)), modifier = Modifier.fillMaxWidth()) { Text("إرسال المشاركة") }
                                if(busy&&(entryImage!=null||entryVideo!=null||entryAudio!=null)){
                                    LinearProgressIndicator(progress={uploadProgress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                                    Text("الرفع: ${(uploadProgress*100).toInt()}%")
                                }
                            } else if (ownEntry != null) Text("تم نشر مشاركتك", color = cyan)
                        }
                    }
                }
                if (groups.isNotEmpty()) {
                    item {
                        Text("ترتيب الفرق والعوالم", style = MaterialTheme.typography.titleLarge)
                        if (state=="ENDED" && finalResult==null) {
                            val winner = groups.first()
                            val tied = groups.getOrNull(1)?.num("votes") == winner.num("votes")
                            Text(when {
                                winner.num("votes") == 0L -> "لا فائز دون أصوات"
                                tied -> "تعادل في المركز الأول"
                                else -> "🏆 الفريق / العالم الفائز: " + winner.str("group_name")
                            }, color = gold, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(groups, key = { "group"+it.str("group_id") }) { g ->
                        PulseGlassCard(accent = cyan) {
                            Text(g.str("group_name"), fontWeight = FontWeight.Bold)
                            Text("${g.num("votes")} صوت • ${g.num("entries")} مشاركة")
                        }
                    }
                }
                item {
                    val first = entries.firstOrNull()
                    val tie = first != null && entries.getOrNull(1)?.num("votes") == first.num("votes")
                    if (state=="ENDED" && finalResult==null && offset == 0 && first != null && event.str("kind") in setOf("cup","cup_qualifier","private")) {
                        Text(if (first.num("votes") == 0L) "لا فائز دون أصوات" else if (tie) "تعادل في المركز الأول" else "🏆 المتصدر: " + first.str("display_name"), color = gold, fontWeight = FontWeight.Bold)
                    }
                    Text("المشاركات والتصويت", style = MaterialTheme.typography.titleLarge,color=Color.White,fontWeight=FontWeight.Bold)
                    Text(if(vote.isNotBlank())"تم تسجيل صوتك" else if(open)"يمكنك التصويت لمشاركة واحدة" else "التصويت غير متاح الآن",color=cyan)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=entryOrder=="TOP",onClick={entryOrder="TOP"},label={Text("الأعلى أصواتاً")});FilterChip(selected=entryOrder=="NEW",onClick={entryOrder="NEW"},label={Text("الأحدث في الصفحة")})}
                }
                items(if(entryOrder=="NEW")entries.sortedByDescending{it.str("created_at")} else entries, key = { it.str("id") }) { e ->
                    PulseGlassCard(accent = if (vote == e.str("id")) gold else cyan) {
                        TextButton(onClick = { onProfile(e.str("user_id")) }) { Text(e.str("display_name")) }
                        if(e.str("user_id")==uid)ChallengeStatusPill("مشاركتك")
                        if(vote==e.str("id"))ChallengeStatusPill("صوتك مسجل",gold)
                        Text(e.str("body"),color=Color.White)
                        if(repository!=null){
                            e.str("image_path").takeIf{it.isNotBlank()}?.let{AsyncImage(model=repository.leagueMediaUrl(it,false),contentDescription="صورة المنافسة",modifier=Modifier.fillMaxWidth().heightIn(max=300.dp).clip(RoundedCornerShape(16.dp)))}
                            e.str("video_path").takeIf{it.isNotBlank()}?.let{PulseVideoPreview(repository.leagueMediaUrl(it,true))}
                            e.str("audio_path").takeIf{it.isNotBlank()}?.let{PulseAudioPreview(repository.leagueAudioUrl(it))}
                        }
                        Text("${e.num("votes")} صوت", color = gold)
                        if (open && e.str("user_id") != uid) {
                            if (vote == e.str("id")) TextButton(onClick = { action("unvote") }, enabled = !busy) { Text("إلغاء تصويتي") }
                            else PulseActionButton(onClick = { action("vote",e.str("id")) }, enabled = !busy && vote.isBlank(), modifier = Modifier.fillMaxWidth()) { Text("صوّت لهذه المشاركة") }
                        }
                    }
                }
            }
            if (section == "board" || section == "hall") {
                item { PulseGlassCard(accent = gold) {
                    Text(if (section == "hall") "👑 قاعة المشاهير • مجموع الخبرة" else "📊 ترتيب المتصدرين", style = MaterialTheme.typography.titleLarge, color = gold)
                    if (section == "board") Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("day" to "يومي","week" to "أسبوعي","month" to "شهري","all" to "الكل").forEach { (key,label) ->
                            FilterChip(selected = period == key, onClick = { period = key }, label = { Text(label) })
                        }
                    }
                    Text("ترتيب حقيقي من الخادم بحسب الخبرة المكتسبة.")
                } }
                items(board.size) { index ->
                    val b = board[index]
                    PulseGlassCard(onClick = { onProfile(b.str("user_id")) }, accent = if (offset+index == 0) gold else cyan) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("#${offset+index+1}", color = gold, fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(b.str("display_name"), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text("${b.num("xp")} XP", color = cyan)
                        }
                    }
                }
                if (!loading && board.isEmpty()) item { Text("لا توجد نتائج حتى الآن.") }
            }
            if (section in setOf("xp","streak","rewards") && progress != null) {
                val p = progress!!
                val xp = p.num("xp")
                val streak = p.num("streak")
                val best = p.num("best_streak")
                val wins = p.num("wins")
                item { PulseGlassCard(accent = gold) {
                    Text(if (section == "streak") "🔥 ${streak} يوم متتالي" else "💎 ${xp} XP", style = MaterialTheme.typography.headlineLarge, color = gold, fontWeight = FontWeight.ExtraBold)
                    Text("المستوى ${xp/100+1} • أفضل سلسلة: ${best} يوم • الانتصارات: ${wins}")
                    LinearProgressIndicator(progress = { (xp % 100).toFloat()/100f }, modifier = Modifier.fillMaxWidth(), color = gold)
                    Text("10 XP لكل نبضة يومية؛ 20 للمشاركة التنافسية و2 لكل صوت. السلسلة حسب أيام UTC.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { onSection("rewards") }) { Text("عرض المكافآت") }
                } }
                if (section == "rewards") {
                    val options = listOf(Triple("xp100","💎 مئة نقطة خبرة",xp>=100),Triple("streak3","🔥 ثلاثة أيام متتالية",best>=3),Triple("firstwin","🏆 أول انتصار",wins>=1))
                    items(options, key = { it.first }) { reward ->
                        val claimed = rewards.any { it.str("reward")==reward.first }
                        PulseGlassCard(accent = if (claimed) gold else cyan) {
                            Text(reward.second, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(if (claimed) "تم الاستلام" else if (reward.third) "جاهزة للاستلام" else "مقفلة حتى تحقق الشرط")
                            PulseActionButton(onClick = { action("reward",reward.first) }, enabled = reward.third && !claimed && !busy && !error, modifier = Modifier.fillMaxWidth()) { Text(if (claimed) "مستلمة" else "استلام المكافأة الرقمية") }
                        }
                    }
                }
            }
            if (section == "create") item {
                PulseGlassCard(accent = pink) {
                    Text("أنشئ منافسة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("اختر نوع المنافسة ومدتها. التحدي الخاص يظهر للمدعوين فقط. الحد الأقصى 5 تحديات خلال 24 ساعة.")
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("custom" to "تحدٍّ عام","duel" to "مواجهة لشخصين","team" to "فرق","live" to "فعالية مباشرة","lightning" to "برق","private" to "خاص بالدعوة","charity" to "خير","talent" to "مواهب","creative" to "إبداع","collab" to "تعاون","country" to "ثقافات","opinion" to "رأي")) { (k,l) ->
                        FilterChip(selected = kind == k, onClick = { kind=k }, label = { Text(l) })
                    }}
                    OutlinedTextField(value=title,onValueChange={title=it.take(100)},label={Text("عنوان التحدي")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=description,onValueChange={description=it.take(500)},label={Text("الوصف والقواعد")},modifier=Modifier.fillMaxWidth(),minLines=3)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(kind=="lightning") listOf(5L,15L,30L).forEach { m -> FilterChip(selected=minutes==m,onClick={minutes=m},label={Text("$m دقيقة")}) } else listOf(1L to "ساعة",24L to "يوم",168L to "أسبوع").forEach { (h,l) -> FilterChip(selected=hours==h,onClick={hours=h},label={Text(l)}) }
                    }
                    PulseActionButton(onClick={
                        action("create",title,description,kind) { title=""; description=""; onSection(if (kind=="custom") "custom" else kind) }
                    },enabled=!busy && title.trim().length>=3 && description.trim().length>=3,modifier=Modifier.fillMaxWidth()) { Text("نشر التحدي") }
                    TextButton(onClick={onSection("custom")}) { Text("تصفح التحديات العامة") }
                }
            }
            if (hasMore || offset > 0) item {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(onClick={offset=(offset-40).coerceAtLeast(0)},enabled=offset>0&&!loading){Text("السابق")}
                    TextButton(onClick={offset+=40},enabled=hasMore&&!loading){Text("التالي")}
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
    if(invitePicker) AlertDialog(onDismissRequest={invitePicker=false},title={Text("دعوة الأصدقاء")},text={
        LazyColumn(Modifier.heightIn(max=360.dp)) {
            if(inviteFriends.isEmpty())item{Text("لا يوجد أصدقاء متبادلون متاحون.")}
            items(inviteFriends,key={it.id}){friend->
                TextButton(onClick={
                    val repo=repository
                    if(repo!=null&&!busy){
                        busy=true
                        scope.launch{
                            val ok=repo.cityAction("invite",selectedId,friend.id)
                            busy=false
                            notice=if(ok)"تم إرسال الدعوة" else "تعذر إرسال الدعوة أو أنها موجودة مسبقًا"
                            if(ok)invitePicker=false
                        }
                    }
                },enabled=!busy){Text(friend.displayName)}
            }
        }
    },confirmButton={TextButton(onClick={invitePicker=false}){Text("إغلاق")}})

}
