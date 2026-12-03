package com.nexa.social.feature.messages

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Local, account-scoped drafts. No cleartext message bodies in SharedPreferences. */
internal class ChatLocalPreferences(context:Context) {
    private val prefs=context.applicationContext.getSharedPreferences("nexa_chat_local",Context.MODE_PRIVATE)
    private fun key():SecretKey = synchronized(lock) {
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey("nexa_chat_draft_v1",null) as? SecretKey)?:KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder("nexa_chat_draft_v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun id(user:String,conversation:String)="draft:"+user+":"+conversation
    suspend fun read(user:String,conversation:String):String = withContext(Dispatchers.IO){
        runCatching{
            val name=id(user,conversation)
            val parts=prefs.getString(name,null)?.split(':',limit=2)?:return@runCatching ""
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)))
            cipher.updateAAD(name.toByteArray())
            String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),Charsets.UTF_8)
        }.getOrDefault("")
    }
    suspend fun write(user:String,conversation:String,value:String)=withContext(Dispatchers.IO){
        runCatching{
            val name=id(user,conversation)
            if(value.isBlank()){prefs.edit().remove(name).apply();return@runCatching}
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(name.toByteArray())
            val bytes=cipher.doFinal(value.take(8000).toByteArray(Charsets.UTF_8))
            prefs.edit().putString(name,Base64.encodeToString(cipher.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(bytes,Base64.NO_WRAP)).apply()
        };Unit
    }
    fun shareActivity(user:String,conversation:String):Boolean=prefs.getBoolean("activity:"+user+":"+conversation,true)
    fun setShareActivity(user:String,conversation:String,value:Boolean){prefs.edit().putBoolean("activity:"+user+":"+conversation,value).apply()}
    fun theme(user:String,conversation:String):String=prefs.getString("theme:"+user+":"+conversation,"BLUE")?:"BLUE"
    fun setTheme(user:String,conversation:String,value:String){if(value in setOf("BLUE","VIOLET","TEAL"))prefs.edit().putString("theme:"+user+":"+conversation,value).apply()}
    fun isLocked(user:String,conversation:String):Boolean=prefs.getBoolean("lock:"+user+":"+conversation,false)
    fun setLocked(user:String,conversation:String,value:Boolean){prefs.edit().putBoolean("lock:"+user+":"+conversation,value).apply()}
    fun pinned(user:String,conversation:String):String?=prefs.getString("pin:"+user+":"+conversation,null)
    fun setPinned(user:String,conversation:String,value:String?){prefs.edit().putString("pin:"+user+":"+conversation,value).apply()}
    companion object{private val lock=Any()}
}
