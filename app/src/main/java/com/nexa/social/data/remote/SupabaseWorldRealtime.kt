package com.nexa.social.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nexa.social.core.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Supabase Realtime v1 Phoenix protocol. Events only invalidate cached data;
 * every actual record is fetched again through authenticated REST and RLS.
 */
class SupabaseWorldRealtime(
    private val config: SupabaseConfig,
    private val accessToken: suspend () -> String?
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    fun changes(): Flow<String> = callbackFlow {
        val jwt = accessToken()
        if (jwt == null || !config.configured) {
            close()
            return@callbackFlow
        }
        val topic = "realtime:nexa-worlds"
        val url = config.normalizedUrl.replaceFirst("https://", "wss://") +
            "/realtime/v1/websocket?apikey=" + config.anonKey + "&vsn=1.0.0"
        val tables = listOf("nexa_worlds", "nexa_world_members", "nexa_world_posts", "nexa_world_post_reactions")
        fun message(event: String, topicName: String, ref: String, payload: JsonObject): String =
            JsonObject().apply {
                addProperty("topic", topicName)
                addProperty("event", event)
                addProperty("ref", ref)
                addProperty("join_ref", if (topicName == "phoenix") null else "1")
                add("payload", payload)
            }.toString()
        val socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val filters = JsonArray().apply {
                    tables.forEach { table ->
                        add(JsonObject().apply {
                            addProperty("event", "*")
                            addProperty("schema", "public")
                            addProperty("table", table)
                        })
                    }
                }
                val configObject = JsonObject().apply {
                    add("postgres_changes", filters)
                    addProperty("private", false)
                }
                val payload = JsonObject().apply {
                    add("config", configObject)
                    addProperty("access_token", jwt)
                }
                webSocket.send(message("phx_join", topic, "1", payload))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = runCatching {
                    JsonParser.parseString(text).asJsonObject.get("event").asString
                }.getOrNull()
                if (event == "postgres_changes") {
                    val table = runCatching {
                        JsonParser.parseString(text).asJsonObject
                            .getAsJsonObject("payload").getAsJsonObject("data")
                            .get("table").asString
                    }.getOrNull()
                    if (table in tables) trySend(table!!)
                } else if (event == "phx_error" || event == "phx_close") {
                    close(IllegalStateException("Realtime channel closed"))
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                close(t)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close()
            }
        })
        val heartbeat = launch(Dispatchers.IO) {
            var counter = 2L
            while (true) {
                delay(20_000)
                socket.send(message("heartbeat", "phoenix", (counter++).toString(), JsonObject()))
            }
        }
        awaitClose {
            heartbeat.cancel()
            socket.close(1000, "screen closed")
        }
    }.retryWhen { _, attempt ->
        delay((1000L * (1L shl attempt.coerceAtMost(4).toInt())).coerceAtMost(15_000L))
        true
    }
}
