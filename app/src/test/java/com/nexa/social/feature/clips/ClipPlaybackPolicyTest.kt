package com.nexa.social.feature.clips

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipPlaybackPolicyTest {
    @Test fun openingOrBufferingNeverCountsAsView() {
        assertFalse(ClipPlaybackPolicy.qualifies(0))
        assertFalse(ClipPlaybackPolicy.qualifies(2_999L))
    }

    @Test fun threeSecondsOfRealPlaybackCountsAsOneView() {
        assertTrue(ClipPlaybackPolicy.qualifies(3_000L))
        assertTrue(ClipPlaybackPolicy.qualifies(15_000L))
    }

    @Test fun playbackTimeOnlyAccumulatesWhilePlayingAndUncounted() {
        assertFalse(ClipPlaybackPolicy.shouldAccumulate(false, false))
        assertFalse(ClipPlaybackPolicy.shouldAccumulate(true, true))
        assertTrue(ClipPlaybackPolicy.shouldAccumulate(true, false))
    }
}
