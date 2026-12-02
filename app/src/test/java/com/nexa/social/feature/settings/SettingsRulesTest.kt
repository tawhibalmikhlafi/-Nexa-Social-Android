package com.nexa.social.feature.settings

import com.nexa.social.data.repository.PrivacyJson
import com.nexa.social.domain.model.Audience
import com.nexa.social.domain.model.AudienceType
import com.nexa.social.domain.model.GroupInvitePolicy
import com.nexa.social.domain.model.PrivacySettings
import com.nexa.social.domain.model.toPostAudience
import com.nexa.social.feature.settings.privacy.PrivacyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRulesTest {
    @Test
    fun privacyWriteOnlyIncludesChangedColumns() {
        val before = PrivacySettings(privateAccount = true, showReadReceipts = false)
        val after = before.copy(groupInvitesFrom = GroupInvitePolicy.NOBODY)
        val payload = PrivacyJson.changes(before, after, "account-id")

        assertEquals(setOf("user_id", "group_invites_from"), payload.keySet())
        assertEquals("account-id", payload.get("user_id").asString)
        assertEquals("nobody", payload.get("group_invites_from").asString)
    }

    @Test
    fun privacyControlsRequireACurrentServerSnapshotAndNoPendingSave() {
        val loaded = PrivacyUiState(isRemote = true, loaded = true, isLoading = false)

        assertTrue(loaded.canEdit)
        assertFalse(loaded.copy(loaded = false).canEdit)
        assertFalse(loaded.copy(isLoading = true).canEdit)
        assertFalse(loaded.copy(isRemote = false).canEdit)
        assertFalse(loaded.copy(savingKeys = setOf("privateAccount")).canEdit)
    }

    @Test
    fun composerDoesNotMakeLegacyMutualsOnlyDefaultPublic() {
        assertEquals(Audience.PUBLIC_LOCAL, AudienceType.EVERYONE.toPostAudience())
        assertEquals(Audience.FOLLOWERS, AudienceType.FOLLOWERS.toPostAudience())
        assertEquals(Audience.ONLY_ME, AudienceType.ONLY_ME.toPostAudience())
        assertEquals(Audience.ONLY_ME, AudienceType.MUTUALS.toPostAudience())
    }
}
