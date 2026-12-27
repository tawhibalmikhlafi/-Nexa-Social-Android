package com.nexa.social.feature.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.UUID

/** Only one Pulse video/audio player is active across feed and discussion sheet. */
private object PulseVideoPlayback {
    var activeInstance by mutableStateOf<String?>(null)
}

/** Play on demand and pause/stop automatically when the host lifecycle pauses or stops. */
@Composable
internal fun PulseVideoPreview(
    url: String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    audio: Boolean = false
) {
    val colors = pulseColors()
    val instanceId = remember(url) { UUID.randomUUID().toString() }
    val playing = PulseVideoPlayback.activeInstance == instanceId
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(instanceId) {
        onDispose {
            if (PulseVideoPlayback.activeInstance == instanceId) {
                PulseVideoPlayback.activeInstance = null
            }
        }
    }

    val shape = RoundedCornerShape(18.dp)
    if (!playing) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .clickable(role = Role.Button) { PulseVideoPlayback.activeInstance = instanceId },
            shape = shape,
            color = colors.surfaceMuted,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                colors.surfaceMuted,
                                colors.secondary.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.primary,
                        contentColor = colors.onPrimary,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (audio) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = if (audio) "تشغيل الصوت" else "تشغيل الفيديو",
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = if (audio) "اضغط لتشغيل المقطع الصوتي" else "اضغط لتشغيل الفيديو",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }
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
        DisposableEffect(player, lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    player.pause()
                    if (event == Lifecycle.Event.ON_STOP && PulseVideoPlayback.activeInstance == instanceId) {
                        PulseVideoPlayback.activeInstance = null
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                player.release()
            }
        }
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                }
            },
            update = { it.player = player },
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
        )
    }
}

@Composable
internal fun PulseAudioPreview(url: String, modifier: Modifier = Modifier) {
    PulseVideoPreview(url = url, modifier = modifier, height = 84.dp, audio = true)
}
