package com.nexa.social.data.remote

import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RealtimeTransportCleanupTest {
    @Test
    fun closeRunsOffTheCollectingThread() = runBlocking {
        val caller = Thread.currentThread()
        val cleanupThread = AtomicReference<Thread>()
        closeRealtimeTransport { cleanupThread.set(Thread.currentThread()) }

        assertTrue(cleanupThread.get() != null)
        assertNotSame(caller, cleanupThread.get())
    }

    @Test
    fun cancellingTheCollectorStillClosesTransportOffItsThread() = runBlocking {
        val caller = Thread.currentThread()
        val cleanupThread = AtomicReference<Thread>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                closeRealtimeTransport { cleanupThread.set(Thread.currentThread()) }
            }
        }

        collector.cancelAndJoin()

        assertTrue(collector.isCancelled)
        assertTrue(cleanupThread.get() != null)
        assertNotSame(caller, cleanupThread.get())
    }
}
