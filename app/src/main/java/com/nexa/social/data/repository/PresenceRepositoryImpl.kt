package com.nexa.social.data.repository

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.storage.PreferenceStorage
import com.nexa.social.core.supabase.AccessTokenProvider
import com.nexa.social.core.supabase.CurrentUidProvider
import com.nexa.social.core.supabase.SupabaseHttp
import com.nexa.social.core.supabase.boolean
import com.nexa.social.core.supabase.string
import com.nexa.social.domain.repository.PresenceRepository
import com.nexa.social.domain.repository.ChatPresence
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PresenceRepositoryImpl(
    private val http: SupabaseHttp?,
    private val accessToken: AccessTokenProvider,
    private val currentUid: CurrentUidProvider,
    private val prefs: PreferenceStorage,
) : PresenceRepository {

    private val heartbeatScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    @Volatile private var foreground=false
    private val heartbeatLock=Mutex()
    private var lastToken:String?=null

    override suspend fun pingNow() = withContext(Dispatchers.IO) {
        heartbeatLock.withLock {
        if(!foreground)return@withLock
        val client = http ?: return@withLock
        val settings = prefs.privacySettings.first()
        if (!settings.showActivityStatus) return@withLock
        val token = accessToken.token() ?: return@withLock
        val request = client.authenticatedRequest("${client.config.restUrl}/rpc/ping_presence", token)
            .post(client.emptyJsonBody)
            .build()
        client.execute(request)
        lastToken=token
        Unit
        }
    }

    override fun startHeartbeat() {
        foreground=true
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = heartbeatScope.launch {
            runCatching { pingNow() }
            while (isActive) {
                delay(30_000L)
                runCatching { pingNow() }
            }
        }
    }

    override fun stopHeartbeat() {
        foreground=false
        heartbeatJob?.cancel()
        heartbeatJob = null
        heartbeatScope.launch { heartbeatLock.withLock {
            if(foreground)return@withLock
            val token=lastToken?:return@withLock
            lastToken=null
            val client=http?:return@withLock
            runCatching{client.execute(client.authenticatedRequest("${client.config.restUrl}/rpc/nexa_presence_leave",token).post(client.emptyJsonBody).build())}
        }}
    }

    override fun observeLastSeen(userId:String):Flow<ChatPresence> = flow {
        while(true){
            val viewer=currentUid.uid()
            val state=withContext(Dispatchers.IO){
                val client=http?:return@withContext ChatPresence()
                val token=accessToken.token()?:return@withContext ChatPresence()
                val body=JsonObject().apply{addProperty("p_peer",userId)}
                val response=client.execute(client.authenticatedRequest("${client.config.restUrl}/rpc/nexa_chat_last_seen",token).post(client.jsonBody(body)).build()).getOrNull()
                if(response?.successful!=true)return@withContext ChatPresence()
                runCatching{val row=JsonParser.parseString(response.body).asJsonObject;ChatPresence(row.boolean("online")==true,row.string("last_seen")?.let{java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli()})}.getOrDefault(ChatPresence())
            }
            emit(if(viewer!=null&&viewer==currentUid.uid())state else ChatPresence())
            delay(10000)
        }
    }.catch{emit(ChatPresence())}

    override suspend fun isOnline(userId: String): Boolean = withContext(Dispatchers.IO) {
        val client = http ?: return@withContext false
        val token = accessToken.token() ?: return@withContext false
        val body = JsonObject().apply { addProperty("target_uid", userId) }
        val request = client.authenticatedRequest("${client.config.restUrl}/rpc/is_user_online", token)
            .post(client.jsonBody(body))
            .build()
        val response = client.execute(request).getOrNull() ?: return@withContext false
        if (!response.successful) return@withContext false
        response.body.trim().equals("true", ignoreCase = true)
    }

    override fun observeOnline(userId: String): Flow<Boolean> = flow {
        emit(isOnline(userId))
        while (true) {
            delay(25_000L)
            emit(isOnline(userId))
        }
    }.catch {
        // Transient failures keep the last emitted value.
    }

    override suspend fun areOnline(userIds: List<String>): Map<String, Boolean> =
        withContext(Dispatchers.IO) {
            if (userIds.isEmpty()) return@withContext emptyMap()
            val client = http ?: return@withContext emptyMap()
            val token = accessToken.token() ?: return@withContext emptyMap()
            val arr = JsonArray().apply { userIds.forEach { add(it) } }
            val body = JsonObject().apply { add("target_uids", arr) }
            val request = client.authenticatedRequest("${client.config.restUrl}/rpc/users_online", token)
                .post(client.jsonBody(body))
                .build()
            val response = client.execute(request).getOrNull() ?: return@withContext emptyMap()
            if (!response.successful) return@withContext emptyMap()
            runCatching {
                JsonParser.parseString(response.body).asJsonArray.associate { element ->
                    val row = element.asJsonObject
                    row.string("user_id").orEmpty() to (row.boolean("is_online") ?: false)
                }
            }.getOrDefault(emptyMap())
        }
}
