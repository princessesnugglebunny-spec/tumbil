package com.tumbil.core.rules

import kotlin.math.abs

/** Overall verdict for a listing photo. */
enum class QualityVerdict { GOOD, DARK, BRIGHT, BLURRY }

/** Measured quality of one photo. */
data class ImageQuality(
    val brightness: Int,
    val blurScore: Double,
    val verdict: QualityVerdict,
    val advice: String,
)

/**
 * Pure pixel analysis for listing photos.
 *
 * The Android layer decodes a Bitmap into an ARGB [IntArray] and passes it here,
 * so the scoring stays testable on the JVM.
 */
object ImageQualityRules {

    /** Laplacian variance below this is considered out of focus. */
    const val BLUR_THRESHOLD: Double = 100.0

    /** Mean luminance below this is considered too dark. */
    const val DARK_THRESHOLD: Int = 60

    /** Mean luminance above this is considered blown out. */
    const val BRIGHT_THRESHOLD: Int = 200

    /**
     * Analyses [pixels] laid out row-major as ARGB with [width] × [height].
     *
     * Requires at least a 3 × 3 image.
     */
    fun analyse(pixels: IntArray, width: Int, height: Int): ImageQuality {
        require(width >= 3 && height >= 3) { "Image must be at least 3x3" }
        require(pixels.size >= width * height) { "Pixel buffer is smaller than the image" }

        var sum = 0L
        val gray = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val argb = pixels[index]
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF
                val luminance = (299 * r + 587 * g + 114 * b) / 1000
                gray[index] = luminance
                sum += luminance
            }
        }
        val brightness = (sum / gray.size).toInt()

        var laplacianSum = 0.0
        var laplacianSquareSum = 0.0
        var count = 0
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val centre = gray[y * width + x]
                val laplacian = (
                    gray[(y - 1) * width + x] +
                        gray[(y + 1) * width + x] +
                        gray[y * width + x - 1] +
                        gray[y * width + x + 1] -
                        4 * centre
                    ).toDouble()
                laplacianSum += laplacian
                laplacianSquareSum += laplacian * laplacian
                count += 1
            }
        }
        val mean = laplacianSum / count
        val variance = laplacianSquareSum / count - mean * mean
        val verdict = when {
            brightness < DARK_THRESHOLD -> QualityVerdict.DARK
            brightness > BRIGHT_THRESHOLD -> QualityVerdict.BRIGHT
            variance < BLUR_THRESHOLD -> QualityVerdict.BLURRY
            else -> QualityVerdict.GOOD
        }
        val advice = when (verdict) {
            QualityVerdict.DARK -> "Too dark \u2014 add light or move nearer a window."
            QualityVerdict.BRIGHT -> "Overexposed \u2014 shade the item or turn off the flash."
            QualityVerdict.BLURRY -> "Out of focus \u2014 steady the phone and tap to focus."
            QualityVerdict.GOOD -> "Looks sharp and well lit."
        }
        return ImageQuality(brightness, variance, verdict, advice)
    }

    /** Returns the luminance of one ARGB pixel (0..255). */
    fun luminance(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (299 * r + 587 * g + 114 * b) / 1000
    }

    /** Returns the contrast between two colours as an absolute luminance delta. */
    fun contrast(a: Int, b: Int): Int = abs(luminance(a) - luminance(b))
}
