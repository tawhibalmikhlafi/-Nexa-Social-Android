package com.nexa.social.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldDiscoveryRulesTest {
    private fun world(
        privacy: WorldPrivacy,
        owned: Boolean = false,
        joined: Boolean = false
    ) = Community(
        id = "a", name = "Example World", description = "",
        coverColorSeed = 0L, coverUri = null,
        category = CommunityCategory.OTHER,
        sampleMemberCount = 1, isJoinedLocally = joined,
        isNew = false, channels = emptyList(), rules = emptyList(),
        events = emptyList(), createdByMe = owned, privacy = privacy
    )

    @Test fun listedWorldIsPubliclyDiscoverable() {
        assertTrue(world(WorldPrivacy.PUBLIC_LISTED).isDiscoverableForViewer())
    }

    @Test fun privateAndUnlistedWorldsAreNotPubliclyDiscoverable() {
        assertFalse(world(WorldPrivacy.PRIVATE).isDiscoverableForViewer())
        assertFalse(world(WorldPrivacy.PUBLIC_UNLISTED).isDiscoverableForViewer())
    }

    @Test fun ownerAndMembersCanFindPrivateWorlds() {
        assertTrue(world(WorldPrivacy.PRIVATE, owned = true).isDiscoverableForViewer())
        assertTrue(world(WorldPrivacy.PRIVATE, joined = true).isDiscoverableForViewer())
    }

    @Test fun newBadgeExpiresAfterSevenDays() {
        val now = 1_900_000_000_000L
        assertTrue(isNewWorld(now, now))
        assertTrue(isNewWorld(now - 6L * 24 * 60 * 60 * 1000, now))
        assertFalse(isNewWorld(now - 8L * 24 * 60 * 60 * 1000, now))
        assertFalse(isNewWorld(now + 100, now))
        assertFalse(isNewWorld(0L, now))
    }
}
