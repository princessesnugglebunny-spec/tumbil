package com.tumbil.app.pdf

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.tumbil.core.model.Invoice
import com.tumbil.core.rules.MoneyRules
import java.io.File
import java.io.FileOutputStream

/**
 * Renders an invoice to an A4 PDF.
 *
 * Amounts are inclusive of GST; the GST line uses the same split as the rest
 * of the app so the printed invoice and the BAS summary always agree.
 */
class InvoicePdf(private val context: Context) {

    /** Writes [invoice] for [stockName] and returns the PDF file. */
    fun write(invoice: Invoice, stockName: String): File {
        val directory = File(context.filesDir, "invoices").apply { mkdirs() }
        val file = File(directory, "${invoice.number}.pdf")
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val title = Paint().apply {
            color = android.graphics.Color.rgb(28, 25, 23)
            textSize = 22f
            isFakeBoldText = true
        }
        val heading = Paint().apply {
            color = android.graphics.Color.rgb(28, 25, 23)
            textSize = 13f
            isFakeBoldText = true
        }
        val body = Paint().apply {
            color = android.graphics.Color.rgb(68, 64, 60)
            textSize = 12f
        }
        val brand = Paint().apply {
            color = android.graphics.Color.rgb(194, 65, 12)
            textSize = 12f
        }

        var y = 64f
        canvas.drawText("Tumbil", 40f, y, title)
        canvas.drawText("Workshop invoice", 40f + 130f, y, brand)
        y += 34f
        canvas.drawText(invoice.number, 40f, y, heading)
        y += 18f
        canvas.drawText("Buyer: ${invoice.buyerName}", 40f, y, body)
        y += 16f
        if (invoice.abn.isNotBlank()) {
            canvas.drawText("ABN: ${invoice.abn}", 40f, y, body)
            y += 16f
        }
        invoice.issuedAt?.let {
            canvas.drawText("Issued: ${it.toString().take(10)}", 40f, y, body)
            y += 16f
        }
        y += 14f
        canvas.drawText("Description", 40f, y, heading)
        canvas.drawText("Qty", 380f, y, heading)
        canvas.drawText("Amount", 450f, y, heading)
        y += 8f
        canvas.drawLine(40f, y, 555f, y, body)
        y += 20f
        invoice.lines.forEach { line ->
            canvas.drawText(line.description.take(46), 40f, y, body)
            canvas.drawText("${line.quantity}", 380f, y, body)
            canvas.drawText(line.totalIncGst().aud(), 450f, y, body)
            y += 20f
        }
        y += 8f
        canvas.drawLine(300f, y, 555f, y, body)
        y += 22f
        val split = MoneyRules.gstSplit(invoice.totalIncGst())
        canvas.drawText("Subtotal ex GST", 300f, y, body)
        canvas.drawText(split.exGst.aud(), 450f, y, body)
        y += 18f
        canvas.drawText("GST 10%", 300f, y, body)
        canvas.drawText(split.gst.aud(), 450f, y, body)
        y += 24f
        canvas.drawText("Total (inc GST)", 300f, y, heading)
        canvas.drawText(invoice.totalIncGst().aud(), 450f, y, heading)
        y += 40f
        canvas.drawText(stockName.take(60), 40f, y, body)
        if (invoice.notes.isNotBlank()) {
            y += 20f
            canvas.drawText(invoice.notes.take(90), 40f, y, body)
        }

        document.finishPage(page)
        FileOutputStream(file).use { document.writeTo(it) }
        document.close()
        return file
    }
}
