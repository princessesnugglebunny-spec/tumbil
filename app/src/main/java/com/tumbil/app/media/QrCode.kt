package com.tumbil.app.media

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** QR rendering for labels and handover cards. */
object QrCode {

    /** Renders [content] as a square QR bitmap of [size] pixels. */
    fun bitmap(content: String, size: Int = 512): Bitmap {
        require(content.isNotBlank()) { "QR content is required" }
        require(size > 0) { "Size must be positive" }
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val dark = 0xFF1C1917.toInt()
        val light = 0xFFFFFFFF.toInt()
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) dark else light)
            }
        }
        return bitmap
    }
}
