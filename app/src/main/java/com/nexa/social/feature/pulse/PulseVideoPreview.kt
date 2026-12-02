package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import java.util.UUID
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/** Only one Pulse video is active across feed and discussion sheet. */
private object PulseVideoPlayback {
    var activeInstance by mutableStateOf<String?>(null)
}

/** Play on demand: a scrolling feed no longer creates an ExoPlayer for every preview. */
@Composable
internal fun PulseVideoPreview(
    url: String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    audio: Boolean = false
) {
    val instanceId = remember(url) { UUID.randomUUID().toString() }
    val playing = PulseVideoPlayback.activeInstance == instanceId
    DisposableEffect(instanceId) {
        onDispose {
            if (PulseVideoPlayback.activeInstance == instanceId) {
                PulseVideoPlayback.activeInstance = null
            }
        }
    }
    val shape = RoundedCornerShape(18.dp)
    if (!playing) {
        Box(
            modifier = modifier.fillMaxWidth().height(height)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF201238), Color(0xFF4C2887), Color(0xFF171325))
                    )
                )
                .clickable { PulseVideoPlayback.activeInstance = instanceId },
            contentAlignment = Alignment.Center
        ) {
            Text(
                if(audio) "▶  اضغط لتشغيل الصوت" else "▶  اضغط لتشغيل الفيديو",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
    } else {
        BackHandler { PulseVideoPlayback.activeInstance = null }
        val context = LocalContext.current
        val player = remember(url) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(url))
                playWhenReady = true
                prepare()
            }
        }
        DisposableEffect(player) {
            onDispose { player.release() }
        }
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                }
            },
            update = { it.player = player },
            modifier = modifier.fillMaxWidth().height(height).clip(shape)
        )
    }
}

@Composable
internal fun PulseAudioPreview(url:String,modifier:Modifier=Modifier){
    PulseVideoPreview(url=url,modifier=modifier,height=92.dp,audio=true)
}
