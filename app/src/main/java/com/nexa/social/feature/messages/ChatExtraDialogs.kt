package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions

@Composable internal fun ChatTranslationDialog(original:String,onDismiss:()->Unit){
    val languages=listOf("ar" to "العربية","en" to "الإنجليزية","fr" to "الفرنسية","tr" to "التركية","es" to "الإسبانية")
    var source by remember{mutableStateOf(if(original.any{it in '\u0600'..'\u06ff'})"ar" else "en")}
    var target by remember{mutableStateOf(if(source=="ar")"en" else "ar")}
    var translated by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val client=remember{mutableStateOf<com.google.mlkit.nl.translate.Translator?>(null)}
    DisposableEffect(Unit){onDispose{client.value?.close();client.value=null}}
    AlertDialog(onDismissRequest=onDismiss,title={Text("ترجمة على الجهاز")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("قد يحتاج تنزيل نموذج اللغة أول مرة؛ لا يُرسل نص الرسالة إلى خدمة ترجمة خارجية.",style=MaterialTheme.typography.bodySmall)
        Text("من:");languages.forEach{(code,label)->FilterChip(selected=source==code,enabled=!busy,onClick={source=code;translated=""},label={Text(label)})}
        Text("إلى:");Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){languages.take(3).forEach{(code,label)->FilterChip(selected=target==code,enabled=!busy,onClick={target=code;translated=""},label={Text(label)})}}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(translated.isNotBlank())Text(translated)
    }},confirmButton={TextButton(enabled=!busy&&source!=target,onClick={
        busy=true;error="";translated=""
        runCatching{
            client.value?.close()
            val translator=Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
            client.value=translator
            translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).addOnSuccessListener{
                if(client.value===translator)translator.translate(original).addOnSuccessListener{if(client.value===translator){translated=it;busy=false}}.addOnFailureListener{if(client.value===translator){error="تعذرت الترجمة";busy=false}}
            }.addOnFailureListener{if(client.value===translator){error="تعذر تنزيل نموذج اللغة؛ تحقق من Wi-Fi";busy=false}}
        }.onFailure{error="الترجمة غير متاحة";busy=false}
    }){Text("ترجمة")}},dismissButton={TextButton(onClick=onDismiss){Text("إغلاق")}})
}

@Composable internal fun ChatStickerDialog(onDismiss:()->Unit,onPick:(String)->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text("رموز تعبيرية")},text={Column{
        listOf(listOf("❤️","😂","👍","🔥"),listOf("🎉","🥰","🙏","🌹"),listOf("😎","🤝","💯","👋")).forEach{row->Row(horizontalArrangement=Arrangement.SpaceEvenly,modifier=Modifier.fillMaxWidth()){row.forEach{s->TextButton(onClick={onPick(s)}){Text(s,fontSize=24.sp)}}}}
    }},confirmButton={TextButton(onClick=onDismiss){Text("إغلاق")}})
}

@Composable internal fun ChatShareDialog(kind:String,onDismiss:()->Unit,onShare:(String)->Unit){
    var name by remember{mutableStateOf("")};var value by remember{mutableStateOf("")}
    val location=kind=="location"
    val valid=if(location)runCatching{val u=android.net.Uri.parse(value.trim());u.scheme=="https"&&!u.host.isNullOrBlank()}.getOrDefault(false) else name.isNotBlank()&&value.trim().matches(Regex("[+0-9 ()-]{3,30}"))
    AlertDialog(onDismissRequest=onDismiss,title={Text(if(location)"مشاركة موقع باختيارك" else "مشاركة جهة اتصال")},text={Column{
        Text(if(location)"ألصق رابط المكان من تطبيق الخرائط. لا يتم طلب موقعك الحالي تلقائيًا." else "أدخل بيانات جهة الاتصال التي تسمح بمشاركتها. لا تُقرأ جهات اتصال الهاتف تلقائيًا.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(name,{name=it.take(100)},label={Text(if(location)"اسم المكان (اختياري)" else "الاسم")})
        OutlinedTextField(value,{value=it.take(2000)},label={Text(if(location)"رابط HTTPS" else "رقم الهاتف")})
    }},confirmButton={TextButton(enabled=valid,onClick={onShare(if(location)"📍 "+name.trim()+"\n"+value.trim() else "👤 "+name.trim()+"\n"+value.trim())}){Text("إضافة للرسالة")}},dismissButton={TextButton(onClick=onDismiss){Text("إلغاء")}})
}
