package com.tumbil.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import com.tumbil.core.model.PhotoSlot
import com.tumbil.core.rules.ImageQuality
import com.tumbil.core.rules.ImageQualityRules
import java.io.File
import java.io.FileOutputStream

/** A saved photo file with its measured quality. */
data class StoredPhoto(
    val file: File,
    val width: Int,
    val height: Int,
    val quality: ImageQuality,
)

/**
 * Bitmap I/O for QA photos.
 *
 * The pixel decision lives in [ImageQualityRules]; this class only decodes,
 * scales, saves and deletes files.
 */
class PhotoStore(context: Context) {

    private val directory = File(context.filesDir, "photos").apply { mkdirs() }

    /** Imports a picked gallery image. */
    fun import(jobId: String, slot: PhotoSlot, uri: Uri, resolver: android.content.ContentResolver): StoredPhoto? {
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        return save(jobId, slot, bitmap)
    }

    /** Creates the destination file for a camera capture. */
    fun newCaptureFile(jobId: String, slot: PhotoSlot): File =
        File(directory, "$jobId-${slot.label}-${System.currentTimeMillis()}.jpg")

    /** Imports a camera capture written to [file]. */
    fun importCapture(jobId: String, slot: PhotoSlot, file: File): StoredPhoto? {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        return save(jobId, slot, bitmap)
    }

    /** Scales to 1600 px, writes JPEG, and measures quality. */
    fun save(jobId: String, slot: PhotoSlot, bitmap: Bitmap): StoredPhoto {
        val scaled = scale(bitmap)
        val file = File(directory, "$jobId-${slot.label}-${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        val quality = analyse(scaled)
        return StoredPhoto(file, scaled.width, scaled.height, quality)
    }

    /** Applies a mild contrast boost, re-saves at 1600 px, and returns the new file. */
    fun optimise(sourcePath: String): StoredPhoto? {
        val original = BitmapFactory.decodeFile(sourcePath) ?: return null
        val contrast = 1.15f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val output = Bitmap.createBitmap(original.width, original.height, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(original, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
        val scaled = scale(output)
        val file = File(directory, File(sourcePath).nameWithoutExtension + "-opt-${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return StoredPhoto(file, scaled.width, scaled.height, analyse(scaled))
    }

    /** Saves an arbitrary image (delivery proof, receipt) and returns the file. */
    fun saveImage(bitmap: Bitmap, prefix: String): File {
        val scaled = scale(bitmap)
        val file = File(directory, "$prefix-${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return file
    }

    /** Loads a downsampled bitmap for a thumbnail of at most [maxSize] px. */
    fun load(path: String, maxSize: Int = 800): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Deletes a stored file if it exists. */
    fun delete(path: String) {
        File(path).delete()
    }

    /** Returns the quality of an in-memory bitmap. */
    private fun analyse(bitmap: Bitmap): ImageQuality {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return ImageQualityRules.analyse(pixels, bitmap.width, bitmap.height)
    }

    /** Scales the bitmap so its longest side is at most 1600 px. */
    private fun scale(bitmap: Bitmap): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= MAX_SIZE) return bitmap
        val ratio = MAX_SIZE.toFloat() / largest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private companion object {
        const val MAX_SIZE = 1600
    }
}
