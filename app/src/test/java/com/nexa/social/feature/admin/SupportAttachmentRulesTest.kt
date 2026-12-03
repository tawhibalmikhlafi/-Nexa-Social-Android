package com.nexa.social.feature.admin

import org.junit.Assert.*
import org.junit.Test

class SupportAttachmentRulesTest {
    @Test fun acceptsOnlyRecognizedHeaders() {
        assertEquals("application/pdf", supportMime("%PDF-1.7".toByteArray()))
        assertEquals("image/jpeg", supportMime(byteArrayOf(255.toByte(),216.toByte(),255.toByte())))
        assertEquals("image/png", supportMime(byteArrayOf(137.toByte(),80,78,71,13,10,26,10)))
        assertNull(supportMime("<html>".toByteArray()))
        assertNull(supportMime(byteArrayOf()))
        assertEquals(1048576, SUPPORT_FILE_MAX)
    }
}
