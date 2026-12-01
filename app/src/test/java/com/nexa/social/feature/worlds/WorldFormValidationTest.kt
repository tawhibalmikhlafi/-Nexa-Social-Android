package com.nexa.social.feature.worlds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldFormValidationTest {
    @Test fun validWorldCanBeSubmitted() {
        assertNull(WorldFormValidation.nameError("مجتمع الإبداع"))
        assertTrue(WorldFormValidation.canSubmit("عالم المبدعين", "نص قصير", "الاحترام\nالتعاون"))
    }

    @Test fun rejectsBlankAndTooShortNames() {
        assertFalse(WorldFormValidation.canSubmit(" ", "", ""))
        assertFalse(WorldFormValidation.canSubmit("أب", "", ""))
        assertTrue(WorldFormValidation.canSubmit("أبج", "", ""))
    }

    @Test fun matchesDatabaseMaxLengths() {
        assertNull(WorldFormValidation.nameError("س".repeat(100)))
        assertFalse(WorldFormValidation.canSubmit("س".repeat(101), "", ""))
        assertFalse(WorldFormValidation.canSubmit("عالم", "و".repeat(3001), ""))
    }

    @Test fun rulesAreNormalizedAndDuplicatesRemoved() {
        assertEquals(listOf("احترام الآخرين", "لا إساءة"),
            WorldFormValidation.parseRules("• احترام الآخرين\n\nاحترام الآخرين\nلا إساءة"))
    }

    @Test fun rejectsVeryLongOrExcessiveRules() {
        assertFalse(WorldFormValidation.canSubmit("عالم", "", "أ".repeat(181)))
        val tooMany = (1..13).joinToString("\n") { "قاعدة $it" }
        assertFalse(WorldFormValidation.canSubmit("عالم", "", tooMany))
    }
}
