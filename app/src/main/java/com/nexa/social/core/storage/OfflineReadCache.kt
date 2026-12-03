package com.nexa.social.core.storage

import android.content.Context
import android.net.ConnectivityManager
import android.util.AtomicFile
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.File
import java.security.MessageDigest

/** Account-scoped, bounded read snapshots. Never used as a source of writes to the server. */
class OfflineReadCache(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.noBackupFilesDir, "offline_read").apply { mkdirs() }
    private val gson = Gson()
    private val lock = Any()
    private val maxAge = 24L * 60 * 60 * 1000
    private val mediaQueue = Channel<Pair<String,String>>(capacity = 160)
    private val recentMedia = LinkedHashMap<String, Long>()
    private val pendingMedia = HashSet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            for ((uid,url) in mediaQueue) {
                val key = "$uid:$url"
                try {
                    val result = app.imageLoader.execute(ImageRequest.Builder(app).data(url)
                        .size(1600,1600).memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.ENABLED).build())
                    if (result is SuccessResult) synchronized(lock) {
                        recentMedia[key] = System.currentTimeMillis()
                        while (recentMedia.size > 500) recentMedia.remove(recentMedia.keys.first())
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { }
                finally { synchronized(lock) { pendingMedia.remove(key) } }
            }
        }
    }

    private fun file(uid:String,key:String):File {
        val hash=MessageDigest.getInstance("SHA-256").digest("$uid:$key".toByteArray()).joinToString(""){"%02x".format(it)}
        return File(dir,"$hash.json")
    }

    suspend fun <T> read(uid:String,key:String,clazz:Class<T>):List<T>?=withContext(Dispatchers.IO) {
        synchronized(lock) {
            val target=file(uid,key)
            if(!target.exists() || System.currentTimeMillis()-target.lastModified()>maxAge) return@synchronized null
            runCatching {
                val type=TypeToken.getParameterized(List::class.java,clazz).type
                gson.fromJson<List<T>>(AtomicFile(target).readFully().toString(Charsets.UTF_8),type)
            }.getOrNull()
        }
    }

    suspend fun <T> put(uid:String,key:String,rows:List<T>)=withContext(Dispatchers.IO) {
        if(uid.isBlank())return@withContext
        synchronized(lock) {
            val target=file(uid,key)
            runCatching {
                val bytes=gson.toJson(rows).toByteArray(Charsets.UTF_8)
                if(bytes.size>2*1024*1024)return@runCatching
                val atomic=AtomicFile(target)
                val stream=atomic.startWrite()
                try { stream.write(bytes);atomic.finishWrite(stream) }
                catch(e:Exception){atomic.failWrite(stream);throw e}
                var total=0L
                dir.listFiles()?.filter{it.name.endsWith(".json")}?.sortedByDescending{it.lastModified()}?.forEachIndexed{i,f->
                    total+=f.length()
                    if(i>=240 || total>24L*1024*1024 || System.currentTimeMillis()-f.lastModified()>maxAge) AtomicFile(f).delete()
                }
            }
        }
        Unit
    }

    fun hasNetwork():Boolean = runCatching {
        app.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
    }.getOrDefault(true)

    fun prefetch(uid:String,urls:Iterable<String?>) {
        if(!hasNetwork())return
        urls.filterNotNull().filter{it.startsWith("https://") || it.startsWith("http://")}.distinct().take(100).forEach{url->
            val key="$uid:$url"
            synchronized(lock) {
                if(System.currentTimeMillis()-(recentMedia[key]?:0L)<30*60*1000L || !pendingMedia.add(key))return@synchronized
                if(mediaQueue.trySend(uid to url).isFailure)pendingMedia.remove(key)
            }
        }
    }
}
