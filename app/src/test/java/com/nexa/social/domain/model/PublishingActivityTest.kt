package com.nexa.social.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class PublishingActivityTest {
    @Test
    fun `bins the last seven local dates with real totals and zeros for empty days`() {
        val zone = ZoneId.of("Asia/Riyadh")
        val today = LocalDate.of(2026, 12, 2)
        val days = recentPublishingActivity(
            listOf(
                post("today", "2026-12-01T21:00:00Z"),
                post("yesterday", "2026-12-01T20:59:59Z"),
                post("first-day", "2026-11-25T21:00:00Z"),
                post("outside", "2026-11-25T20:59:59Z")
            ),
            zone,
            today
        )

        assertEquals((6L downTo 0L).map(today::minusDays), days.map { it.date })
        assertEquals(listOf(1, 0, 0, 0, 0, 1, 1), days.map { it.posts })
        assertEquals(listOf(6, 0, 0, 0, 0, 6, 6), days.map { it.engagement })
    }

    private fun post(id: String, timestamp: String) = Post(
        id = id,
        author = UserSummary("creator", "creator", "Creator", null, AccountOrigin.REMOTE_ACCOUNT),
        text = "Post",
        imageUri = null,
        audience = Audience.PUBLIC_LOCAL,
        createdAt = Instant.parse(timestamp).toEpochMilli(),
        likeCount = 3,
        commentCount = 2,
        shareCount = 1,
        likedByMe = false,
        savedByMe = false,
        communityId = null,
        isLocal = false
    )
}
