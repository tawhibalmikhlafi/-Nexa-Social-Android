package com.nexa.social.feature.post

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.nexa.social.R
import com.nexa.social.core.common.formatCompactCount
import com.nexa.social.core.ui.rememberRemoteMode
import com.nexa.social.domain.model.Post
import com.nexa.social.ui.components.LocalDataBanner
import com.nexa.social.ui.components.NexaEmptyState
import com.nexa.social.ui.components.NexaSecondaryButton
import com.nexa.social.ui.components.NexaTopBar
import com.nexa.social.ui.components.PostCard
import com.nexa.social.ui.share.requestPostShare

@Composable
fun SavedPostsScreen(
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    viewModel: SavedPostsViewModel = viewModel(factory = SavedPostsViewModel.Factory)
) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var gridView by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val remoteMode = rememberRemoteMode()
    val colors = MaterialTheme.colorScheme

    val sourceList = if (tab == 0) saved else hidden
    val filtered = remember(sourceList, query) {
        if (query.isBlank()) sourceList
        else sourceList.filter {
            it.text.contains(query, ignoreCase = true) ||
                it.author.displayName.contains(query, ignoreCase = true) ||
                it.author.username.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexaTopBar(title = stringResource(R.string.saved_title), onBack = onBack)

        Surface(color = colors.surface) {
            Column {
                TabRow(selectedTabIndex = tab, containerColor = Color.Transparent, divider = {}) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = {
                            Text(
                                "${stringResource(R.string.saved_tab_saved)} (${saved.size})",
                                fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        text = {
                            Text(
                                "${stringResource(R.string.saved_tab_hidden)} (${hidden.size})",
                                fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }
                HorizontalDivider(thickness = 0.7.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
            }
        }

        if (!remoteMode) {
            LocalDataBanner(
                text = stringResource(R.string.saved_local_notice),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (sourceList.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    placeholder = { Text("ابحث في المنشورات أو الكتّاب…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(19.dp)) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.55f),
                        focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.72f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = colors.primary.copy(alpha = 0.45f)
                    )
                )
                if (tab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (query.isBlank()) "${saved.size} منشور" else "${filtered.size} نتيجة",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !gridView,
                            onClick = { gridView = false },
                            shape = RoundedCornerShape(50),
                            leadingIcon = { Icon(Icons.Filled.ViewAgenda, null, Modifier.size(16.dp)) },
                            label = { Text("قائمة") }
                        )
                        FilterChip(
                            selected = gridView,
                            onClick = { gridView = true },
                            shape = RoundedCornerShape(50),
                            leadingIcon = { Icon(Icons.Filled.GridView, null, Modifier.size(16.dp)) },
                            label = { Text("شبكة") }
                        )
                    }
                }
            }
        }

        when {
            sourceList.isEmpty() -> {
                NexaEmptyState(
                    icon = if (tab == 0) Icons.Filled.Bookmark else Icons.Filled.VisibilityOff,
                    title = stringResource(if (tab == 0) R.string.saved_empty_title else R.string.saved_hidden_empty_title),
                    body = stringResource(if (tab == 0) R.string.saved_empty_body else R.string.saved_hidden_empty_body)
                )
            }
            filtered.isEmpty() -> {
                NexaEmptyState(
                    icon = Icons.Filled.Search,
                    title = "لا توجد نتائج مطابقة",
                    body = "جرّب كلمة بحث أخرى."
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val useGrid = tab == 0 && gridView
                    items(filtered, key = { it.id }, span = { GridItemSpan(if (useGrid) 1 else maxLineSpan) }) { post ->
                        if (useGrid) {
                            SavedGridTile(post = post, onClick = { onOpenPost(post.id) })
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PostCard(
                                    post = post,
                                    onLike = { viewModel.toggleLike(post.id) },
                                    onReaction = { emoji -> viewModel.toggleLike(post.id, emoji) },
                                    onComment = { onOpenPost(post.id) },
                                    onShare = { requestPostShare(post.id, post.text) },
                                    onSave = { if (tab == 0) viewModel.toggleSave(post.id) },
                                    onOpenProfile = onOpenProfile,
                                    onOpenPost = { onOpenPost(post.id) }
                                )
                                if (tab == 1) {
                                    NexaSecondaryButton(
                                        text = stringResource(R.string.saved_unhide),
                                        onClick = { viewModel.unhide(post.id) },
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedGridTile(post: Post, onClick: () -> Unit) {
    val imageUrl = post.imageUris.firstOrNull() ?: post.imageUri
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = post.text,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(post.author.displayName, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("♥ ${formatCompactCount(post.likeCount)}", color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}
