package com.nexa.social.domain.model

/** An unlisted world is accessible through its link but excluded from public discovery. */
fun Community.isDiscoverableForViewer(): Boolean =
    privacy == WorldPrivacy.PUBLIC_LISTED || createdByMe || isJoinedLocally

fun isNewWorld(createdAt: Long, now: Long = System.currentTimeMillis()): Boolean {
    if (createdAt <= 0L || createdAt > now) return false
    return now - createdAt <= 7L * 24L * 60L * 60L * 1000L
}
