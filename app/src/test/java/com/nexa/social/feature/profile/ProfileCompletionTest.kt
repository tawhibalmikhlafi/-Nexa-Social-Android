package com.nexa.social.feature.profile

import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.AccountStatus
import com.nexa.social.domain.model.EmailVerificationStatus
import com.nexa.social.domain.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileCompletionTest {

    private fun baseUser(
        displayName: String = "",
        bio: String = "",
        avatarUri: String? = null,
        coverUri: String? = null,
        city: String? = null,
        birthDate: String? = null,
        skills: List<String>? = null,
        hobbies: List<String>? = null
    ) = User(
        id = "u1",
        username = "nexa_user",
        displayName = displayName,
        email = "user@example.com",
        emailVerification = EmailVerificationStatus.VERIFIED,
        avatarUri = avatarUri,
        coverUri = coverUri,
        bio = bio,
        createdAt = 1_700_000_000_000L,
        accountStatus = AccountStatus.ACTIVE,
        accountOrigin = AccountOrigin.SAMPLE,
        followersCount = 0,
        followingCount = 0,
        city = city,
        birthDate = birthDate,
        skills = skills,
        hobbies = hobbies
    )

    @Test
    fun emptyProfileReportsZeroPercentAndPromptsDisplayName() {
        val info = computeProfileCompletion(baseUser())
        assertEquals(0, info.completedCount)
        assertEquals(8, info.totalCount)
        assertEquals(0, info.percent)
        assertEquals("display_name", info.nextMissingKey)
    }

    @Test
    fun partialProfileReportsAccuratePercentAndNextMissingStep() {
        val info = computeProfileCompletion(
            baseUser(
                displayName = "توهيب",
                avatarUri = "https://example.com/a.jpg",
                coverUri = "https://example.com/c.jpg",
                bio = "مطور تطبيقات"
            )
        )
        assertEquals(4, info.completedCount)
        assertEquals(50, info.percent)
        assertEquals("city", info.nextMissingKey)
    }

    @Test
    fun completeProfileReportsHundredPercentAndNoMissingStep() {
        val info = computeProfileCompletion(
            baseUser(
                displayName = "توهيب",
                avatarUri = "https://example.com/a.jpg",
                coverUri = "https://example.com/c.jpg",
                bio = "مطور تطبيقات",
                city = "صنعاء",
                birthDate = "1998-01-01",
                skills = listOf("Kotlin"),
                hobbies = listOf("القراءة")
            )
        )
        assertEquals(8, info.completedCount)
        assertEquals(100, info.percent)
        assertNull(info.nextMissingKey)
        assertNull(info.nextMissingLabel)
    }

    @Test
    fun visibleProfileTabsIncludeSavedOnlyForOwner() {
        assertEquals(
            listOf(ProfileTab.POSTS, ProfileTab.PHOTOS, ProfileTab.REELS, ProfileTab.ABOUT, ProfileTab.SAVED),
            visibleProfileTabs(ownerActions = true)
        )
        assertEquals(
            listOf(ProfileTab.POSTS, ProfileTab.PHOTOS, ProfileTab.REELS, ProfileTab.ABOUT),
            visibleProfileTabs(ownerActions = false)
        )
    }
}
