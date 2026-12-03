package com.nexa.social.feature.messages
import org.junit.Assert.assertArrayEquals
import org.junit.Test
class ChatSpeechPcmTest{
    @Test fun monoUnchanged(){val a=shortArrayOf(-32768,0,32767);assertArrayEquals(a,downmixChatPcm(a,1))}
    @Test fun stereoDoesNotOverflow(){assertArrayEquals(shortArrayOf(32767,-32768,0),downmixChatPcm(shortArrayOf(32767,32767,-32768,-32768,-100,100),2))}
}
