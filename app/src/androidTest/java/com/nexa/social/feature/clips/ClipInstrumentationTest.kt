package com.nexa.social.feature.clips

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.navigation.DeepLinkTarget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClipInstrumentationTest {
    @Test
    fun sharedReelLinkResolvesToNativeClip() {
        val id = "b2bb32e1-a124-4a03-99f0-d002c8c27b1b"
        assertTrue(DeepLinkRouter.handle(Uri.parse(DeepLinkRouter.clipLink(id))))
        val result = DeepLinkRouter.target.value
        assertEquals(DeepLinkTarget.Kind.CLIP, result?.kind)
        assertEquals(id, result?.id)
        DeepLinkRouter.consume()
    }

    @Test
    fun invalidVideoReturnsZeroDurationInsteadOfCrashing() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(0L, ClipVideoEditor.durationMs(context, "content://nexa.invalid/no-video"))
    }
}
