package com.nexa.social.core.storage

import android.content.Context
import android.util.AtomicFile
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Crash-safe, synchronized file-based JSON persistence for structured local data.
 *
 * Each domain (posts, communities, messages, notifications, local accounts) uses its own file,
 * so no single monolithic blob is produced and any store can be replaced by a network source later.
 * Writes use Android's [AtomicFile] with per-file locking to prevent partial writes or data loss
 * during concurrent updates or process crashes.
 * All calls are expected to run on a background dispatcher.
 */
class JsonFileStore(context: Context) {

    private val directory: File = File(context.filesDir, "nexa_data").apply { mkdirs() }
    private val gson: Gson = GsonBuilder().disableHtmlEscaping().create()
    private val fileLocks = ConcurrentHashMap<String, Any>()

    private fun lockFor(fileName: String): Any = fileLocks.computeIfAbsent(fileName) { Any() }

    private fun file(name: String): File = File(directory, name)

    inline fun <reified T> readList(fileName: String): List<T> {
        val type = TypeToken.getParameterized(List::class.java, T::class.java).type
        return read(fileName, type) ?: emptyList()
    }

    inline fun <reified T> writeList(fileName: String, value: List<T>) {
        val type = TypeToken.getParameterized(List::class.java, T::class.java).type
        write(fileName, value, type)
    }

    fun <T> read(fileName: String, type: java.lang.reflect.Type): T? {
        synchronized(lockFor(fileName)) {
            val target = file(fileName)
            val atomic = AtomicFile(target)
            if (!target.exists() && !File(directory, "$fileName.bak").exists()) return null
            return runCatching {
                val json = atomic.readFully().toString(Charsets.UTF_8)
                gson.fromJson<T>(json, type)
            }.getOrNull()
        }
    }

    fun write(fileName: String, value: Any, type: java.lang.reflect.Type) {
        val bytes = gson.toJson(value, type).toByteArray(Charsets.UTF_8)
        synchronized(lockFor(fileName)) {
            val atomic = AtomicFile(file(fileName))
            val stream = atomic.startWrite()
            try {
                stream.write(bytes)
                atomic.finishWrite(stream)
            } catch (error: Exception) {
                atomic.failWrite(stream)
                throw error
            }
        }
    }

    fun delete(fileName: String) {
        synchronized(lockFor(fileName)) {
            AtomicFile(file(fileName)).delete()
        }
    }

    fun exists(fileName: String): Boolean = synchronized(lockFor(fileName)) {
        file(fileName).exists() || File(directory, "$fileName.bak").exists()
    }
}
