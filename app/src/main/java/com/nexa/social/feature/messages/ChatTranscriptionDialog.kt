package com.nexa.social.feature.messages

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val MAX_TRANSCRIBE_BYTES=25L*1024L*1024L
private val transcriptionHttp=OkHttpClient.Builder().connectTimeout(20,TimeUnit.SECONDS).readTimeout(60,TimeUnit.SECONDS).build()
private fun copyBounded(source:InputStream,file:File){file.outputStream().use{out->val buf=ByteArray(8192);var total=0L;while(true){val n=source.read(buf);if(n<0)break;total+=n;if(total>MAX_TRANSCRIBE_BYTES)throw IllegalArgumentException("size");out.write(buf,0,n)};require(total>0)}}
private suspend fun privateAudioCopy(context:Context,url:String,mime:String?):File=withContext(Dispatchers.IO){
    val suffix=when(mime){"audio/mpeg"->".mp3";"audio/wav","audio/x-wav"->".wav";"audio/ogg"->".ogg";"audio/aac"->".aac";else->".m4a"}
    val file=File.createTempFile("nexa_transcription_",suffix,context.cacheDir)
    try{
        val uri=Uri.parse(url)
        if(uri.scheme=="https"){transcriptionHttp.newCall(Request.Builder().url(url).build()).execute().use{r->require(r.isSuccessful);val body=r.body?:error("empty");require(body.contentLength()<=MAX_TRANSCRIBE_BYTES);body.byteStream().use{copyBounded(it,file)}}}
        else if(uri.scheme=="file"||uri.scheme=="content"){context.contentResolver.openInputStream(uri)?.use{copyBounded(it,file)}?:error("file")}
        else error("unsupported")
        file
    }catch(e:Exception){file.delete();throw e}
}

@Composable internal fun ChatTranscriptionDialog(url:String?,mime:String?,onDismiss:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var arabic by remember{mutableStateOf(true)}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var result by remember{mutableStateOf("")}
    var job by remember{mutableStateOf<Job?>(null)}
    DisposableEffect(Unit){onDispose{job?.cancel()}}
    AlertDialog(onDismissRequest={job?.cancel();onDismiss()},title={Text("تحويل الصوت إلى نص (تجريبي)")},text={Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("تُعالَج الرسالة الصوتية على الجهاز بعد تنزيلها. يحتاج المحرك إلى جهاز ولغة مدعومين؛ العربية تجريبية وقد لا تتوفر.",style=MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(selected=arabic,enabled=!busy,onClick={arabic=true},label={Text("العربية")});FilterChip(selected=!arabic,enabled=!busy,onClick={arabic=false},label={Text("الإنجليزية")})}
        if(Build.VERSION.SDK_INT<31)Text("يتطلب هذا المحرك Android 12 أو أحدث.")
        if(url==null)Text("الملف الصوتي غير متاح حاليًا.")
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotBlank())Text(status)
        if(result.isNotBlank())Text(result)
    }},confirmButton={TextButton(enabled=!busy&&url!=null&&Build.VERSION.SDK_INT>=31,onClick={
        busy=true;result="";status="فحص دعم اللغة…"
        job=scope.launch{
            var file:File?=null
            val recognizer=runCatching{
                SpeechRecognition.getClient(speechRecognizerOptions{
                    locale=if(arabic)Locale.forLanguageTag("ar-SA")else Locale.US
                    preferredMode=if(arabic)SpeechRecognizerOptions.Mode.MODE_ADVANCED else SpeechRecognizerOptions.Mode.MODE_BASIC
                })
            }.getOrNull()
            try{
                if(recognizer==null){status="المحرك غير متاح على هذا الجهاز";return@launch}
                var availability=recognizer.checkStatus()
                if(availability==FeatureStatus.DOWNLOADABLE){
                    status="تنزيل نموذج التعرف على الصوت…"
                    recognizer.download.collect{event->if(event is DownloadStatus.DownloadFailed)status="تعذر تنزيل النموذج"}
                    availability=recognizer.checkStatus()
                }
                if(availability!=FeatureStatus.AVAILABLE){status="الجهاز أو اللغة غير مدعومين حاليًا";return@launch}
                status="تحميل التسجيل ومعالجته محليًا…"
                val audio=privateAudioCopy(context,url!!,mime);file=audio
                withTimeout(180000){
                    recognizer.startRecognition(speechRecognizerRequest{audioSource=AudioSource.fromFile(audio)}).collect{response->
                        if(response is SpeechRecognizerResponse.FinalTextResponse)result=(result+" "+response.text).trim()
                        else if(response is SpeechRecognizerResponse.ErrorResponse)status="تعذر تحليل التسجيل؛ قد تكون صيغة الملف غير مدعومة"
                    }
                }
                status=if(result.isBlank())"لم يُستخرج نص قابل للعرض" else "اكتمل التحويل"
            }catch(e:TimeoutCancellationException){status="تجاوز التحليل المدة المسموح بها"}catch(e:CancellationException){throw e}catch(_:Exception){status="تعذر التحويل على هذا الجهاز أو لهذه الصيغة"}
            finally{runCatching{recognizer?.close()};file?.delete();busy=false}
        }
    }){Text("تحويل إلى نص")}},dismissButton={TextButton(onClick={job?.cancel();onDismiss()}){Text("إغلاق")}})
}
