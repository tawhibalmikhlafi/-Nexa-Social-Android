package com.nexa.social.data.remote

import java.net.URLEncoder

/** Stable cursor for a newest-first feed; the UUID resolves identical timestamps. */
internal data class ClipFeedCursor(val createdAt: String, val id: String)

internal object ClipFeedPaging {
    const val PAGE_SIZE = 24
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun query(cursor: ClipFeedCursor? = null): String {
        val base = "clips?select=*,author:profiles!author_id(id,username,display_name,avatar_url,account_origin)&order=created_at.desc,id.desc&limit=$PAGE_SIZE"
        return if (cursor == null) base
        else "$base&or=(created_at.lt.${encode(cursor.createdAt)},and(created_at.eq.${encode(cursor.createdAt)},id.lt.${encode(cursor.id)}))"
    }
}
