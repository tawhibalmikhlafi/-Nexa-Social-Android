package com.nexa.social.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class PublishingDay(val date: LocalDate, val posts: Int, val engagement: Int)

internal fun recentPublishingActivity(
    posts: List<Post>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone)
): List<PublishingDay> {
    val byDay = posts.groupBy { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
    return (6L downTo 0L).map { offset ->
        val date = today.minusDays(offset)
        val dayPosts = byDay[date].orEmpty()
        PublishingDay(date, dayPosts.size, dayPosts.sumOf { it.likeCount + it.commentCount + it.shareCount })
    }
}
