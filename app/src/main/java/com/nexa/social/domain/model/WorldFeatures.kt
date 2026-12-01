package com.nexa.social.domain.model

data class WorldComment(
    val id: String,
    val postId: String,
    val parentId: String?,
    val author: UserSummary,
    val body: String,
    val createdAt: Long,
    val mine: Boolean
)

data class WorldJoinRequest(
    val id: String,
    val worldId: String,
    val userId: String,
    val status: String,
    val createdAt: Long,
    val displayName: String = userId.take(8)
)

data class WorldInvitation(
    val id: String,
    val worldId: String,
    val worldName: String,
    val status: String,
    val createdAt: Long
)

data class WorldReport(
    val id: String,
    val worldId: String,
    val postId: String?,
    val reporterId: String,
    val reason: String,
    val createdAt: Long
)
