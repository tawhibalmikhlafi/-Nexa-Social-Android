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
import java.util.Locale

data class OfflineCacheStats(val fileCount: Int, val totalBytes: Long)

internal fun isCacheEntryFresh(lastModifiedMs: Long, nowMs: Long, maxAgeMs: Long): Boolean =
    lastModifiedMs > 0L && nowMs >= lastModifiedMs && (nowMs - lastModifiedMs) <= maxAgeMs

fun formatByteSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B"
        safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
        safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
    }
}

/** Account-scoped, bounded read snapshots. Never used as a source of writes to the server. */
class OfflineReadCache(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.noBackupFilesDir, "offline_read").apply { mkdirs() }
    private val gson = Gson()
    private val lock = Any()
    private val maxAge = 24L * 60 * 60 * 1000
    private val maxFiles = 240
    private val maxTotalBytes = 24L * 1024 * 1024
    private val mediaQueue = Channel<Pair<String, String>>(capacity = 160)
    // Access-ordered LRU cache so frequently viewed media URLs stay deduplicated longer.
    private val recentMedia = LinkedHashMap<String, Long>(16, 0.75f, true)
    private val pendingMedia = HashSet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            for ((uid, url) in mediaQueue) {
                val key = "$uid:$url"
                try {
                    val result = app.imageLoader.execute(
                        ImageRequest.Builder(app)
                            .data(url)
                            .size(1600, 1600)
                            .memoryCachePolicy(CachePolicy.DISABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                    )
                    if (result is SuccessResult) {
                        synchronized(lock) {
                            recentMedia[key] = System.currentTimeMillis()
                            while (recentMedia.size > 500) {
                                val eldest = recentMedia.entries.firstOrNull()?.key ?: break
                                recentMedia.remove(eldest)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                } finally {
                    synchronized(lock) { pendingMedia.remove(key) }
                }
            }
        }
    }

    private fun fileHash(uid: String, key: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$uid:$key".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun file(uid: String, key: String): File = File(dir, "${fileHash(uid, key)}.json")

    suspend fun <T> read(uid: String, key: String, clazz: Class<T>): List<T>? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val target = file(uid, key)
            if (!target.exists()) return@synchronized null
            if (!isCacheEntryFresh(target.lastModified(), System.currentTimeMillis(), maxAge)) {
                runCatching { AtomicFile(target).delete() }
                return@synchronized null
            }
            runCatching {
                val type = TypeToken.getParameterized(List::class.java, clazz).type
                gson.fromJson<List<T>>(AtomicFile(target).readFully().toString(Charsets.UTF_8), type)
            }.getOrElse {
                // Remove corrupt cache entry so future reads don't keep failing.
                runCatching { AtomicFile(target).delete() }
                null
            }
        }
    }

    suspend fun <T> put(uid: String, key: String, rows: List<T>) = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext
        synchronized(lock) {
            val target = file(uid, key)
            runCatching {
                val bytes = gson.toJson(rows).toByteArray(Charsets.UTF_8)
                if (bytes.size > 2 * 1024 * 1024) return@runCatching
                val atomic = AtomicFile(target)
                val stream = atomic.startWrite()
                try {
                    stream.write(bytes)
                    atomic.finishWrite(stream)
                } catch (e: Exception) {
                    atomic.failWrite(stream)
                    throw e
                }
                pruneLocked(System.currentTimeMillis())
            }
        }
        Unit
    }

    suspend fun remove(uid: String, key: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val target = file(uid, key)
            if (target.exists()) runCatching { AtomicFile(target).delete() }
        }
        Unit
    }

    suspend fun pruneExpired(): Int = withContext(Dispatchers.IO) {
        synchronized(lock) { pruneLocked(System.currentTimeMillis()) }
    }

    suspend fun stats(): OfflineCacheStats = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val files = dir.listFiles()?.filter { it.name.endsWith(".json") }.orEmpty()
            OfflineCacheStats(
                fileCount = files.size,
                totalBytes = files.sumOf { it.length() }
            )
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            dir.listFiles()?.forEach { runCatching { AtomicFile(it).delete() } }
            recentMedia.clear()
        }
        Unit
    }

    private fun pruneLocked(nowMs: Long): Int {
        var deleted = 0
        var total = 0L
        val entries = dir.listFiles()
            ?.filter { it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        entries.forEachIndexed { index, f ->
            val expired = !isCacheEntryFresh(f.lastModified(), nowMs, maxAge)
            if (expired || index >= maxFiles || total + f.length() > maxTotalBytes) {
                if (runCatching { AtomicFile(f).delete(); true }.getOrDefault(false)) deleted++
            } else {
                total += f.length()
            }
        }
        return deleted
    }

    fun hasNetwork(): Boolean = runCatching {
        app.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null
    }.getOrDefault(true)

    fun prefetch(uid: String, urls: Iterable<String?>) {
        if (!hasNetwork()) return
        val now = System.currentTimeMillis()
        urls.filterNotNull()
            .filter { it.startsWith("https://") || it.startsWith("http://") }
            .distinct()
            .take(100)
            .forEach { url ->
                val key = "$uid:$url"
                synchronized(lock) {
                    if (now - (recentMedia[key] ?: 0L) < 30 * 60 * 1000L || !pendingMedia.add(key)) {
                        return@synchronized
                    }
                    if (mediaQueue.trySend(uid to url).isFailure) pendingMedia.remove(key)
                }
            }
    }
}
