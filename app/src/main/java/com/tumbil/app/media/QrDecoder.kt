package com.tumbil.app.media

import android.graphics.Bitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/** Reads QR and barcode payloads from a bitmap. */
object QrDecoder {

    /** Decodes [bitmap] to its text, or null when nothing is readable. */
    @Suppress("SwallowedException") // NotFoundException is the expected "no code here" result.
    fun decode(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val binary = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        return try {
            MultiFormatReader().decode(binary).text
        } catch (error: NotFoundException) {
            null
        }
    }
}
