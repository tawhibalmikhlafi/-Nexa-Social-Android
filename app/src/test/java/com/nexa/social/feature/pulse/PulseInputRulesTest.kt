package com.nexa.social.feature.pulse

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulseInputRulesTest {
    @Test fun rejectsBlankEntryWithoutImage() {
        assertFalse(PulseInputRules.validEntry("  \n ", null))
    }

    @Test fun acceptsImageOnlyEntry() {
        assertTrue(PulseInputRules.validEntry("", "content://image/1"))
    }

    @Test fun acceptsVideoOnlyEntry() {
        assertTrue(PulseInputRules.validEntry("", null, "content://video/1"))
    }

    @Test fun acceptsAudioOnlyEntry() {
        assertTrue(PulseInputRules.validEntry("", null, null, "file:///cache/pulse_1.m4a"))
    }

    @Test fun rejectsImageAndVideoTogether() {
        assertFalse(PulseInputRules.validEntry("caption", "content://image/1", "content://video/1"))
    }

    @Test fun rejectsAudioCombinedWithImageOrVideo() {
        assertFalse(PulseInputRules.validEntry("caption", "content://image/1", null, "file:///cache/a.m4a"))
        assertFalse(PulseInputRules.validEntry("caption", null, "content://video/1", "file:///cache/a.m4a"))
        assertFalse(PulseInputRules.validEntry("", "content://image/1", "content://video/1", "file:///cache/a.m4a"))
    }

    @Test fun enforcesEntryLimit() {
        assertTrue(PulseInputRules.validEntry("x".repeat(1000), null))
        assertFalse(PulseInputRules.validEntry("x".repeat(1001), null))
        assertFalse(PulseInputRules.validEntry("x".repeat(1001), null, null, "file:///cache/a.m4a"))
    }

    @Test fun enforcesCommentBounds() {
        assertFalse(PulseInputRules.validComment("  "))
        assertTrue(PulseInputRules.validComment("تعليق"))
        assertTrue(PulseInputRules.validComment("x".repeat(500)))
        assertFalse(PulseInputRules.validComment("x".repeat(501)))
        assertTrue(PulseInputRules.validComment("", "content://image/1"))
        assertTrue(PulseInputRules.validComment("", null, "content://video/1"))
        assertFalse(PulseInputRules.validComment("caption", "content://image/1", "content://video/1"))
    }
}
