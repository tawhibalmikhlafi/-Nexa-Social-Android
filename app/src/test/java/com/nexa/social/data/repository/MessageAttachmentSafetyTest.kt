package com.nexa.social.data.repository

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageAttachmentSafetyTest {
    @Test fun allowsOnlyPrivateAttachmentCopies() {
        val root = Files.createTempDirectory("nexa-attachments").toFile()
        try {
            val files = File(root, "files").apply { mkdirs() }
            val cache = File(root, "cache").apply { mkdirs() }
            val outside = File(root, "downloaded-file.jpg")
            assertTrue(isOwnedMessageAttachment(File(files, "message_attachments/audio.m4a"), files, cache))
            assertTrue(isOwnedMessageAttachment(File(cache, "nexa-voice.m4a"), files, cache))
            assertFalse(isOwnedMessageAttachment(outside, files, cache))
            assertFalse(isOwnedMessageAttachment(File(files, "../downloaded-file.jpg"), files, cache))
            assertFalse(isOwnedMessageAttachment(files, files, cache))
        } finally {
            root.deleteRecursively()
        }
    }
}
