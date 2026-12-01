package com.nexa.social.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipFeedPagingTest {
    @Test fun firstPageUsesStableDescendingSortAndSmallBatch() {
        val path = ClipFeedPaging.query()
        assertTrue(path.contains("order=created_at.desc,id.desc"))
        assertTrue(path.contains("limit=24"))
        assertFalse(path.contains("&or="))
    }

    @Test fun nextPageFiltersByTimestampAndIdWithoutDuplicates() {
        val path = ClipFeedPaging.query(ClipFeedCursor("2026-12-01T17:52:03+00:00", "abc-123"))
        assertTrue(path.contains("created_at.lt."))
        assertTrue(path.contains("created_at.eq."))
        assertTrue(path.contains("id.lt.abc-123"))
        assertTrue(path.contains("%2B00%3A00"))
        assertFalse(path.contains("limit=100"))
    }
}
