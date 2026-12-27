package com.nexa.social.feature.pulse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PulseThemeAndBadgeTest {
    @Test fun allCatalogBadgesMapToReadableArabicTitles() {
        PulseBadge.catalog.forEach { badge ->
            val title = pulseBadgeTitle(badge.id)
            assertNotEquals("Raw badge ID leaked for ${badge.id}", badge.id, title)
            assertNotEquals("Generic fallback returned for ${badge.id}", "إنجاز نبض", title)
        }
    }

    @Test fun shopRouteParsesCategoryFilters() {
        assertEquals("frame", PulseShopRoute.parse("shop:frame"))
        assertEquals("theme", PulseShopRoute.parse("shop:theme"))
        assertEquals("badge", PulseShopRoute.parse("shop:badge"))
        assertEquals("all", PulseShopRoute.parse("shop"))
        assertEquals("all", PulseShopRoute.parse("shop:invalid"))
    }

    @Test fun challengeKindReturnsLocalizedLabels() {
        assertEquals("مواجهة", challengeKind("duel"))
        assertEquals("كأس نيكسا", challengeKind("cup"))
        assertEquals("برق", challengeKind("lightning"))
    }
}
