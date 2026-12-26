package com.nexa.social.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarInitialsTest {
    @Test
    fun returnsSingleCleanInitialForArabicNames() {
        assertEquals("ت", initialsOf("توهيب المخلافي"))
        assertEquals("أ", initialsOf("أبو تركي"))
        assertEquals("م", initialsOf("محمد"))
    }

    @Test
    fun returnsTwoUppercaseInitialsForLatinNames() {
        assertEquals("JD", initialsOf("John Doe"))
        assertEquals("M", initialsOf("Maria"))
        assertEquals("?", initialsOf("   "))
    }
}
