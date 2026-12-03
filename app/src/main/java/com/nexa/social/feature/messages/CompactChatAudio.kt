package com.nexa.social.feature.messages

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

internal class ChatAudioController(val player:ExoPlayer){
    var selected by mutableStateOf<String?>(null)
    var playing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var position by mutableStateOf(0L)
    var duration by mutableStateOf(0L)
    var speed by mutableStateOf(1f)
    fun toggle(id:String,url:String){
        if(selected==id&&!failed&&player.mediaItemCount>0){if(playing)player.pause()else player.play();return}
        player.stop();player.clearMediaItems();selected=id;position=0;duration=0;failed=false;loading=true
        player.setMediaItem(MediaItem.fromUri(url));player.setPlaybackSpeed(speed);player.prepare();player.play()
    }
    fun nextSpeed(){speed=when(speed){1f->1.5f;1.5f->2f;else->1f};player.setPlaybackSpeed(speed)}
}
@Composable internal fun rememberChatAudio():ChatAudioController{
    val context=LocalContext.current
    val state=remember{ChatAudioController(ExoPlayer.Builder(context.applicationContext).build().apply{setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true)})}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(state,lifecycle){
        val listener=object:Player.Listener{
            override fun onIsPlayingChanged(isPlaying:Boolean){state.playing=isPlaying}
            override fun onPlaybackStateChanged(playbackState:Int){
                state.loading=playbackState==Player.STATE_BUFFERING
                if(playbackState==Player.STATE_ENDED){state.player.pause();state.player.seekTo(0)}
            }
            override fun onPlayerError(error:androidx.media3.common.PlaybackException){state.failed=true;state.loading=false;state.playing=false}
        }
        state.player.addListener(listener)
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->if(event==androidx.lifecycle.Lifecycle.Event.ON_STOP)state.player.pause()}
        lifecycle.lifecycle.addObserver(observer)
        onDispose{lifecycle.lifecycle.removeObserver(observer);state.player.removeListener(listener);state.player.release()}
    }
    LaunchedEffect(state){while(true){state.position=state.player.currentPosition.coerceAtLeast(0L);state.duration=state.player.duration.coerceAtLeast(0L);delay(200)}}
    return state
}
internal fun chatAudioTime(ms:Long):String {val seconds=ms.coerceAtLeast(0)/1000;return "${seconds/60}:${(seconds%60).toString().padStart(2,'0')}"}
@Composable internal fun CompactChatAudio(id:String,url:String?,audio:ChatAudioController,color:Color,modifier:Modifier=Modifier){
    val active=audio.selected==id
    Row(modifier.widthIn(min=200.dp,max=270.dp).height(48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
        IconButton(onClick={url?.let{audio.toggle(id,it)}},enabled=url!=null,modifier=Modifier.size(44.dp)){
            if(active&&audio.loading)CircularProgressIndicator(Modifier.size(20.dp),color=color,strokeWidth=2.dp)
            else Icon(if(active&&audio.playing)Icons.Filled.Pause else Icons.Filled.PlayArrow,if(active&&audio.playing)"إيقاف مؤقت" else "تشغيل الصوت",tint=color)
        }
        Column(Modifier.weight(1f)){
            Slider(value=if(active&&audio.duration>0)(audio.position.toFloat()/audio.duration).coerceIn(0f,1f) else 0f,
                onValueChange={if(active&&audio.duration>0)audio.player.seekTo((it*audio.duration).toLong())},
                enabled=active&&audio.duration>0,modifier=Modifier.fillMaxWidth().height(24.dp),colors=SliderDefaults.colors(thumbColor=color,activeTrackColor=color,inactiveTrackColor=color.copy(alpha=.25f)))
            Text(when{active&&audio.failed->"تعذر التشغيل";active->chatAudioTime(audio.position)+" / "+chatAudioTime(audio.duration);url==null->"بانتظار التحميل";else->"رسالة صوتية"},color=color,style=MaterialTheme.typography.labelSmall,maxLines=1)
        }
        TextButton(onClick={audio.nextSpeed()},enabled=active,contentPadding=PaddingValues(0.dp),modifier=Modifier.width(42.dp)){Text(if(active)"${audio.speed.toString().removeSuffix(".0")}×" else "1×",color=color)}
    }
}
