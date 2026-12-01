package com.nexa.social.feature.clips

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Owns only the visible reel and a muted, prepared next reel.
 * The next player is reused after a swipe instead of downloading the same clip again.
 */
internal class ReelPlaybackController(context: Context) {
    private val appContext = context.applicationContext
    private val players = LinkedHashMap<String, ExoPlayer>()

    fun get(uri: String): ExoPlayer = players.getOrPut(uri) {
        ExoPlayer.Builder(appContext).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(uri))
            playWhenReady = false
            volume = 0f
            prepare()
        }
    }

    fun retain(activeUri: String?, nextUri: String?, enablePreload: Boolean) {
        val allowed = listOfNotNull(activeUri, nextUri?.takeIf { enablePreload }).toSet()
        players.keys.toList().filterNot { it in allowed }.forEach { key ->
            players.remove(key)?.release()
        }
        val next = nextUri?.takeIf { enablePreload && it != activeUri }
        next?.let { get(it).apply { pause(); volume = 0f } }
    }

    fun release() {
        players.values.forEach { it.release() }
        players.clear()
    }
}
