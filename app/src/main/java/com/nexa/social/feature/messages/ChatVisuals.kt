package com.nexa.social.feature.messages

import androidx.compose.ui.graphics.Color

internal data class ChatPalette(val background:Color,val outgoing:Color,val incoming:Color,val incomingText:Color,val reply:Color)
internal fun chatPalette(style:String,dark:Boolean):ChatPalette{
    val out=when(style){"VIOLET"->Color(0xFF6541B6);"TEAL"->Color(0xFF086B5E);else->Color(0xFF174CB5)}
    return if(dark)ChatPalette(Color(0xFF0B101A),out,Color(0xFF222D3F),Color.White,Color(0xFF8DB8FF))
    else ChatPalette(Color(0xFFF1F5FA),out,Color.White,Color(0xFF182335),Color(0xFF174CB5))
}
