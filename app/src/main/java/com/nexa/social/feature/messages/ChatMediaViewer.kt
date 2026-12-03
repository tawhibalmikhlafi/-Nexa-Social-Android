package com.nexa.social.feature.messages

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nexa.social.domain.model.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ChatMediaKind { IMAGE, VIDEO, AUDIO, FILE }
internal fun Message.chatMediaKind():ChatMediaKind {
    val mime=attachmentMime.orEmpty().lowercase()
    if(mime.startsWith("image/"))return ChatMediaKind.IMAGE
    if(mime.startsWith("video/"))return ChatMediaKind.VIDEO
    if(mime.startsWith("audio/"))return ChatMediaKind.AUDIO
    if(mime.isNotBlank()&&mime!="application/octet-stream")return ChatMediaKind.FILE
    val ext=(attachmentName?:attachmentPath.orEmpty()).substringBefore('?').substringAfterLast('.', "").lowercase()
    return when(ext){
        "jpg","jpeg","png","webp","gif","heic","heif","bmp"->ChatMediaKind.IMAGE
        "mp4","webm","mkv","mov","3gp"->ChatMediaKind.VIDEO
        "mp3","m4a","aac","wav","ogg","opus","flac"->ChatMediaKind.AUDIO
        else->ChatMediaKind.FILE
    }
}
internal fun Message.hasChatMedia()=!isDeleted&&!attachmentPath.isNullOrBlank()
internal fun Message.chatMediaLabel()=when(chatMediaKind()){ChatMediaKind.IMAGE->"صورة";ChatMediaKind.VIDEO->"فيديو";ChatMediaKind.AUDIO->"ملف صوتي";ChatMediaKind.FILE->"ملف"}
private fun Message.saveName():String {
    val name=attachmentName?.substringAfterLast('/')?.substringAfterLast('\\')?.replace(Regex("[\\x00-\\x1F]"),"")?.take(180)
    if(!name.isNullOrBlank())return name
    val ext=when(attachmentMime?.lowercase()){
        "image/png"->"png";"image/gif"->"gif";"image/webp"->"webp";"image/jpeg"->"jpg";"video/mp4"->"mp4";"video/webm"->"webm";"audio/mpeg"->"mp3";"audio/mp4"->"m4a";"application/pdf"->"pdf"
        else->attachmentPath.orEmpty().substringBefore('?').substringAfterLast('.', "").takeIf{it.matches(Regex("[A-Za-z0-9]{1,8}"))}?:"bin"
    }
    return "Nexa-${timestamp}.$ext"
}

@Composable internal fun ChatMediaThumbnail(message:Message,url:String?,modifier:Modifier=Modifier){
    Box(modifier.background(Color(0xFF202A39)),contentAlignment=Alignment.Center){
        if(message.chatMediaKind()==ChatMediaKind.IMAGE && !url.isNullOrBlank()){
            val context=LocalContext.current
            var error by remember(url){mutableStateOf(false)}
            var loading by remember(url){mutableStateOf(true)}
            AsyncImage(model=remember(url){ImageRequest.Builder(context).data(url).crossfade(true).build()},contentDescription="صورة مرفقة",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,onLoading={loading=true;error=false},onSuccess={loading=false;error=false},onError={loading=false;error=true})
            if(loading)CircularProgressIndicator(Modifier.size(24.dp),color=Color.White,strokeWidth=2.dp)
            if(error)Icon(Icons.Default.BrokenImage,"تعذر تحميل الصورة",tint=Color.White,modifier=Modifier.size(30.dp))
        }else{
            Icon(when(message.chatMediaKind()){ChatMediaKind.IMAGE->Icons.Default.Image;ChatMediaKind.VIDEO->Icons.Default.PlayCircle;ChatMediaKind.AUDIO->Icons.Default.Mic;ChatMediaKind.FILE->Icons.Default.InsertDriveFile},message.chatMediaLabel(),tint=Color.White,modifier=Modifier.size(42.dp))
        }
    }
}

@Composable internal fun ChatMediaViewer(
    messages:List<Message>,selectedId:String,onSelect:(String)->Unit,
    onResolve:suspend (String)->String?,onClose:()->Unit,onOpenMessage:(String)->Unit,
    hasOlder:Boolean,loadingOlder:Boolean,onLoadOlder:()->Unit
){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val selected=messages.firstOrNull{it.id==selectedId&&it.hasChatMedia()}
    val media=messages.filter{it.hasChatMedia()&&(selected==null||if(selected.chatMediaKind() in setOf(ChatMediaKind.IMAGE,ChatMediaKind.VIDEO))it.chatMediaKind() in setOf(ChatMediaKind.IMAGE,ChatMediaKind.VIDEO) else it.chatMediaKind()==selected.chatMediaKind())}.sortedWith(compareByDescending<Message>{it.timestamp}.thenBy{it.id})
    val index=media.indexOfFirst{it.id==selectedId}
    var url by remember(selectedId){mutableStateOf<String?>(null)}
    var loading by remember(selectedId){mutableStateOf(true)}
    var retry by remember(selectedId){mutableIntStateOf(0)}
    var saving by remember{mutableStateOf(false)}
    var status by remember(selectedId){mutableStateOf("")}
    var exportId by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(selectedId,retry,selected?.attachmentPath){
        loading=true
        url=null
        try{if(selected!=null)url=onResolve(selectedId)}finally{loading=false}
    }
    LaunchedEffect(selected){if(selected==null)onClose()}
    val saveLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        val target=result.data?.data
        val id=exportId
        exportId=null
        if(result.resultCode==Activity.RESULT_OK&&target!=null&&id!=null){
            scope.launch{
                saving=true
                try{
                    val fresh=onResolve(id)
                    if(fresh==null){status="تعذر الحصول على المرفق";return@launch}
                    val ok=withContext(Dispatchers.IO){
                        runCatching{
                            val uri=Uri.parse(fresh)
                            if(uri.scheme=="https"){
                                val connection=(java.net.URL(fresh).openConnection() as javax.net.ssl.HttpsURLConnection).apply{connectTimeout=15000;readTimeout=30000;instanceFollowRedirects=false}
                                try{
                                    check(connection.responseCode in 200..299)
                                    connection.inputStream.use{input->context.contentResolver.openOutputStream(target,"w")?.use{output->input.copyTo(output)}?:error("No output")}
                                }finally{connection.disconnect()}
                            }else if(uri.scheme in setOf("content","file")){
                                context.contentResolver.openInputStream(uri)?.use{input->context.contentResolver.openOutputStream(target,"w")?.use{output->input.copyTo(output)}?:error("No output")}?:error("No input")
                            }else error("Unsupported source")
                        }.isSuccess
                    }
                    status=if(ok)"تم حفظ المرفق" else "تعذر حفظ المرفق"
                }finally{saving=false}
            }
        }
    }
    if(selected==null)return
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        Column(Modifier.fillMaxSize().background(Color(0xFF080B12)).systemBarsPadding()){
            Row(Modifier.fillMaxWidth().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onClose){Icon(Icons.Default.Close,"إغلاق",tint=Color.White)}
                Column(Modifier.weight(1f)){
                    Text(selected.attachmentName?.takeIf{it.isNotBlank()}?:selected.chatMediaLabel(),color=Color.White,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text("${index+1} من ${media.size} محمّلة",color=Color(0xFFB8C6DA),style=MaterialTheme.typography.labelSmall)
                }
                IconButton(enabled=url!=null&&!saving,onClick={
                    exportId=selectedId
                    runCatching{saveLauncher.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type=selected.attachmentMime?.takeIf{it.contains('/')}?:"application/octet-stream";putExtra(Intent.EXTRA_TITLE,selected.saveName())})}.onFailure{exportId=null;status="لا يوجد تطبيق لحفظ الملف"}
                }){Icon(Icons.Default.Download,"حفظ المرفق",tint=Color.White)}
            }
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                when{
                    loading->CircularProgressIndicator(color=Color.White)
                    url==null->Column(horizontalAlignment=Alignment.CenterHorizontally){Text("تعذر فتح المرفق",color=Color.White);TextButton(onClick={retry++}){Text("إعادة المحاولة",color=Color(0xFF87BEFF))}}
                    selected.chatMediaKind()==ChatMediaKind.IMAGE->key(selectedId,retry){ZoomChatImage(url.orEmpty(),selected.attachmentMime){retry++}}
                    selected.chatMediaKind()==ChatMediaKind.VIDEO||selected.chatMediaKind()==ChatMediaKind.AUDIO->key(selectedId,retry){ChatFullscreenPlayer(url.orEmpty(),selected.chatMediaKind()==ChatMediaKind.AUDIO){retry++}}
                    else->Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Icon(Icons.Default.InsertDriveFile,null,tint=Color(0xFF87BEFF),modifier=Modifier.size(64.dp))
                        Text(selected.attachmentName?: "ملف مرفق",color=Color.White)
                        Text("احفظ الملف لفتحه بتطبيق يدعم نوعه.",color=Color(0xFFB8C6DA))
                    }
                }
            }
            if(saving)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(status.isNotBlank())Text(status,color=Color.White,modifier=Modifier.padding(horizontal=16.dp))
            if(selected.text.isNotBlank())Text(selected.text,color=Color.White,maxLines=4,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(12.dp))
            Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                TextButton(enabled=index>0&&!saving,onClick={onSelect(media[index-1].id)}){Text("الأحدث",color=if(index>0)Color.White else Color.Gray)}
                TextButton(onClick={onOpenMessage(selectedId)}){Text("عرض الرسالة",color=Color(0xFF87BEFF))}
                TextButton(enabled=index>=0&&index<media.lastIndex&&!saving,onClick={onSelect(media[index+1].id)}){Text("الأقدم",color=if(index<media.lastIndex)Color.White else Color.Gray)}
            }
            if(hasOlder)TextButton(onClick=onLoadOlder,enabled=!loadingOlder&&!saving,modifier=Modifier.fillMaxWidth()){Text(if(loadingOlder)"جارٍ تحميل وسائط أقدم…" else "تحميل وسائط أقدم",color=Color(0xFF87BEFF))}
        }
    }
}

@Composable private fun ZoomChatImage(url:String,mime:String?,onRetry:()->Unit){
    val context=LocalContext.current
    var scale by remember(url){mutableFloatStateOf(1f)}
    var offset by remember(url){mutableStateOf(Offset.Zero)}
    var failed by remember(url){mutableStateOf(false)}
    var busy by remember(url){mutableStateOf(true)}
    val transform=rememberTransformableState{zoom,pan,_->
        scale=(scale*zoom).coerceIn(1f,5f)
        offset=if(scale<=1f)Offset.Zero else offset+pan
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(),contentAlignment=Alignment.Center){
        val width=constraints.maxWidth.toFloat();val height=constraints.maxHeight.toFloat()
        AsyncImage(model=remember(url,mime){ImageRequest.Builder(context).data(url).apply{if(mime=="image/gif")decoderFactory(if(android.os.Build.VERSION.SDK_INT>=28)coil.decode.ImageDecoderDecoder.Factory() else coil.decode.GifDecoder.Factory())}.build()},contentDescription="الصورة بحجم كامل",contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize().transformable(transform).graphicsLayer{scaleX=scale;scaleY=scale;translationX=offset.x.coerceIn(-width*(scale-1f)/2,width*(scale-1f)/2);translationY=offset.y.coerceIn(-height*(scale-1f)/2,height*(scale-1f)/2)},onLoading={busy=true;failed=false},onSuccess={busy=false;failed=false},onError={busy=false;failed=true})
        if(busy)CircularProgressIndicator(color=Color.White)
        if(failed)Column(horizontalAlignment=Alignment.CenterHorizontally){Text("تعذر تحميل الصورة",color=Color.White);TextButton(onClick=onRetry){Text("إعادة المحاولة",color=Color(0xFF87BEFF))}}
        if(scale>1f)TextButton(onClick={scale=1f;offset=Offset.Zero},modifier=Modifier.align(Alignment.TopEnd)){Text("إعادة الحجم",color=Color.White)}
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable private fun ChatFullscreenPlayer(url:String,audio:Boolean,onRetry:()->Unit){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current
    var failed by remember(url){mutableStateOf(false)}
    var buffering by remember(url){mutableStateOf(true)}
    val player=remember(url){ExoPlayer.Builder(context.applicationContext).build().apply{setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);setMediaItem(MediaItem.fromUri(url));prepare();playWhenReady=false}}
    DisposableEffect(player,lifecycle){
        val listener=object:Player.Listener{
            override fun onPlayerError(error:PlaybackException){failed=true;buffering=false}
            override fun onPlaybackStateChanged(playbackState:Int){buffering=playbackState==Player.STATE_BUFFERING}
        }
        player.addListener(listener)
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP||event==Lifecycle.Event.ON_PAUSE)player.pause()}
        lifecycle.lifecycle.addObserver(observer)
        onDispose{lifecycle.lifecycle.removeObserver(observer);player.removeListener(listener);player.release()}
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
        AndroidView(factory={ctx->PlayerView(ctx).apply{this.player=player;useController=true;controllerShowTimeoutMs=if(audio)0 else 3500;setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);if(audio)showController()}},modifier=if(audio)Modifier.fillMaxWidth().height(220.dp) else Modifier.fillMaxSize(),update={it.player=player})
        if(buffering&&!failed)CircularProgressIndicator(color=Color.White)
        if(failed)Column(horizontalAlignment=Alignment.CenterHorizontally){Text("تعذر تشغيل المرفق",color=Color.White);TextButton(onClick=onRetry){Text("إعادة المحاولة",color=Color(0xFF87BEFF))}}
    }
}
