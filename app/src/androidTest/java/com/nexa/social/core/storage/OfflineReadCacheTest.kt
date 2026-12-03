package com.nexa.social.core.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OfflineReadCacheTest {
    @Test fun downloadedRowsSurviveReopenAndRemainAccountScoped() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val account = UUID.randomUUID().toString()
        val other = UUID.randomUUID().toString()
        val cache = OfflineReadCache(context)
        cache.put(account, "feed", listOf("post one", "post two"))
        val reopened = OfflineReadCache(context)
        assertEquals(listOf("post one", "post two"), reopened.read(account, "feed", String::class.java))
        assertNull(reopened.read(other, "feed", String::class.java))
        reopened.put(account, "feed", emptyList<String>())
        assertEquals(emptyList<String>(), cache.read(account, "feed", String::class.java))
    }
}
