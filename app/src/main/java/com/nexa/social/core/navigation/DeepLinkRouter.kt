package com.nexa.social.core.navigation

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-app destinations reachable from a shared Nexa link. */
data class DeepLinkTarget(
    val kind: Kind,
    val id: String
) {
    enum class Kind { POST, USER, CLIP, GROUP, GROUP_POST }
}

/**
 * Parses `nexasocial://post/{id}` and `nexasocial://user/{id}` links. Only these two hosts are
 * accepted; auth callbacks are handled separately by [com.nexa.social.core.auth.AuthLinkParser].
 */
object DeepLinkRouter {

    private val _target = MutableStateFlow<DeepLinkTarget?>(null)
    val target: StateFlow<DeepLinkTarget?> = _target.asStateFlow()

    fun handle(uri: Uri?): Boolean {
        if (uri == null || uri.scheme != "nexasocial") return false
        val kind = when (uri.host?.lowercase()) {
            "post" -> DeepLinkTarget.Kind.POST
            "user" -> DeepLinkTarget.Kind.USER
            "clip" -> DeepLinkTarget.Kind.CLIP
            "group" -> DeepLinkTarget.Kind.GROUP
            "group-post" -> DeepLinkTarget.Kind.GROUP_POST
            else -> return false
        }
        val segments = uri.pathSegments.filter { it.isNotBlank() }
        if (segments.isEmpty()) return false
        if (kind == DeepLinkTarget.Kind.GROUP_POST && segments.size < 2) return false
        val id = if (kind == DeepLinkTarget.Kind.GROUP_POST)
            segments.take(2).joinToString("/")
        else segments.first()
        _target.value = DeepLinkTarget(kind, id)
        return true
    }

    fun consume() {
        _target.value = null
    }

    fun postLink(postId: String): String = "nexasocial://post/$postId"

    fun userLink(userId: String): String = "nexasocial://user/$userId"

    fun clipLink(clipId: String): String = "nexasocial://clip/$clipId"

    fun groupLink(groupId: String): String = "nexasocial://group/$groupId"

    fun groupPostLink(groupId: String, postId: String): String =
        "nexasocial://group-post/$groupId/$postId"
}
