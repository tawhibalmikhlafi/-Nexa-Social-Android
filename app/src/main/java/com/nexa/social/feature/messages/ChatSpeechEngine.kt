package com.nexa.social.feature.messages

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.InputStream
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

internal enum class ChatSpeechLanguage(val modelName:String,val minFreeBytes:Long){
    ARABIC("vosk-model-ar-mgb2-0.4",1200L*1024*1024),
    ENGLISH("vosk-model-small-en-us-0.15",180L*1024*1024)
}
internal class ChatSpeechException(val userMessage:String):Exception(userMessage)

internal object ChatSpeechEngine{
    private const val MAX_AUDIO=25L*1024*1024
    private const val MAX_ARCHIVE=500L*1024*1024
    private const val MAX_UNPACKED=1000L*1024*1024
    private const val MAX_SECONDS=600L
    private val http=OkHttpClient.Builder().connectTimeout(20,TimeUnit.SECONDS).readTimeout(60,TimeUnit.SECONDS).followSslRedirects(false).build()
    private val modelLock=Mutex()
    private fun root(context:Context)=File(context.filesDir,"chat_speech_models")
    private fun validModel(dir:File)=File(dir,"am/final.mdl").isFile&&File(dir,"conf/model.conf").isFile
    fun isInstalled(context:Context,language:ChatSpeechLanguage)=validModel(File(root(context),language.modelName))
    private suspend fun copyBounded(source:InputStream,dest:File,max:Long){
        dest.outputStream().use{out->
            val buffer=ByteArray(32768);var total=0L
            while(true){
                currentCoroutineContext().ensureActive()
                val count=source.read(buffer);if(count<0)break
                total+=count;require(total<=max);out.write(buffer,0,count)
            }
            require(total>0)
        }
    }
    suspend fun install(context:Context,language:ChatSpeechLanguage,onProgress:suspend(String)->Unit):File=withContext(Dispatchers.IO){
        modelLock.withLock{
            val base=root(context).apply{mkdirs()};val target=File(base,language.modelName)
            if(validModel(target))return@withLock target
            if(base.usableSpace<language.minFreeBytes)throw ChatSpeechException("المساحة المتاحة لا تكفي لتنزيل نموذج اللغة.")
            val archive=File.createTempFile("speech_model_",".zip",base)
            val stage=File(base,archive.nameWithoutExtension).apply{mkdirs()}
            try{
                onProgress("تنزيل نموذج اللغة…")
                http.newCall(Request.Builder().url("https://alphacephei.com/vosk/models/"+language.modelName+".zip").build()).execute().use{response->
                    require(response.isSuccessful);val body=response.body?:error("empty model")
                    require(body.contentLength()<=MAX_ARCHIVE)
                    body.byteStream().use{copyBounded(it,archive,MAX_ARCHIVE)}
                }
                onProgress("تثبيت نموذج اللغة…")
                ZipInputStream(archive.inputStream().buffered()).use{zip->
                    var total=0L;var entries=0;val buffer=ByteArray(32768)
                    while(true){
                        currentCoroutineContext().ensureActive()
                        val entry=zip.nextEntry?:break
                        require(++entries<=3000)
                        val dest=File(stage,entry.name).canonicalFile
                        require(dest.path.startsWith(stage.canonicalPath+File.separator))
                        if(entry.isDirectory){require(dest.isDirectory||dest.mkdirs())}
                        else{
                            require(!dest.exists());dest.parentFile?.mkdirs()
                            dest.outputStream().use{out->while(true){currentCoroutineContext().ensureActive();val n=zip.read(buffer);if(n<0)break;total+=n;require(total<=MAX_UNPACKED);out.write(buffer,0,n)}}
                        }
                        zip.closeEntry()
                    }
                }
                val candidate=File(stage,language.modelName);require(validModel(candidate))
                if(target.exists())target.deleteRecursively()
                require(candidate.renameTo(target));target
            }finally{archive.delete();stage.deleteRecursively()}
        }
    }
    private suspend fun privateAudioCopy(context:Context,url:String,mime:String?):File{
        val suffix=when(mime){"audio/mpeg"->".mp3";"audio/wav","audio/x-wav"->".wav";"audio/ogg"->".ogg";"audio/aac"->".aac";else->".m4a"}
        val file=File.createTempFile("nexa_transcription_",suffix,context.cacheDir)
        try{
            val uri=Uri.parse(url)
            when(uri.scheme){
                "https"->http.newCall(Request.Builder().url(url).build()).execute().use{r->
                    require(r.isSuccessful);val body=r.body?:error("empty")
                    require(body.contentLength()<=MAX_AUDIO);body.byteStream().use{copyBounded(it,file,MAX_AUDIO)}
                }
                "file","content"->context.contentResolver.openInputStream(uri)?.use{copyBounded(it,file,MAX_AUDIO)}?:error("missing audio")
                else->error("unsupported source")
            }
            return file
        }catch(e:Exception){file.delete();throw e}
    }
    suspend fun transcribe(context:Context,url:String,mime:String?,modelDir:File):String=withContext(Dispatchers.IO){
        val file=privateAudioCopy(context,url,mime)
        val extractor=MediaExtractor()
        var codec:MediaCodec?=null
        var model:Model?=null
        var recognizer:Recognizer?=null
        try{
            extractor.setDataSource(file.absolutePath)
            val track=(0 until extractor.trackCount).firstOrNull{extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true}?:throw ChatSpeechException("صيغة التسجيل غير مدعومة.")
            extractor.selectTrack(track);val format=extractor.getTrackFormat(track)
            if(format.containsKey(MediaFormat.KEY_DURATION)&&format.getLong(MediaFormat.KEY_DURATION)>MAX_SECONDS*1000000L)throw ChatSpeechException("الحد الأقصى للتحويل عشر دقائق.")
            format.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
            val decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)?:error("mime"));codec=decoder
            decoder.configure(format,null,null,0);decoder.start()
            var rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding=AudioFormat.ENCODING_PCM_16BIT
            val speechModel=Model(modelDir.absolutePath);model=speechModel
            val parts=mutableListOf<String>()
            var inputDone=false;var outputDone=false;var frames=0L;var idle=0
            val info=MediaCodec.BufferInfo()
            fun append(json:String){val value=runCatching{JsonParser.parseString(json).asJsonObject.get("text")?.asString.orEmpty()}.getOrDefault("");if(value.isNotBlank())parts+=value}
            while(!outputDone){
                currentCoroutineContext().ensureActive()
                if(!inputDone){
                    val index=decoder.dequeueInputBuffer(10000)
                    if(index>=0){
                        val buffer=decoder.getInputBuffer(index)?:error("input buffer");buffer.clear()
                        val size=extractor.readSampleData(buffer,0)
                        if(size<0){decoder.queueInputBuffer(index,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true}
                        else{decoder.queueInputBuffer(index,0,size,extractor.sampleTime,0);extractor.advance()}
                    }
                }
                val index=decoder.dequeueOutputBuffer(info,10000)
                if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    val out=decoder.outputFormat
                    rate=out.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoding=if(out.containsKey(MediaFormat.KEY_PCM_ENCODING))out.getInteger(MediaFormat.KEY_PCM_ENCODING)else AudioFormat.ENCODING_PCM_16BIT
                    idle=0
                }else if(index>=0){
                    idle=0
                    try{
                        if(info.size>0&&info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0){
                            require(encoding==AudioFormat.ENCODING_PCM_16BIT&&channels in 1..8&&rate in 8000..192000)
                            val active=recognizer?:Recognizer(speechModel,rate.toFloat()).also{recognizer=it}
                            val buffer=decoder.getOutputBuffer(index)?:error("output buffer")
                            buffer.order(ByteOrder.LITTLE_ENDIAN);buffer.position(info.offset);buffer.limit(info.offset+info.size)
                            val samples=ShortArray(buffer.remaining()/2);buffer.asShortBuffer().get(samples)
                            val mono=downmixChatPcm(samples,channels);frames+=mono.size
                            if(frames>rate*MAX_SECONDS)throw ChatSpeechException("الحد الأقصى للتحويل عشر دقائق.")
                            if(mono.isNotEmpty()&&active.acceptWaveForm(mono,mono.size))append(active.result)
                        }
                        outputDone=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0
                    }finally{decoder.releaseOutputBuffer(index,false)}
                }else if(++idle>3000)throw ChatSpeechException("تعذر فك ترميز التسجيل.")
            }
            recognizer?.let{append(it.finalResult)}
            parts.joinToString(" ")
        }finally{
            runCatching{recognizer?.close()};runCatching{model?.close()};runCatching{codec?.stop()};runCatching{codec?.release()};runCatching{extractor.release()};file.delete()
        }
    }
}
internal fun downmixChatPcm(samples:ShortArray,channels:Int):ShortArray{
    require(channels in 1..8)
    if(channels==1)return samples
    return ShortArray(samples.size/channels){frame->
        var sum=0;for(channel in 0 until channels)sum+=samples[frame*channels+channel].toInt()
        (sum/channels).toShort()
    }
}
