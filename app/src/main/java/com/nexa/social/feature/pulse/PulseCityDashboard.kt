package com.nexa.social.feature.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Layout and color tokens from Figma Nexa Pulse / 2:11, 2:74, 2:133, 2:189, 2:245.
internal object PulseCityDesign {
    val background=Color(0xFF0D0B21)
    val surface=Color(0xFF1C1835)
    val outline=Color(0xFF453660)
    val text=Color(0xFFF8F6FF)
    val muted=Color(0xFFBFB5D7)
    val purple=Color(0xFFC084FC)
    val cyan=Color(0xFF67E8F9)
    val gold=Color(0xFFFFD27C)
    val pink=Color(0xFFF9A8D4)
    val action=Color(0xFF7638CB)
}
internal enum class PulseCityTab(val label:String,val title:String,val subtitle:String){
    TODAY("اليوم","نبض نيكسا","كل يوم تجربة جديدة"),
    COMPETE("نافس","نافس","اختر ساحتك • نتائج وقواعد واضحة"),
    DISCOVER("اكتشف","اكتشف","الأنشطة والمواهب والفعاليات"),
    SHOP("المتجر","متجر النبض","عملات تجميلية • لا قيمة نقدية"),
    IDENTITY("هويتي","هويتي","بصمة النبض • رتب وإنجازات")
}
private data class Destination(val key:String,val title:String,val subtitle:String)
private data class CityPage(val eyebrow:String,val title:String,val description:String,val cta:String,val target:String,val accent:Color,val tiles:List<Destination>,val rows:List<Destination>)
private fun d(key:String,title:String,sub:String)=Destination(key,title,sub)
private fun page(tab:PulseCityTab):CityPage=when(tab){
    PulseCityTab.TODAY->CityPage("تحدي اليوم","اصنع نبضتك الخاصة","شارك واكتشف تجارب المجتمع.","شارك في تحدي اليوم","daily",PulseCityDesign.gold,
        listOf(d("tab:COMPETE","المنافسات","بطولات ومواجهات"),d("tab:DISCOVER","الاكتشاف","رادار وفعاليات"),d("community","المجتمع","مواهب وتعاون"),d("tab:SHOP","المكافآت","محفظة وهدايا")),
        listOf(d("calendar","تقويم النبض","المنافسات الحالية والقادمة"),d("notifications","إشعارات النبض","الدعوات والنتائج والتنبيهات"),d("archive","أرشيف التحديات","تصفح التحديات السابقة"),d("daily","المشاركات","نبضات المجتمع ومناقشاته")))
    PulseCityTab.COMPETE->CityPage("ساحة المنافسات","تحديات نيكسا","اكتشف التحديات النشطة والقادمة ونتائجك.","استعرض كل التحديات","challenges",PulseCityDesign.gold,
        listOf(d("duel","ساحة المواجهات","منافسة فردية"),d("world_league","دوري العوالم","جدول وترتيب"),d("lightning","تحديات البرق","5 • 15 • 30 دقيقة"),d("quiz","معركة العقول","أسئلة وترتيب")),
        listOf(d("my_challenges","تحدياتي","انضماماتك ومشاركاتك وتصويتك"),d("cup","كأس نيكسا","التصفيات والجولات"),d("kingdoms","ممالك النبض","فرق دائمة وأعضاء"),d("team","تحديات الفرق","انضم إلى فريق"),d("private","التحديات الخاصة","دعوة الأصدقاء"),d("live","النبض المباشر","فعاليات وتصويت متجدد"),d("season","البطولات الموسمية","أسبوعية وشهرية"),d("world","بطولات العوالم","نافس باسم عالمك"),d("board","لوحة المتصدرين","يومي • أسبوعي • شهري"),d("votes","التصويت المباشر","صوت لمشاركة"),d("cup_bracket","شجرة الكأس","المباريات والمتأهلون"),d("create","إنشاء تحدٍّ","أنشئ منافستك")))
    PulseCityTab.DISCOVER->CityPage("رادار النبض","الفعاليات الآن","اكتشف الأنشطة دون كشف موقعك.","فتح الرادار","radar",PulseCityDesign.cyan,
        listOf(d("map","نبض العالم","النشاط المجمع"),d("calendar","تقويم النبض","الفعاليات والمنافسات"),d("academy","أكاديمية النبض","مسارات التعلم"),d("talent","نبض المواهب","اكتشف الإبداع")),
        listOf(d("media","النبض الصوتي والمرئي","مسابقات تدعم الصوت والصورة والفيديو"),d("polls","نبض الرأي","استطلاعات المجتمع"),d("projects","نبض التعاون","مشاريع وقصص مشتركة"),d("community","مجتمع النبض","كل أنواع التحديات"),d("anon","النبض المجهول","شارك دون إظهار اسمك")))
    PulseCityTab.SHOP->CityPage("محفظتي","رصيد عملات نيكسا","العملات تُكتسب من مكافآت الإنجازات.","عرض المحفظة","wallet",PulseCityDesign.gold,
        listOf(d("shop","إطارات شخصية","أورورا • ذهبي"),d("shop","ثيمات","المحيط • الوردي"),d("shop","أوسمة","نجمة النبض"),d("gifts","هدايا","تقدير الأصدقاء")),
        listOf(d("rewards","المكافآت","استلم المكافآت المؤهلة"),d("inventory","مشترياتي","جهّز المظاهر المملوكة"),d("wallet","سجل العمليات","الخصومات والإهداءات")))
    PulseCityTab.IDENTITY->CityPage("بصمة النبض","رحلتك في نيكسا","الرتبة والخبرة والمظهر الشخصي.","عرض جواز النبض","passport",PulseCityDesign.purple,
        listOf(d("museum","متحف الإنجازات","كؤوس وأوسمة"),d("passport","جواز السفر","مشاركات وفعاليات"),d("missions","المهام","تقدم اختياري"),d("inventory","التخصيص","مظهر وإطار")),
        listOf(d("identity","بصمة النبض","الرتبة والمظهر المجهز"),d("xp","نقاط الخبرة","مستويات وتقدم"),d("streak","سلسلة النبض","أيام المشاركة المتتالية"),d("hall","قاعة المشاهير","ترتيب المبدعين"),d("justice","مركز العدالة","اعتراضات ومراجعة النتائج"),d("notifications","الإشعارات","الدعوات والنتائج")))
}
@Composable
internal fun PulseCityNav(tab:PulseCityTab,onTab:(PulseCityTab)->Unit){
    Surface(color=PulseCityDesign.background,shadowElevation=6.dp){
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp).border(1.dp,PulseCityDesign.outline,RoundedCornerShape(14.dp)).padding(3.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
            PulseCityTab.entries.forEach { item ->
                val selected=tab==item
                Column(Modifier.weight(1f).heightIn(min=54.dp).clip(RoundedCornerShape(10.dp)).background(if(selected) PulseCityDesign.surface else Color.Transparent)
                    .clickable(role=Role.Tab){onTab(item)}.padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Text(if(selected)"●" else "○",color=if(selected)PulseCityDesign.purple else PulseCityDesign.muted,fontSize=16.sp)
                    Text(item.label,fontSize=11.sp,fontWeight=FontWeight.Bold,color=if(selected)PulseCityDesign.purple else PulseCityDesign.text,maxLines=1)
                }
            }
        }
    }
}
@Composable
private fun CityDestination(item:Destination,index:String?,modifier:Modifier=Modifier,onOpen:(String)->Unit){
    Column(modifier.clip(RoundedCornerShape(if(index==null)14.dp else 16.dp)).background(PulseCityDesign.surface).border(1.dp,PulseCityDesign.outline,RoundedCornerShape(if(index==null)14.dp else 16.dp))
        .clickable(role=Role.Button){onOpen(item.key)}.padding(horizontal=if(index==null)14.dp else 12.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(if(index==null)2.dp else 4.dp)){
        if(index!=null)Text(index,color=PulseCityDesign.cyan,fontSize=13.sp,fontWeight=FontWeight.Bold)
        Text(item.title,modifier=Modifier.fillMaxWidth(),fontSize=if(index==null)17.sp else 16.sp,fontWeight=FontWeight.Bold,color=PulseCityDesign.text,textAlign=TextAlign.Right)
        Text(item.subtitle,modifier=Modifier.fillMaxWidth(),fontSize=12.sp,color=PulseCityDesign.muted,textAlign=TextAlign.Right)
    }
}
@Composable
internal fun PulseCityDashboard(tab:PulseCityTab,promptTitle:String?,promptDescription:String?,onOpen:(String)->Unit,owner:Boolean=false){
    val p=page(tab)
    LazyColumn(Modifier.fillMaxSize().background(PulseCityDesign.background),contentPadding=PaddingValues(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("NEXA PULSE",fontSize=11.sp,color=PulseCityDesign.cyan,fontWeight=FontWeight.Bold)
                Text(tab.title,Modifier.fillMaxWidth(),fontSize=25.sp,fontWeight=FontWeight.Bold,color=PulseCityDesign.text,textAlign=TextAlign.Right)
                Text(tab.subtitle,Modifier.fillMaxWidth(),fontSize=13.sp,color=PulseCityDesign.muted,textAlign=TextAlign.Right)
            }
        }
        item{
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PulseCityDesign.surface).border(1.dp,p.accent,RoundedCornerShape(18.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(p.eyebrow,Modifier.fillMaxWidth(),fontSize=13.sp,fontWeight=FontWeight.Bold,color=p.accent,textAlign=TextAlign.Right)
                Text(if(tab==PulseCityTab.TODAY)promptTitle?:p.title else p.title,Modifier.fillMaxWidth(),fontSize=24.sp,fontWeight=FontWeight.Bold,color=PulseCityDesign.text,textAlign=TextAlign.Right)
                Text(if(tab==PulseCityTab.TODAY)promptDescription?.takeIf{it.isNotBlank()}?:p.description else p.description,Modifier.fillMaxWidth(),fontSize=14.sp,color=PulseCityDesign.muted,textAlign=TextAlign.Right)
                Button(onClick={onOpen(p.target)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=PulseCityDesign.action,contentColor=PulseCityDesign.text)){Text(p.cta,fontSize=16.sp,fontWeight=FontWeight.Bold)}
            }
        }
        if(tab==PulseCityTab.TODAY){
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                CityDestination(d("xp","نقاط الخبرة","تابع تقدمك"),"XP",Modifier.weight(1f),onOpen)
                CityDestination(d("missions","المهام","يومية وأسبوعية"),"01",Modifier.weight(1f),onOpen)
            }}
            item{CityDestination(d("duel","تحدي الأصدقاء","دعوات ومواجهات ونتائج مثبتة"),null,Modifier.fillMaxWidth(),onOpen)}
            item{Text("مدينة النبض",fontSize=19.sp,fontWeight=FontWeight.Bold,color=PulseCityDesign.text)}
        }
        p.tiles.chunked(2).forEachIndexed{index,pair->item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            pair.forEachIndexed{i,item->CityDestination(item,(index*2+i+1).toString().padStart(2,'0'),Modifier.weight(1f),onOpen)}
        }}}
        p.rows.forEach{row->item{CityDestination(row,null,Modifier.fillMaxWidth(),onOpen)}}
        if(owner && tab==PulseCityTab.IDENTITY)item{CityDestination(d("pulse_admin","إدارة نبض نيكسا","لوحة المالك • البلاغات والتحكم"),null,Modifier.fillMaxWidth(),onOpen)}
        item{Spacer(Modifier.height(12.dp))}
    }
}
@Composable
internal fun PulseCityCommunity(onBack:()->Unit,onOpen:(String)->Unit,media:Boolean=false){
    val sections=if(media) listOf(d("creative","الإبداع المرئي","صور وفيديو"),d("talent","المواهب","صور وفيديو وصوت"),d("custom","تحديات المجتمع","مشاركات صوتية ومرئية")) else listOf(
        d("custom","تحديات المجتمع","أنشئ تحديًا أو شارك"),d("talent","نبض المواهب","اكتشف أعمال المجتمع"),d("creative","الإبداع","الفنون والتصميم"),d("charity","نبض الخير","مبادرات آمنة"),d("projects","التعاون","مشاريع وقصص مشتركة"),d("country","الثقافات","تجارب متنوعة"),d("opinion","الرأي","تحديات الرأي"),d("polls","الاستطلاعات","أنشئ تصويتًا"),d("anon","النبض المجهول","مشاركات دون اسم"),d("media","الصوت والصورة","مشاركات متعددة الوسائط"))
    Column(Modifier.fillMaxSize().background(PulseCityDesign.background)){
        com.nexa.social.ui.components.NexaTopBar(title=if(media)"النبض الصوتي والمرئي" else "مجتمع النبض",onBack=onBack)
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            sections.forEach{item->item{CityDestination(item,null,Modifier.fillMaxWidth(),onOpen)}}
        }
    }
}
