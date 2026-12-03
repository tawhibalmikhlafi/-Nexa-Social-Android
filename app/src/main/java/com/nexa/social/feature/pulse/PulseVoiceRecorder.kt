package com.nexa.social.feature.pulse

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.delay

/** Local recording is explicitly initiated and stopped; microphone is released on disposal. */
@Composable
internal fun PulseVoiceRecorder(enabled:Boolean,onReady:(String)->Unit,onError:(String)->Unit){
    val context=LocalContext.current
    var recording by remember{mutableStateOf(false)}
    var seconds by remember{mutableIntStateOf(0)}
    val recorder=remember{mutableStateOf<MediaRecorder?>(null)}
    val file=remember{mutableStateOf<File?>(null)}
    fun finish(keep:Boolean){
        val f=file.value
        val valid=runCatching{recorder.value?.stop();true}.getOrDefault(false)
        runCatching{recorder.value?.release()}
        recorder.value=null;file.value=null;recording=false
        if(keep&&valid&&f!=null&&f.length()>0)onReady(Uri.fromFile(f).toString())
        else{f?.delete();if(keep)onError("التسجيل قصير جدًا أو تعذر حفظه.")}
    }
    fun start(){
        if(recording||!enabled)return
        val dir=File(context.cacheDir,"pulse_voice").apply{mkdirs()}
        dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86400000}?.forEach{it.delete()}
        val output=File.createTempFile("pulse_",".m4a",dir)
        val instance=MediaRecorder()
        runCatching{
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(44100)
            instance.setAudioEncodingBitRate(96000)
            instance.setOutputFile(output.absolutePath)
            instance.prepare();instance.start()
        }.onSuccess{recorder.value=instance;file.value=output;seconds=0;recording=true}.onFailure{
            runCatching{instance.release()};output.delete();onError("تعذر تشغيل الميكروفون.")
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)start()else onError("اسمح باستخدام الميكروفون لتسجيل صوت.")}
    DisposableEffect(Unit){onDispose{runCatching{recorder.value?.stop()};runCatching{recorder.value?.release()};file.value?.delete()}}
    LaunchedEffect(recording){
        while(recording){delay(1000);seconds++;if(seconds>=120){finish(true);break}}
    }
    if(recording){
        Text("● تسجيل الصوت • "+(seconds/60)+":"+((seconds%60).toString().padStart(2,'0')),color=PulseCityDesign.pink)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            TextButton(onClick={finish(true)},enabled=seconds>=1){Text("إيقاف وحفظ")}
            TextButton(onClick={finish(false)}){Text("إلغاء التسجيل")}
        }
    }else TextButton(onClick={if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)start()else permission.launch(Manifest.permission.RECORD_AUDIO)},enabled=enabled){Text("🎙 تسجيل صوت")}
}
