package com.nexa.social.feature.stories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.media.ExifInterface
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Render what the user designed into a real JPEG. This way the existing
 * story backend displays edits on every device, not only the local preview.
 */
internal object StoryArtworkExporter {
    private const val WIDTH = 720
    private const val HEIGHT = 1280

    val palettes = listOf(
        intArrayOf(0xFF33205F.toInt(), 0xFF9F6BE8.toInt()),
        intArrayOf(0xFFDE7289.toInt(), 0xFFFFC59C.toInt()),
        intArrayOf(0xFF155067.toInt(), 0xFF3C9AA4.toInt()),
        intArrayOf(0xFF383E77.toInt(), 0xFFBD7DDA.toInt()),
        intArrayOf(0xFF251E37.toInt(), 0xFF595273.toInt())
    )

    suspend fun render(
        context: Context,
        sourceUri: String?,
        caption: String,
        sticker: String?,
        paletteIndex: Int,
        filterIndex: Int,
        fillImage: Boolean
    ): String? = withContext(Dispatchers.IO) {
        val source = sourceUri?.let { decodeDownsampled(context, it) }
        if (sourceUri != null && source == null) return@withContext null
        try {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val colors = palettes[paletteIndex.coerceIn(palettes.indices)]
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), Paint().apply {
                shader = LinearGradient(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                    colors[0], colors[1], Shader.TileMode.CLAMP)
            })

            if (source != null) {
                val width = source.width
                val height = source.height
                val ratio = width.toFloat() / height
                val targetRatio = WIDTH.toFloat() / HEIGHT
                val srcRect = if (!fillImage) Rect(0, 0, width, height)
                    else if (ratio > targetRatio) {
                        val cropWidth = (height * targetRatio).toInt().coerceAtLeast(1)
                        Rect((width - cropWidth) / 2, 0, (width - cropWidth) / 2 + cropWidth, height)
                    } else {
                        val cropHeight = (width / targetRatio).toInt().coerceAtLeast(1)
                        Rect(0, (height - cropHeight) / 2, width, (height - cropHeight) / 2 + cropHeight)
                    }
                val dst = if (fillImage) RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat()) else {
                    val scale = minOf(WIDTH.toFloat() / width, HEIGHT.toFloat() / height)
                    val w = width * scale
                    val h = height * scale
                    RectF((WIDTH - w) / 2f, (HEIGHT - h) / 2f,
                        (WIDTH + w) / 2f, (HEIGHT + h) / 2f)
                }
                val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                if (filterIndex == 1) {
                    photoPaint.colorFilter = ColorMatrixColorFilter(
                        ColorMatrix().apply { setSaturation(0f) })
                }
                canvas.drawBitmap(source, srcRect, dst, photoPaint)
                if (filterIndex == 2) {
                    canvas.drawRect(dst, Paint().apply { color = Color.argb(34, 255, 168, 99) })
                }
                // Keep the original photo bright; text already has its own contrast backing.
            }

            val words = caption.trim().take(180)
            if (words.isNotBlank()) {
                val textSize = when {
                    words.length > 120 -> 42f
                    words.length > 65 -> 54f
                    else -> 66f
                }
                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    this.textSize = textSize
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setShadowLayer(7f, 0f, 4f, Color.argb(190, 0, 0, 0))
                }
                fun makeLayout(): StaticLayout = StaticLayout.Builder.obtain(words, 0, words.length, textPaint, WIDTH - 104)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setLineSpacing(4f, 1.05f)
                    .build()
                var layout = makeLayout()
                // Fit the complete caption, including explicit line breaks, rather than clipping it.
                while (layout.height > HEIGHT * 0.43f && textPaint.textSize > 12f) {
                    textPaint.textSize = (textPaint.textSize * 0.88f).coerceAtLeast(12f)
                    layout = makeLayout()
                }
                if (layout.height > HEIGHT * 0.43f) {
                    bitmap.recycle()
                    return@withContext null
                }
                val top = (HEIGHT * 0.48f - layout.height / 2f)
                    .coerceIn(110f, (HEIGHT - layout.height - 170f).coerceAtLeast(110f))
                canvas.drawRoundRect(
                    RectF(35f, top - 28f, WIDTH - 35f, top + layout.height + 28f),
                    32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(86, 20, 12, 36)
                    })
                canvas.save()
                canvas.translate(52f, top)
                layout.draw(canvas)
                canvas.restore()
            }
            sticker?.takeIf { it.isNotBlank() }?.let { emoji ->
                val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = 98f
                    setShadowLayer(6f, 0f, 4f, Color.argb(140, 0, 0, 0))
                }
                canvas.drawText(emoji, WIDTH / 2f, HEIGHT * 0.75f, emojiPaint)
            }
            val folder = File(context.filesDir, "story_artworks")
            if (!folder.exists() && !folder.mkdirs()) return@withContext null
            folder.listFiles()?.filter {
                System.currentTimeMillis() - it.lastModified() > 7L * 24 * 60 * 60 * 1000
            }?.forEach { it.delete() }
            val output = File(folder, "story_" + UUID.randomUUID().toString() + ".jpg")
            val saved = output.outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)
            }
            bitmap.recycle()
            if (!saved) {
                output.delete()
                return@withContext null
            }
            Uri.fromFile(output).toString()
        } catch (_: Exception) {
            null
        } finally {
            source?.recycle()
        }
    }

    private fun decodeDownsampled(context: Context, url: String): Bitmap? = runCatching {
        val uri = Uri.parse(url)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxEdge <= 0) return@runCatching null
        var sample = 1
        while (maxEdge / sample > 2048) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                inSampleSize = sample
            })
        } ?: return@runCatching null
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
            }
        }
        if (matrix.isIdentity) decoded else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        }
    }.getOrNull()
}
