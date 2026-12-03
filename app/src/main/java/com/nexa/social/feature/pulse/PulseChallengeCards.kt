package com.nexa.social.feature.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import java.time.Instant
import java.time.Duration
import kotlinx.coroutines.delay

internal fun JsonObject.challengeText(key:String):String=runCatching{get(key)?.takeUnless{it.isJsonNull}?.asString.orEmpty()}.getOrDefault("")
internal fun JsonObject.challengeNumber(key:String):Long=runCatching{get(key)?.asLong?:0L}.getOrDefault(0L)
internal fun JsonObject.challengeFlag(key:String):Boolean=runCatching{get(key)?.asBoolean==true}.getOrDefault(false)
internal fun challengeInstant(value:String):Instant?=runCatching{Instant.parse(value)}.getOrNull()
internal fun challengeState(start:String,end:String,now:Instant):String=when{
    challengeInstant(end)?.let{now>=it}==true->"ENDED"
    challengeInstant(start)?.let{now<it}==true->"UPCOMING"
    challengeInstant(end)!=null && challengeInstant(start)!=null->"OPEN"
    else->"UNKNOWN"
}
internal fun challengeKind(kind:String):String=when(kind){
    "weekly"->"بطولة أسبوعية";"monthly"->"بطولة شهرية";"cup"->"كأس نيكسا";"cup_qualifier"->"تصفيات الكأس"
    "duel"->"مواجهة";"team"->"فرق";"world"->"عوالم";"lightning"->"برق";"live"->"فعالية مباشرة"
    "private"->"خاص";"talent"->"مواهب";"creative"->"إبداع";"collab"->"تعاون";"country"->"ثقافات";"opinion"->"رأي";"charity"->"مبادرة";else->"تحدي المجتمع"
}

@Composable internal fun ChallengeCountdown(start:String,end:String,compact:Boolean=false,onBoundary:()->Unit={}){
    var now by remember(start,end){mutableStateOf(Instant.now())}
    val callback by rememberUpdatedState(onBoundary)
    LaunchedEffect(start,end){
        var previous=challengeState(start,end,now)
        while(true){
            delay(1000);now=Instant.now()
            val state=challengeState(start,end,now)
            if(state!=previous){previous=state;callback()}
        }
    }
    val status=challengeState(start,end,now)
    val from=challengeInstant(start);val until=challengeInstant(end)
    val target=if(status=="UPCOMING")from else until
    val seconds=target?.let{Duration.between(now,it).seconds.coerceAtLeast(0)}?:0L
    val color=when(status){"OPEN"->Color(0xFF6EE7B7);"UPCOMING"->PulseCityDesign.cyan;else->PulseCityDesign.gold}
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(when(status){"OPEN"->"● نشط الآن";"UPCOMING"->"◷ يبدأ بعد";"ENDED"->"انتهى التحدي";else->"الوقت غير متاح"},color=color,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            if(status=="OPEN"||status=="UPCOMING"){
                val d=seconds/86400
                val clock=String.format(java.util.Locale.US,"%02d:%02d:%02d",(seconds/3600)%24,(seconds/60)%60,seconds%60)
                Text(if(d>0)"${d}ي  $clock" else clock,color=Color.White,fontWeight=FontWeight.Bold,style=if(compact)MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall)
            }
        }
        if(from!=null&&until!=null&&status!="UNKNOWN"){
            val total=Duration.between(from,until).seconds.coerceAtLeast(1)
            val elapsed=Duration.between(from,now).seconds.coerceIn(0,total)
            LinearProgressIndicator(progress={elapsed.toFloat()/total.toFloat()},modifier=Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp)),color=color,trackColor=Color(0xFF34354C))
        }
    }
}

@Composable internal fun ChallengeStatusPill(label:String,color:Color=PulseCityDesign.cyan){
    Text(label,color=color,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,modifier=Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha=.12f)).padding(horizontal=9.dp,vertical=5.dp))
}

@Composable internal fun ChallengeCatalogCard(row:JsonObject,onOpen:()->Unit,onBoundary:()->Unit){
    PulseGlassCard(accent=PulseCityDesign.cyan,padding=14){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ChallengeStatusPill(challengeKind(row.challengeText("kind")))
            if(row.challengeFlag("submitted"))ChallengeStatusPill("نشرت",Color(0xFF6EE7B7))
            else if(row.challengeFlag("joined"))ChallengeStatusPill("منضم",Color(0xFF6EE7B7))
            if(row.challengeFlag("voted"))ChallengeStatusPill("صوّتت",PulseCityDesign.gold)
        }
        Text(row.challengeText("title"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=Color.White,maxLines=2,overflow=TextOverflow.Ellipsis)
        Text(row.challengeText("description"),color=PulseCityDesign.muted,maxLines=3,overflow=TextOverflow.Ellipsis)
        ChallengeCountdown(row.challengeText("starts_at"),row.challengeText("ends_at"),true,onBoundary)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Text("المشاركون: "+row.challengeNumber("member_count"),color=Color.White,style=MaterialTheme.typography.labelMedium)
            Text("المشاركات: "+row.challengeNumber("entry_count"),color=Color.White,style=MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(onClick=onOpen,modifier=Modifier.fillMaxWidth()){Text(if(row.challengeText("challenge_status")=="ENDED")"عرض النتائج" else "عرض التحدي",fontWeight=FontWeight.Bold)}
    }
}

@Composable internal fun ChallengeDuelScore(row:JsonObject,onProfile:(String)->Unit){
    val a=row.challengeNumber("challenger_votes");val b=row.challengeNumber("challenged_votes")
    val result=row.challengeText("outcome")
    PulseGlassCard(accent=PulseCityDesign.pink){
        Text(row.challengeText("title"),fontWeight=FontWeight.Bold,color=Color.White)
        ChallengeStatusPill(if(result.isNotBlank())"نتيجة معتمدة" else "مواجهة الأصدقاء",PulseCityDesign.gold)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                TextButton(onClick={onProfile(row.challengeText("challenger_id"))}){Text(row.challengeText("challenger_name"),maxLines=1,overflow=TextOverflow.Ellipsis)}
                Text(a.toString(),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,color=PulseCityDesign.cyan)
            }
            Text("VS",color=PulseCityDesign.muted,fontWeight=FontWeight.Bold)
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                TextButton(onClick={onProfile(row.challengeText("challenged_user_id"))}){Text(row.challengeText("challenged_name"),maxLines=1,overflow=TextOverflow.Ellipsis)}
                Text(b.toString(),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,color=PulseCityDesign.pink)
            }
        }
        LinearProgressIndicator(progress={if(a+b>0)a.toFloat()/(a+b).toFloat() else .5f},modifier=Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),color=PulseCityDesign.cyan,trackColor=PulseCityDesign.pink)
        Text(when(result){
            "WIN_A"->"🏆 الفائز: "+row.challengeText("challenger_name")
            "WIN_B"->"🏆 الفائز: "+row.challengeText("challenged_name")
            "DRAW"->"تعادل — نتيجة مثبتة"
            "NO_CONTEST"->"لا فائز: لم يشارك الطرفان"
            "EXPIRED"->"انتهت الدعوة دون قبول"
            else->if(challengeInstant(row.challengeText("ends_at"))?.isAfter(Instant.now())==true)"المواجهة مستمرة • أصوات المجتمع" else "بانتظار اعتماد الخادم"
        },color=PulseCityDesign.gold,fontWeight=FontWeight.Bold)
        if(result.startsWith("WIN"))Text("جائزة الفوز المؤهل: 25 عملة",color=PulseCityDesign.muted)
    }
}
