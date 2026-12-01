package com.nexa.social.feature.groups

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.nexa.social.NexaApplication

/**
 * Keep text drafts on private app storage, scoped to the signed-in account and item.
 * Avoid putting the text of a previous account into the next account's editor.
 */
@Composable
internal fun rememberGroupDraftText(kind: String, itemId: String): MutableState<String> {
    val context = LocalContext.current
    val uid = (context.applicationContext as NexaApplication).container.authSession?.currentUid()
    val storage = context.getSharedPreferences("nexa_group_drafts", android.content.Context.MODE_PRIVATE)
    val draftKey = uid?.let { "v1:$it:$kind:$itemId" }
    val text = rememberSaveable(draftKey) {
        mutableStateOf(draftKey?.let { storage.getString(it, "") }.orEmpty())
    }
    LaunchedEffect(draftKey, text.value) {
        if (draftKey != null) {
            if (text.value.isBlank()) storage.edit().remove(draftKey).apply()
            else storage.edit().putString(draftKey, text.value).apply()
        }
    }
    return text
}
