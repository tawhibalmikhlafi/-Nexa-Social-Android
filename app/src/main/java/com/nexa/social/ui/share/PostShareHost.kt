package com.nexa.social.ui.share

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.social.core.common.Resource
import com.nexa.social.core.navigation.DeepLinkRouter
import com.nexa.social.core.ui.rememberAppContainer
import com.nexa.social.domain.model.accountUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private data class ShareRequest(val postId: String, val text: String)
private val shareRequest = MutableStateFlow<ShareRequest?>(null)

fun requestPostShare(postId: String, text: String) {
    shareRequest.value = ShareRequest(postId, text)
}

@Composable
fun PostShareHost() {
    val request by shareRequest.collectAsStateWithLifecycle()
    val value = request ?: return
    val container = rememberAppContainer()
    val account by container.authRepository.session.collectAsStateWithLifecycle(initialValue = null)
    val uid = account?.accountUserId
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = container.messageRepository
    val conversationFlow = remember(repository) { repository.observeConversations() }
    val conversations by conversationFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var rooms by remember(uid, value.postId) { mutableStateOf(emptyList<com.google.gson.JsonObject>()) }
    var query by remember(value.postId) { mutableStateOf("") }
    var busy by remember(value.postId) { mutableStateOf(false) }
    var error by remember(value.postId) { mutableStateOf<String?>(null) }
    val roomSource = container.ownerAdminDataSource
    LaunchedEffect(uid, value.postId) {
        rooms = if (uid == null) emptyList() else roomSource?.inboxRooms().orEmpty()
            .filter { it.get("status")?.asString == "ACTIVE" }
    }
    fun send(target: String, room: Boolean) {
        if (busy || uid == null) return
        busy = true
        scope.launch {
            try {
                // Share only the link; the recipient must pass the post's normal access checks.
                val link = DeepLinkRouter.postLink(value.postId)
                val ok = if (room) {
                    val args = com.google.gson.JsonObject().apply { addProperty("room", target); addProperty("body", link) }
                    repository.chatExtended("room_send", args)?.let { it.isJsonPrimitive && it.asString.isNotBlank() && it.asString != "false" } == true
                } else repository.sendMessage(target, link) is Resource.Success
                if (ok) {
                    shareRequest.value = null
                    android.widget.Toast.makeText(context, "تم إرسال المشاركة", android.widget.Toast.LENGTH_SHORT).show()
                    runCatching { container.postRepository.incrementShare(value.postId) }
                } else error = "تعذر الإرسال؛ تحقق من الاتصال وصلاحية المحادثة"
            } finally { busy = false }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) shareRequest.value = null },
        title = { Text("مشاركة المنشور") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("إرسال داخل رسائل نيكسا")
                OutlinedTextField(query, { query = it }, label = { Text("بحث في المحادثات") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                val direct = conversations.filter { !it.archivedLocally && it.participant.displayName.contains(query, true) }
                val matchingRooms = rooms.filter { it.get("title")?.asString.orEmpty().contains(query, true) }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    items(direct, key = { "dm:" + it.id }) { conversation ->
                        TextButton(onClick = { send(conversation.id, false) }, enabled = !busy && uid != null, modifier = Modifier.fillMaxWidth()) {
                            Text(conversation.participant.displayName)
                        }
                    }
                    items(matchingRooms, key = { "room:" + it.get("id").asString }) { room ->
                        TextButton(onClick = { send(room.get("id").asString, true) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("مجموعة • " + room.get("title").asString)
                        }
                    }
                    if (direct.isEmpty() && matchingRooms.isEmpty()) item { Text("لا توجد محادثات مطابقة", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (sharePost(context, value.postId, value.text)) shareRequest.value = null
                else error = "تعذر فتح المشاركة الخارجية"
            }) { Text("مشاركة خارجية") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { shareRequest.value = null }) { Text("إلغاء") } }
    )
}
