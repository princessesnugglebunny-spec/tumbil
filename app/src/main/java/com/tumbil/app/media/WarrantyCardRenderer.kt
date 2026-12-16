package com.tumbil.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.tumbil.core.rules.WarrantyCard
import java.io.File
import java.io.FileOutputStream

/**
 * Draws a shareable handover record as a PNG.
 *
 * One canvas, brand tokens as literals (there is no Compose theme here), and a
 * QR of the item payload so a buyer can keep a scannable record.
 */
class WarrantyCardRenderer(private val context: Context) {

    /** Renders [card] with a QR of [qrPayload] and returns the written file. */
    fun render(card: WarrantyCard, qrPayload: String): File {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAPER)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.color = OXIDE
        canvas.drawRect(0f, 0f, width.toFloat(), 14f, paint)

        paint.color = INK
        paint.textSize = 56f
        paint.isFakeBoldText = true
        canvas.drawText("Tumbil", 72f, 130f, paint)
        paint.textSize = 26f
        paint.isFakeBoldText = false
        paint.color = MUTED
        canvas.drawText(card.title.uppercase(), 72f, 176f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = PETROL
        canvas.save()
        canvas.rotate(-6f, width - 220f, 130f)
        canvas.drawRoundRect(width - 330f, 84f, width - 72f, 156f, 10f, 10f, paint)
        paint.style = Paint.Style.FILL
        paint.textSize = 28f
        canvas.drawText("WARRANTY", width - 304f, 130f, paint)
        canvas.restore()

        var y = 290f
        paint.color = INK
        paint.textSize = 30f
        card.lines().forEach { line ->
            canvas.drawText(line.take(58), 72f, y, paint)
            y += 54f
        }

        paint.color = RULE
        canvas.drawRect(72f, height - 300f, width - 72f, height - 298f, paint)
        paint.textSize = 24f
        paint.color = MUTED
        wrap(
            paint,
            "Keep this record. Upright transport only; let a fridge settle 4 hours before power.",
            width - 520f,
        ).forEachIndexed { index, text ->
            canvas.drawText(text, 72f, height - 250f + index * 36f, paint)
        }

        val qr = QrCode.bitmap(qrPayload, 240)
        canvas.drawBitmap(qr, (width - 240 - 72).toFloat(), (height - 240 - 120).toFloat(), null)

        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(directory, "handover-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** Splits [text] into lines that fit [maxWidth] under [paint]. */
    private fun wrap(paint: Paint, text: String, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        var current = ""
        text.split(" ").forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    private companion object {
        const val PAPER = 0xFFFAF7F2.toInt()
        const val INK = 0xFF1C1917.toInt()
        const val MUTED = 0xFF6B6560.toInt()
        const val OXIDE = 0xFFC2410C.toInt()
        const val PETROL = 0xFF0F766E.toInt()
        const val RULE = 0xFFE7E2DA.toInt()
    }
}
