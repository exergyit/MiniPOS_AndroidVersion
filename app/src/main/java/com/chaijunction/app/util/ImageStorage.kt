package com.chaijunction.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Spec Section 5 — Add Item / Item Detail screens:
 *   "Pick Image → gallery → compress to WebP max 100KB → save to app internal storage."
 *
 * We save to `filesDir/items/<UUID>.webp`. The absolute path is stored in
 * [com.chaijunction.app.data.db.entities.ItemEntity.imagePath]; Coil reads it directly via
 * `File("...")` URIs.
 *
 * Compression strategy: start at quality=90, drop in steps of 10 until the encoded byte size
 * fits the budget (100 * 1024 bytes) or quality bottoms out at 30. WEBP_LOSSY exists from API 30+;
 * on API 21–29 we fall back to the deprecated `WEBP` format which produces a lossy WebP.
 */
object ImageStorage {

    private const val MAX_BYTES = 100 * 1024
    private const val MIN_QUALITY = 30
    private const val START_QUALITY = 90

    private val webpFormat: Bitmap.CompressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        @Suppress("DEPRECATION")
        Bitmap.CompressFormat.WEBP
    }

    /**
     * Reads the picture at [sourceUri], down-samples it if larger than ~1024px on the longest side,
     * encodes to WebP under [MAX_BYTES], and writes to a unique file in `filesDir/items/`.
     *
     * Returns the absolute file path on success, `null` on any failure (errors are logged).
     */
    suspend fun saveItemImage(context: Context, sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val itemsDir = File(context.filesDir, "items").apply { mkdirs() }
            val targetFile = File(itemsDir, "${UUID.randomUUID()}.webp")

            val bitmap = decodeAndDownsample(context, sourceUri) ?: return@withContext null

            var quality = START_QUALITY
            var bytes: ByteArray
            while (true) {
                val baos = ByteArrayOutputStream()
                bitmap.compress(webpFormat, quality, baos)
                bytes = baos.toByteArray()
                if (bytes.size <= MAX_BYTES || quality <= MIN_QUALITY) break
                quality -= 10
            }

            FileOutputStream(targetFile).use { it.write(bytes) }
            bitmap.recycle()
            Timber.d("ImageStorage.saveItemImage → %s (%d bytes, q=%d)", targetFile.absolutePath, bytes.size, quality)
            targetFile.absolutePath
        } catch (t: Throwable) {
            Timber.e(t, "ImageStorage.saveItemImage failed")
            null
        }
    }

    /**
     * Two-pass decode: first read bounds only to compute a power-of-two `inSampleSize` so the
     * loaded bitmap is at most ~1024px on the longest side. Cheap memory cap for high-res phone
     * photos (typical 4000x3000 → 1000x750).
     */
    private fun decodeAndDownsample(context: Context, sourceUri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 1024) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    /** Best-effort delete; safe if the file is missing or path is null/blank. */
    fun deleteImage(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).takeIf { it.exists() }?.delete()
        } catch (t: Throwable) {
            Timber.w(t, "ImageStorage.deleteImage failed for %s", path)
        }
    }
}
