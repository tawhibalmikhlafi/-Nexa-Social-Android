package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable internal fun ChatTranscriptionDialog(url:String?,mime:String?,onDismiss:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var arabic by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var result by remember{mutableStateOf("")}
    var job by remember{mutableStateOf<Job?>(null)}
    val language=if(arabic)ChatSpeechLanguage.ARABIC else ChatSpeechLanguage.ENGLISH
    val modelReady=remember(language,busy){ChatSpeechEngine.isInstalled(context,language)}
    DisposableEffect(Unit){onDispose{job?.cancel()}}
    AlertDialog(onDismissRequest={job?.cancel();onDismiss()},title={Text("تحويل الصوت إلى نص (تجريبي)")},text={
        Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("معالجة التسجيل على الهاتف بعد تنزيل نموذج اللغة. لا يُرسل التسجيل إلى خدمة تحويل خارجية.",style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                FilterChip(selected=arabic,enabled=!busy,onClick={arabic=true;status="";result=""},label={Text("العربية")})
                FilterChip(selected=!arabic,enabled=!busy,onClick={arabic=false;status="";result=""},label={Text("الإنجليزية")})
            }
            if(!modelReady)Text(if(arabic)"تنزيل النموذج العربي نحو 318 ميغابايت. يُفضّل Wi-Fi؛ يحتاج مساحة وذاكرة كافيتين. دقة اللهجات غير مضمونة." else "النموذج الإنجليزي نحو 40 ميغابايت. يُفضّل Wi-Fi.")
            if(url==null)Text("الملف الصوتي غير متاح حاليًا.")
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(status.isNotBlank())Text(status)
            if(result.isNotBlank())Text(result)
        }
    },confirmButton={TextButton(enabled=!busy&&url!=null,onClick={
        val source=url?:return@TextButton
        busy=true;result="";status="جارٍ التحقق…"
        job=scope.launch{
            try{
                val model=ChatSpeechEngine.install(context,language){s->withContext(Dispatchers.Main){status=s}}
                status="جارٍ تجهيز التسجيل…"
                result=ChatSpeechEngine.transcribe(context,source,mime,model)
                status=if(result.isBlank())"لم يُستخرج نص واضح" else "اكتمل التحويل"
            }catch(e:CancellationException){throw e}
            catch(e:ChatSpeechException){status=e.userMessage}
            catch(_:LinkageError){status="محرك الصوت غير متوافق مع هذا الجهاز"}
            catch(_:Exception){status="تعذر التحويل. تحقق من المساحة والاتصال وصيغة التسجيل."}
            finally{busy=false}
        }
    }){Text(if(modelReady)"تحويل إلى نص" else "تنزيل النموذج والتحويل")}},dismissButton={TextButton(onClick={job?.cancel();onDismiss()}){Text("إغلاق")}})
}
