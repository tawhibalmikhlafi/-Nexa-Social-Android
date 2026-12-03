package com.nexa.social.data.repository
import org.junit.Assert.*
import org.junit.Test
class ChatAttachmentValidationTest{
    @Test fun allowsOnlySupportedBoundedFiles(){
        assertTrue(isSupportedChatAttachment("audio/mp4",128))
        assertTrue(isSupportedChatAttachment("application/pdf",1024))
        assertTrue(isSupportedChatAttachment("image/png",25L*1024L*1024L))
        assertFalse(isSupportedChatAttachment("image/png",25L*1024L*1024L+1))
        assertFalse(isSupportedChatAttachment("application/x-executable",100))
        assertFalse(isSupportedChatAttachment("audio/mp4",0))
    }
}
