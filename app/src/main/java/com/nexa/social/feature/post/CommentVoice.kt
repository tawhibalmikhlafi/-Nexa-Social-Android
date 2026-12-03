package com.nexa.social.feature.post

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

internal data class VoiceDraft(val uri:String,val durationMs:Int,val waveform:List<Int>) {
    fun delete() { runCatching { File(Uri.parse(uri).path.orEmpty()).delete() } }
}

internal class CommentVoicePlayer(val player: ExoPlayer, val scope: kotlinx.coroutines.CoroutineScope) {
    var selected by mutableStateOf<String?>(null)
    var playing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var position by mutableLongStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var failed by mutableStateOf(false)
    var loadJob:Job?=null
    fun stop() { loadJob?.cancel(); player.stop(); player.clearMediaItems(); selected=null; playing=false; loading=false; position=0; failed=false }
    fun toggleSpeed() { speed=when(speed){1f->1.5f;1.5f->2f;else->1f};player.setPlaybackSpeed(speed) }
}

@Composable
internal fun rememberCommentVoicePlayer(): CommentVoicePlayer {
    val context=LocalContext.current
    val screenScope=rememberCoroutineScope()
    val state=remember { CommentVoicePlayer(ExoPlayer.Builder(context.applicationContext).build().apply {
        setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true)
    }, screenScope) }
    DisposableEffect(state) {
        val listener=object:Player.Listener{
            override fun onIsPlayingChanged(isPlaying:Boolean){state.playing=isPlaying}
            override fun onPlaybackStateChanged(playbackState:Int){
                state.loading=playbackState==Player.STATE_BUFFERING
                if(playbackState==Player.STATE_ENDED){state.player.pause();state.player.seekTo(0);state.position=0}
            }
            override fun onPlayerError(error:androidx.media3.common.PlaybackException){state.loading=false;state.playing=false;state.failed=true}
        }
        state.player.addListener(listener)
        onDispose {state.loadJob?.cancel();state.player.removeListener(listener);state.player.release()}
    }
    LaunchedEffect(state){while(true){state.position=state.player.currentPosition.coerceAtLeast(0L);delay(150)}}
    return state
}

private fun voiceTime(ms:Long):String {val s=ms.coerceAtLeast(0)/1000;return "${s/60}:${(s%60).toString().padStart(2,'0')}"}

@Composable
internal fun CompactCommentVoice(id:String,durationMs:Int,waveform:List<Int>,player:CommentVoicePlayer,resolve:suspend()->String?,modifier:Modifier=Modifier) {
    val active=player.selected==id
    val progress=if(active&&durationMs>0)(player.position.toFloat()/durationMs).coerceIn(0f,1f) else 0f
    val blue=if(MaterialTheme.colorScheme.surface.luminance()<0.5f)Color(0xFF64B5FF) else Color(0xFF0055B8)
    val bars=waveform.take(40)
    fun seek(fraction:Float){if(active&&!player.loading&&durationMs>0)player.player.seekTo((fraction.coerceIn(0f,1f)*durationMs).toLong())}
    Row(modifier.widthIn(max=240.dp).height(44.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f).height(34.dp).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(20.dp)).padding(horizontal=3.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
            IconButton(onClick={
                if(active && player.loading){player.stop()}
                else if(active&&!player.failed&&player.player.mediaItemCount>0){
                    if(player.playing)player.player.pause()else player.player.play()
                }else{
                    player.stop();player.selected=id;player.loading=true
                    player.loadJob=player.scope.launch{
                        val uri=try{resolve()}catch(e:CancellationException){throw e}catch(_:Exception){null}
                        if(player.selected==id){
                            if(uri==null){player.failed=true;player.loading=false}
                            else{
                                player.player.setMediaItem(MediaItem.fromUri(uri))
                                player.player.setPlaybackSpeed(player.speed)
                                player.player.prepare();player.player.play()
                            }
                        }
                    }
                }
            },modifier=Modifier.size(40.dp)){
                if(active&&player.loading)CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp,color=blue)
                else Icon(if(active&&player.playing)Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if(active&&player.playing)"إيقاف مؤقت" else "تشغيل الصوت",tint=blue,modifier=Modifier.size(22.dp))
            }
            Canvas(Modifier.weight(1f).height(22.dp).pointerInput(id,active,durationMs){
                detectTapGestures{seek(it.x/size.width.toFloat())}
            }.pointerInput(id,active,durationMs){
                detectHorizontalDragGestures{change,_->seek(change.position.x/size.width.toFloat())}
            }){
                if(bars.isEmpty()) drawLine(blue,Offset(0f,size.height/2),Offset(size.width,size.height/2),2.dp.toPx())
                else {
                    val step=size.width/bars.size
                    bars.forEachIndexed{i,v->
                        val height=(size.height*(v.coerceIn(0,100)/100f)).coerceAtLeast(3.dp.toPx())
                        val x=(i+0.5f)*step
                        drawLine(if((i+1f)/bars.size<=progress)blue else Color(0xFF8994A4),Offset(x,(size.height-height)/2),Offset(x,(size.height+height)/2),
                            strokeWidth=minOf(step*0.55f,3.dp.toPx()),cap=StrokeCap.Round)
                    }
                }
            }
            Text(if(active&&player.failed)"تعذر التشغيل" else voiceTime(if(active&&player.position>0)player.position else durationMs.toLong()),
                style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurface,maxLines=1)
        }
        if(active&&player.playing)TextButton(onClick={player.toggleSpeed()},contentPadding=PaddingValues(horizontal=3.dp),modifier=Modifier.width(44.dp)){
            Text("${player.speed.toString().removeSuffix(".0")}×",color=blue,style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun CommentVoiceRecorder(enabled:Boolean,onReady:(VoiceDraft)->Unit,onError:(String)->Unit,onRecordingChanged:(Boolean)->Unit){
    val context=LocalContext.current
    var recording by remember{mutableStateOf(false)}
    var elapsed by remember{mutableIntStateOf(0)}
    val recorder=remember{mutableStateOf<MediaRecorder?>(null)}
    val output=remember{mutableStateOf<File?>(null)}
    val samples=remember{mutableListOf<Int>()}
    var started by remember{mutableLongStateOf(0)}
    fun finish(keep:Boolean){
        val file=output.value
        val duration=(SystemClock.elapsedRealtime()-started).toInt().coerceAtMost(120000)
        val valid=runCatching{recorder.value?.stop();true}.getOrDefault(false)
        runCatching{recorder.value?.release()};recorder.value=null;output.value=null;recording=false;onRecordingChanged(false)
        if(keep&&valid&&file!=null&&file.length()>0&&duration>=500){
            val values=samples.toList()
            val wave=(0 until 30).map{i->
                val from=i*values.size/30;val end=(i+1)*values.size/30
                if(end>from)values.subList(from,end).maxOrNull()?:0 else values.getOrNull(from)?:0
            }
            onReady(VoiceDraft(Uri.fromFile(file).toString(),duration,wave))
        }else{file?.delete();if(keep)onError("التسجيل قصير أو تعذر حفظه")}
    }
    fun start(){
        if(!enabled||recording)return
        val file=runCatching{File.createTempFile("comment-",".m4a",context.cacheDir)}.getOrNull()?:return onError("تعذر تجهيز التسجيل")
        val instance=runCatching{MediaRecorder()}.getOrNull()?:run{file.delete();return onError("تعذر تشغيل الميكروفون")}
        runCatching{
            instance.setAudioSource(MediaRecorder.AudioSource.MIC);instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);instance.setAudioSamplingRate(44100)
            instance.setAudioChannels(1);instance.setAudioEncodingBitRate(64000);instance.setOutputFile(file.absolutePath)
            instance.prepare();instance.start()
        }.onSuccess{recorder.value=instance;output.value=file;samples.clear();elapsed=0;started=SystemClock.elapsedRealtime();recording=true;onRecordingChanged(true)}
            .onFailure{runCatching{instance.release()};file.delete();onError("تعذر تشغيل الميكروفون")}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)start()else onError("اسمح باستخدام الميكروفون")}
    DisposableEffect(Unit){onDispose{runCatching{recorder.value?.stop()};runCatching{recorder.value?.release()};output.value?.delete()}}
    LaunchedEffect(recording){while(recording){
        delay(100)
        elapsed=(SystemClock.elapsedRealtime()-started).toInt()
        val amplitude=runCatching{recorder.value?.maxAmplitude?:0}.getOrDefault(0)
        samples.add((kotlin.math.sqrt(amplitude.coerceAtLeast(0)/32767f)*100).toInt().coerceIn(0,100))
        if(elapsed>=120000){finish(true);break}
    }}
    if(recording){
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={finish(false)},modifier=Modifier.size(44.dp)){Icon(Icons.Filled.Delete,"إلغاء التسجيل",tint=MaterialTheme.colorScheme.error)}
            Text(voiceTime(elapsed.toLong()),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelMedium)
            IconButton(onClick={finish(true)},enabled=elapsed>=500,modifier=Modifier.size(44.dp)){Icon(Icons.Filled.Stop,"إيقاف ومعاينة التسجيل",tint=MaterialTheme.colorScheme.error)}
        }
    }else IconButton(onClick={if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)start()else permission.launch(Manifest.permission.RECORD_AUDIO)},enabled=enabled,modifier=Modifier.size(44.dp)){
        Icon(Icons.Filled.Mic,"تسجيل تعليق صوتي",tint=if(MaterialTheme.colorScheme.surface.luminance()<0.5f)Color(0xFF64B5FF) else Color(0xFF0055B8))
    }
}
