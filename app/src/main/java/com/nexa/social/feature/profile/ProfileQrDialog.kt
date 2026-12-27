package com.nexa.social.feature.profile

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.ui.components.NexaAvatar
import com.nexa.social.ui.components.nexaGradient

@Composable
internal fun ProfileQrDialog(
    id: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    displayName: String = "",
    username: String = "",
    avatarUri: String? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val link = DeepLinkRouter.userLink(id)
    val bitmap = remember(link) {
        runCatching {
            val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 512, 512)
            android.graphics.Bitmap.createBitmap(
                IntArray(512 * 512) { i ->
                    if (matrix[i % 512, i / 512]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                },
                512,
                512,
                android.graphics.Bitmap.Config.ARGB_8888
            ).asImageBitmap()
        }.getOrNull()
    }

    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Branded Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .background(nexaGradient(id.hashCode().toLong()))
                ) {
                    Text(
                        text = "Nexa",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.TopStart).padding(14.dp)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.25f))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                // Overlapping Avatar
                Box(
                    modifier = Modifier
                        .offset(y = (-34).dp)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .border(3.dp, colors.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    NexaAvatar(
                        displayName = displayName.ifBlank { username.ifBlank { "N" } },
                        avatarUri = avatarUri,
                        size = 66.dp
                    )
                }

                Column(
                    modifier = Modifier
                        .offset(y = (-24).dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (displayName.isNotBlank()) {
                        Text(
                            displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (username.isNotBlank()) {
                        Text(
                            "@$username",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(
                            2.dp,
                            Brush.linearGradient(listOf(Color(0xFF5B6AF0), Color(0xFF8B5CF6)))
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Box(
                            modifier = Modifier.padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            bitmap?.let {
                                Image(it, "رمز QR لملف نيكسا", Modifier.size(210.dp))
                            } ?: Text("تعذر إنشاء الرمز", color = Color.Black)
                        }
                    }

                    Text(
                        "امسح الرمز لفتح الملف في نيكسا مباشرةً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(link))
                                Toast.makeText(context, "تم نسخ رابط الملف", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ الرابط", maxLines = 1)
                        }
                        Button(
                            onClick = onShare,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاركة", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
