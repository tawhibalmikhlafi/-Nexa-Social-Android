package com.nexa.social.feature.pulse

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.delay

/** Local recording is explicitly initiated and stopped; microphone is released on disposal. */
@Composable
internal fun PulseVoiceRecorder(
    enabled: Boolean,
    onReady: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = pulseColors()
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    val recorder = remember { mutableStateOf<MediaRecorder?>(null) }
    val file = remember { mutableStateOf<File?>(null) }

    fun finish(keep: Boolean) {
        val f = file.value
        val valid = runCatching { recorder.value?.stop(); true }.getOrDefault(false)
        runCatching { recorder.value?.release() }
        recorder.value = null
        file.value = null
        recording = false
        if (keep && valid && f != null && f.length() > 0) {
            onReady(Uri.fromFile(f).toString())
        } else {
            f?.delete()
            if (keep) onError("التسجيل قصير جدًا أو تعذر حفظه.")
        }
    }

    fun start() {
        if (recording || !enabled) return
        val dir = File(context.cacheDir, "pulse_voice").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }?.forEach { it.delete() }
        val output = File.createTempFile("pulse_", ".m4a", dir)
        val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        runCatching {
            instance.setAudioSource(MediaRecorder.AudioSource.MIC)
            instance.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            instance.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            instance.setAudioSamplingRate(44_100)
            instance.setAudioEncodingBitRate(96_000)
            instance.setOutputFile(output.absolutePath)
            instance.prepare()
            instance.start()
        }.onSuccess {
            recorder.value = instance
            file.value = output
            seconds = 0
            recording = true
        }.onFailure {
            runCatching { instance.release() }
            output.delete()
            onError("تعذر تشغيل الميكروفون.")
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else onError("اسمح باستخدام الميكروفون لتسجيل صوت.")
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder.value?.stop() }
            runCatching { recorder.value?.release() }
            file.value?.delete()
        }
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1_000)
            seconds++
            if (seconds >= 120) {
                finish(true)
                break
            }
        }
    }

    if (recording) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.pink, modifier = Modifier.size(18.dp))
            Text(
                text = "تسجيل الصوت • ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                color = colors.pink,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { finish(true) }, enabled = seconds >= 1) {
                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إيقاف وحفظ")
            }
            TextButton(onClick = { finish(false) }) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("إلغاء التسجيل")
            }
        }
    } else {
        TextButton(
            onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    start()
                } else {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            enabled = enabled
        ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("تسجيل صوت")
        }
    }
}
