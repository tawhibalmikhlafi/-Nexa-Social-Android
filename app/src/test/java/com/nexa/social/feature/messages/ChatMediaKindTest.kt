package com.nexa.social.feature.messages

import com.nexa.social.domain.model.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMediaKindTest {
    private fun message(mime:String?,name:String?,path:String?="user/object",deleted:Boolean=false)=Message(
        id="message",conversationId="chat",senderId="sender",text="",timestamp=1L,isRead=true,isMine=false,isLocal=false,
        attachmentPath=path,attachmentMime=mime,attachmentName=name,isDeleted=deleted
    )

    @Test fun mimeTakesPriority(){
        assertEquals(ChatMediaKind.IMAGE,message("image/png","clip.mp4").chatMediaKind())
        assertEquals(ChatMediaKind.VIDEO,message("video/mp4",null).chatMediaKind())
        assertEquals(ChatMediaKind.AUDIO,message("audio/mp4","voice.m4a").chatMediaKind())
        assertEquals(ChatMediaKind.FILE,message("application/pdf","file.pdf").chatMediaKind())
    }

    @Test fun genericMimeUsesExtension(){
        assertEquals(ChatMediaKind.IMAGE,message("application/octet-stream","PHOTO.GIF").chatMediaKind())
        assertEquals(ChatMediaKind.VIDEO,message(null,null,"user/video.webm?token=abc").chatMediaKind())
        assertEquals(ChatMediaKind.AUDIO,message(null,"voice.opus").chatMediaKind())
        assertEquals(ChatMediaKind.FILE,message(null,"document.zip").chatMediaKind())
    }

    @Test fun deletedAndMissingAttachmentsAreExcluded(){
        assertTrue(message("image/jpeg","photo.jpg").hasChatMedia())
        assertFalse(message("image/jpeg","photo.jpg",deleted=true).hasChatMedia())
        assertFalse(message("image/jpeg","photo.jpg",path=null).hasChatMedia())
        assertFalse(message(null,null,path=" ").hasChatMedia())
    }
}
