package com.nexa.social.feature.clips

/**
 * Shared, deterministic rules for a qualified reel view.
 * Count actual playing time, never time spent buffering or paused.
 */
internal object ClipPlaybackPolicy {
    const val QUALIFIED_VIEW_MS: Long = 3_000L

    fun qualifies(watchedPlayingMs: Long): Boolean =
        watchedPlayingMs >= QUALIFIED_VIEW_MS

    fun shouldAccumulate(isPlaying: Boolean, alreadyQualified: Boolean): Boolean =
        isPlaying && !alreadyQualified
}
