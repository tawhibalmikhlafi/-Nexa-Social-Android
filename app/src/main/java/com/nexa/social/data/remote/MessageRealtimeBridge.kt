package com.nexa.social.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * A change notification channel, not a data source. All message bodies are fetched through
 * RLS-protected PostgREST requests. Polling stays active if Realtime cannot connect.
 */
internal class MessageRealtimeBridge(
    private val config: SupabaseConfig,
    private val tokenProvider: () -> String?,
    private val onChange: () -> Unit
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val refs = AtomicLong(0L)
    @Volatile private var socket: WebSocket? = null
    @Volatile private var connecting = false
    @Volatile private var connected = false
    @Volatile private var lastToken: String? = null
    private var lastHeartbeat = 0L

    @Synchronized fun tick() {
        if (!connected) {
            if (!connecting) connect()
            return
        }
        val now = System.currentTimeMillis()
        val ws = socket ?: return
        if (now - lastHeartbeat >= 15_000L) {
            ws.send(envelope("phoenix", "heartbeat", JsonObject()))
            lastHeartbeat = now
        }
        val refreshed = tokenProvider()
        if (!refreshed.isNullOrBlank() && refreshed != lastToken) {
            lastToken = refreshed
            ws.send(envelope("realtime:nexa-messages", "access_token", JsonObject().apply {
                addProperty("access_token", refreshed)
            }))
        }
    }

    @Synchronized private fun connect() {
        val token = tokenProvider() ?: return
        if (!config.configured) return
        connecting = true
        lastToken = token
        val base = config.normalizedUrl.replaceFirst("https://", "wss://")
        val url = "$base/realtime/v1/websocket?apikey=${URLEncoder.encode(config.anonKey, "UTF-8")}&vsn=1.0.0"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("apikey", config.anonKey)
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val changes = JsonArray()
                listOf("messages", "conversations", "message_reactions", "message_stars", "message_deletions")
                    .forEach { table ->
                        changes.add(JsonObject().apply {
                            addProperty("event", "*")
                            addProperty("schema", "public")
                            addProperty("table", table)
                        })
                    }
                val payload = JsonObject().apply {
                    add("config", JsonObject().apply {
                        addProperty("private", false)
                        add("broadcast", JsonObject().apply { addProperty("ack", false) })
                        add("presence", JsonObject().apply { addProperty("enabled", false) })
                        add("postgres_changes", changes)
                    })
                    addProperty("access_token", token)
                }
                webSocket.send(envelope("realtime:nexa-messages", "phx_join", payload))
                connected = true
                connecting = false
                onChange()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: return
                when (event.get("event")?.asString) {
                    "postgres_changes" -> onChange()
                    "phx_reply" -> {
                        val status = runCatching { event.getAsJsonObject("payload").get("status").asString }.getOrNull()
                        if (status == "error") {
                            connected = false
                            connecting = false
                            webSocket.close(1000, "Subscription rejected")
                        }
                    }
                    "phx_error", "phx_close" -> {
                        connected = false
                        connecting = false
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                connecting = false
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                connecting = false
            }
        })
        lastHeartbeat = System.currentTimeMillis()
    }

    suspend fun close() = closeRealtimeTransport(::closeBlocking)

    @Synchronized private fun closeBlocking() {
        connecting = false
        connected = false
        socket?.close(1000, "Chat closed")
        socket = null
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun envelope(topic: String, event: String, payload: JsonObject): String =
        JsonObject().apply {
            addProperty("topic", topic)
            addProperty("event", event)
            add("payload", payload)
            addProperty("ref", refs.incrementAndGet().toString())
        }.toString()
}
