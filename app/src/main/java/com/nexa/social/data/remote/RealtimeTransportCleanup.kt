package com.nexa.social.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Closing a TLS connection can write to a socket, even during cancellation. */
internal suspend fun closeRealtimeTransport(closeBlocking: () -> Unit) {
    withContext(NonCancellable + Dispatchers.IO) {
        closeBlocking()
    }
}
