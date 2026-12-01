package com.nexa.social.feature.stories

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class StoryDraft(
    val imageUri: String?,
    val text: String,
    val palette: Int,
    val filter: Int,
    val sticker: String?,
    val fill: Boolean
)

/** Drafts keep a private copy of the selected photo; gallery grants can expire. */
internal object StoryDraftStore {
    private const val PREFS = "nexa_story_draft_v1"

    fun load(context: Context): StoryDraft? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("saved", false)) return null
        val image = File(context.filesDir, "story_draft_source")
        return StoryDraft(
            imageUri = if (image.exists() && image.length() > 0L)
                Uri.fromFile(image).toString() else null,
            text = prefs.getString("text", "").orEmpty(),
            palette = prefs.getInt("palette", 0),
            filter = prefs.getInt("filter", 0),
            sticker = prefs.getString("sticker", null),
            fill = prefs.getBoolean("fill", true)
        )
    }

    suspend fun save(context: Context, draft: StoryDraft): Boolean = withContext(Dispatchers.IO) {
        try {
            val image = File(context.filesDir, "story_draft_source")
            if (!draft.imageUri.isNullOrBlank()) {
                val uri = Uri.parse(draft.imageUri)
                if (!(uri.scheme == "file" && File(uri.path.orEmpty()).canonicalPath == image.canonicalPath)) {
                    val temp = File(context.filesDir, "story_draft_source.tmp")
                    val input = context.contentResolver.openInputStream(uri) ?: return@withContext false
                    input.use { source -> temp.outputStream().use { source.copyTo(it) } }
                    if (temp.length() == 0L || temp.length() > 25L * 1024 * 1024) {
                        temp.delete()
                        return@withContext false
                    }
                    if (!temp.renameTo(image)) {
                        temp.copyTo(image, overwrite = true)
                        temp.delete()
                    }
                }
            } else image.delete()

            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("saved", true)
                .putString("text", draft.text)
                .putInt("palette", draft.palette)
                .putInt("filter", draft.filter)
                .putString("sticker", draft.sticker)
                .putBoolean("fill", draft.fill)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        File(context.filesDir, "story_draft_source").delete()
    }
}
