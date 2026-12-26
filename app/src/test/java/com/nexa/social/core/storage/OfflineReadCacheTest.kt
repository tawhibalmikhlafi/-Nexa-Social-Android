package com.nexa.social.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineReadCacheTest {
    @Test
    fun cacheFreshnessHandlesBoundariesAndClockSkew() {
        val maxAge = 60_000L
        assertTrue(isCacheEntryFresh(lastModifiedMs = 1_000L, nowMs = 1_000L, maxAgeMs = maxAge))
        assertTrue(isCacheEntryFresh(lastModifiedMs = 1_000L, nowMs = 61_000L, maxAgeMs = maxAge))
        assertFalse(isCacheEntryFresh(lastModifiedMs = 1_000L, nowMs = 61_001L, maxAgeMs = maxAge))
        assertFalse(isCacheEntryFresh(lastModifiedMs = 0L, nowMs = 10_000L, maxAgeMs = maxAge))
        assertFalse(isCacheEntryFresh(lastModifiedMs = 5_000L, nowMs = 4_999L, maxAgeMs = maxAge))
    }

    @Test
    fun formatByteSizeFormatsReadableUnits() {
        assertEquals("0 B", formatByteSize(-10L))
        assertEquals("512 B", formatByteSize(512L))
        assertEquals("1.0 KB", formatByteSize(1024L))
        assertEquals("1.5 MB", formatByteSize(1024L * 1536L))
        assertEquals("2.00 GB", formatByteSize(2L * 1024L * 1024L * 1024L))
    }
}
