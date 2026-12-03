package com.nexa.social.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nexa.social.data.remote.OwnerAdRow

@Composable
internal fun FeedAdvertisementCard(
    ad: OwnerAdRow,
    onHide: () -> Unit,
    onOpen: () -> Unit,
    hiding: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .8f))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Campaign, null, tint = colors.onPrimaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    Text("Nexa • إعلانات المنصة", color = colors.onSurface, fontWeight = FontWeight.Bold)
                    Text("إعلان ممول", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onHide, enabled = !hiding) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إخفاء")
                }
            }
            Text(ad.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(ad.body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            if (ad.mediaType == "IMAGE" && ad.mediaUrl.startsWith("https://", ignoreCase = true)) {
                AsyncImage(model = ad.mediaUrl, contentDescription = "صورة الإعلان", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 340.dp).clip(RoundedCornerShape(12.dp)))
            }
            if (ad.clickUrl.startsWith("https://", ignoreCase = true)) {
                Button(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text("اعرف المزيد", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
