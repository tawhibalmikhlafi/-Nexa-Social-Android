package com.nexa.social.feature.admin

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class OwnerMetricsSnapshot(val capturedAt:Long,val stats:JsonObject)
private const val TTL_MS=30*60*1000L
private val allowedMetrics=setOf("users_total","users_today","posts_total","reports_open","suspended_users","banned_users","clips_total","stories_total","groups_total","worlds_total","pulse_total","support_total","world_reports_total","active_7d")
internal fun sanitizeOwnerMetrics(input:JsonObject):JsonObject=JsonObject().apply{
    allowedMetrics.forEach{key->
        val value=runCatching{input.get(key)?.takeIf{it.isJsonPrimitive&&it.asJsonPrimitive.isNumber}?.asLong}.getOrNull()
        if(value!=null&&value>=0)addProperty(key,value)
    }
}
internal fun ownerSnapshotFresh(capturedAt:Long,now:Long):Boolean=capturedAt>0&&now>=capturedAt&&now-capturedAt<=TTL_MS

/** Only aggregate counts, never users, report bodies, tickets or credentials. */
internal class OwnerMetricsCache(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("owner_metrics_snapshot",Context.MODE_PRIVATE)
    private val alias="nexa_owner_metrics_v1"
    private fun key():SecretKey{
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    suspend fun save(uid:String,stats:JsonObject)=withContext(Dispatchers.IO){
        runCatching{
            val safe=sanitizeOwnerMetrics(stats)
            if(safe.entrySet().isEmpty())return@runCatching
            val envelope=JsonObject().apply{addProperty("uid",uid);addProperty("captured_at",System.currentTimeMillis());add("metrics",safe)}
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())}
            val bytes=cipher.doFinal(envelope.toString().toByteArray(StandardCharsets.UTF_8))
            val payload=Base64.encodeToString(cipher.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(bytes,Base64.NO_WRAP)
            prefs.edit().putString("snapshot",payload).apply()
        }
        Unit
    }
    suspend fun read(uid:String):OwnerMetricsSnapshot?=withContext(Dispatchers.IO){
        runCatching{
            val payload=prefs.getString("snapshot",null)?.split(':',limit=2)?:return@runCatching null
            if(payload.size!=2)return@runCatching null
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(payload[0],Base64.NO_WRAP)))}
            val clear=String(cipher.doFinal(Base64.decode(payload[1],Base64.NO_WRAP)),StandardCharsets.UTF_8)
            val json=JsonParser.parseString(clear).asJsonObject
            val timestamp=json.get("captured_at").asLong
            if(json.get("uid").asString!=uid||!ownerSnapshotFresh(timestamp,System.currentTimeMillis()))return@runCatching null
            OwnerMetricsSnapshot(timestamp,sanitizeOwnerMetrics(json.getAsJsonObject("metrics")))
        }.getOrNull()
    }
    suspend fun clear()=withContext(Dispatchers.IO){prefs.edit().remove("snapshot").apply();Unit}
}
