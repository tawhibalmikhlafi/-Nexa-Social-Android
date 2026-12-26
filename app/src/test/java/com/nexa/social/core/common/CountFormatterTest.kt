package com.nexa.social.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class CountFormatterTest {
    @Test
    fun formatsSmallAndNegativeCounts() {
        assertEquals("0", formatCompactCount(-42))
        assertEquals("0", formatCompactCount(0))
        assertEquals("7", formatCompactCount(7))
        assertEquals("999", formatCompactCount(999))
    }

    @Test
    fun formatsThousandsCleanly() {
        assertEquals("1K", formatCompactCount(1_000))
        assertEquals("1.5K", formatCompactCount(1_540))
        assertEquals("1.6K", formatCompactCount(1_560))
        assertEquals("12.4K", formatCompactCount(12_400))
        assertEquals("100K", formatCompactCount(100_200))
        assertEquals("999K", formatCompactCount(999_000))
        assertEquals("1M", formatCompactCount(999_999))
    }

    @Test
    fun formatsMillionsCleanly() {
        assertEquals("1M", formatCompactCount(1_000_000))
        assertEquals("2.3M", formatCompactCount(2_340_000))
        assertEquals("12.5M", formatCompactCount(12_500_000))
        assertEquals("150M", formatCompactCount(150_400_000))
    }

    @Test
    fun formatsLongCountsCleanly() {
        assertEquals("0", formatCompactCount(-50L))
        assertEquals("1.5K", formatCompactCount(1_540L))
        assertEquals("2500M", formatCompactCount(2_500_000_000L))
    }
}
