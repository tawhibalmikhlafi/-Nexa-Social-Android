package com.nexa.social.feature.admin

import com.google.gson.JsonObject
import com.nexa.social.core.supabase.SupabaseJwt
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class OwnerConsoleRulesTest {
    @Test fun onlyNumericAggregateMetricsAreCached(){
        val input=JsonObject().apply{addProperty("users_total",7);addProperty("posts_total",-1);addProperty("report_body","private");addProperty("clips_total","3");addProperty("email","private")}
        val safe=sanitizeOwnerMetrics(input)
        assertEquals(1,safe.entrySet().size)
        assertEquals(7L,safe.get("users_total").asLong)
    }
    @Test fun snapshotExpiresAndRejectsFutureClock(){
        assertTrue(ownerSnapshotFresh(1_000,2_000))
        assertFalse(ownerSnapshotFresh(1_000,1_000+31*60*1000L))
        assertFalse(ownerSnapshotFresh(2_000,1_000))
    }
    @Test fun malformedJwtDoesNotClaimMfa(){
        assertEquals("aal1",SupabaseJwt.assuranceLevel("invalid"))
        val payload=Base64.getUrlEncoder().withoutPadding().encodeToString("""{"aal":"aal2"}""".toByteArray())
        assertEquals("aal2",SupabaseJwt.assuranceLevel("header."+payload+".signature"))
    }
}
