package com.chaijunction.app.util

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import androidx.core.content.FileProvider
import com.chaijunction.app.data.db.dao.SaleLineDetails
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.db.entities.SaleEntity
import java.io.File
import java.io.FileOutputStream

/**
 * Spec Phase 4 / B1-5 — Generate a printable A4 PDF for a saved bill.
 *
 * Writes to the app-private external Downloads folder via [Context.getExternalFilesDir]:
 *   /Android/data/<package>/files/Download/ChaiJunction/<billNumber>.pdf
 *
 * Spec wording is "Downloads/KiranaDukaan/<billNumber>.pdf" but writing to the public Downloads
 * directory requires either WRITE_EXTERNAL_STORAGE (deprecated post-API 28) or the Storage Access
 * Framework (a separate UX). Using app-specific external storage avoids any runtime permission and
 * still surfaces in most file-managers; the Share intent (B1-5 follow-up) lets the user move the
 * PDF anywhere they want.
 */
object PdfBuilder {

    private const val PAGE_WIDTH = 595      // A4 portrait points at 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val LINE_HEIGHT = 16f

    data class BillPdfData(
        val sale: SaleEntity,
        val lines: List<SaleLineDetails>,
        val customer: CustomerEntity?,
        val shopName: String,
        val gstNumber: String
    )

    /**
     * Builds the PDF and returns the [File]. Caller can pass that file to a `Share` intent (Phase 4
     * follow-up) using [shareableUri] to obtain a content:// URI.
     */
    fun buildBillPdf(context: Context, data: BillPdfData): File {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            textSize = 18f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD
        }
        val subtitlePaint = Paint().apply { textSize = 11f; isAntiAlias = true }
        val bodyPaint = Paint().apply { textSize = 11f; isAntiAlias = true }
        val boldBody = Paint().apply {
            textSize = 11f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD
        }
        val rightAlign = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldBody).apply { textAlign = Paint.Align.RIGHT }

        var y = MARGIN + 20f

        // ---- Header ----
        canvas.drawText(data.shopName.ifBlank { "ChaiJunction" }, MARGIN, y, titlePaint); y += LINE_HEIGHT * 1.4f
        if (data.gstNumber.isNotBlank()) {
            canvas.drawText("GSTIN: ${data.gstNumber}", MARGIN, y, subtitlePaint); y += LINE_HEIGHT
        }
        canvas.drawText("Tax Invoice", MARGIN, y, boldBody); y += LINE_HEIGHT

        // ---- Bill meta ----
        canvas.drawText("Bill #: ${data.sale.billNumber}", MARGIN, y, bodyPaint)
        canvas.drawText(FormatUtils.formatDateTime(data.sale.date), PAGE_WIDTH - MARGIN, y, rightAlign)
        y += LINE_HEIGHT
        if (data.customer != null) {
            canvas.drawText("Customer: ${data.customer.name}", MARGIN, y, bodyPaint); y += LINE_HEIGHT
            if (data.customer.phone.isNotBlank()) {
                canvas.drawText("Phone: ${data.customer.phone}", MARGIN, y, bodyPaint); y += LINE_HEIGHT
            }
        } else {
            canvas.drawText("Customer: Walk-in", MARGIN, y, bodyPaint); y += LINE_HEIGHT
        }
        y += LINE_HEIGHT * 0.5f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, bodyPaint); y += LINE_HEIGHT

        // ---- Table header ----
        val colItem = MARGIN
        val colQty = MARGIN + 280f
        val colPrice = MARGIN + 360f
        val colGst = MARGIN + 430f
        val colTotal = PAGE_WIDTH - MARGIN
        canvas.drawText("Item", colItem, y, boldBody)
        canvas.drawText("Qty", colQty, y, boldBody)
        canvas.drawText("Price", colPrice, y, boldBody)
        canvas.drawText("GST%", colGst, y, boldBody)
        canvas.drawText("Total", colTotal, y, rightBold)
        y += LINE_HEIGHT
        canvas.drawLine(MARGIN, y - 4f, PAGE_WIDTH - MARGIN, y - 4f, bodyPaint)

        // ---- Lines ----
        var subtotal = 0.0
        var gstSum = 0.0
        for (line in data.lines) {
            val net = line.qty * line.sellingPrice
            val gst = net * (line.gstRate / 100.0)
            subtotal += net
            gstSum += gst
            val name = "${line.itemName} — ${line.variantLabel}"
            canvas.drawText(truncate(name, 38), colItem, y, bodyPaint)
            canvas.drawText("${"%.2f".format(line.qty)} ${line.unit}", colQty, y, bodyPaint)
            canvas.drawText(FormatUtils.formatCurrency(line.sellingPrice), colPrice, y, bodyPaint)
            canvas.drawText("${"%.0f".format(line.gstRate)}%", colGst, y, bodyPaint)
            canvas.drawText(FormatUtils.formatCurrency(net + gst), colTotal, y, rightAlign)
            y += LINE_HEIGHT
        }

        y += LINE_HEIGHT * 0.5f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, bodyPaint); y += LINE_HEIGHT

        // ---- Totals ----
        canvas.drawText("Subtotal", colPrice, y, bodyPaint)
        canvas.drawText(FormatUtils.formatCurrency(subtotal), colTotal, y, rightAlign); y += LINE_HEIGHT
        canvas.drawText("GST", colPrice, y, bodyPaint)
        canvas.drawText(FormatUtils.formatCurrency(gstSum), colTotal, y, rightAlign); y += LINE_HEIGHT
        if (data.sale.discount > 0.0) {
            canvas.drawText("Discount", colPrice, y, bodyPaint)
            canvas.drawText("- ${FormatUtils.formatCurrency(data.sale.discount)}", colTotal, y, rightAlign)
            y += LINE_HEIGHT
        }
        canvas.drawText("Grand Total", colPrice, y, boldBody)
        canvas.drawText(FormatUtils.formatCurrency(data.sale.total), colTotal, y, rightBold); y += LINE_HEIGHT * 1.5f

        if (data.sale.isUdhaar) {
            canvas.drawText("** Udhaar / on credit **", MARGIN, y, boldBody); y += LINE_HEIGHT
        }

        // ---- Footer ----
        val footerY = PAGE_HEIGHT - MARGIN
        canvas.drawText("Thank you — generated by ChaiJunction", MARGIN, footerY, subtitlePaint)

        document.finishPage(page)

        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "ChaiJunction")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "${data.sale.billNumber}.pdf")
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    /** Wraps the saved bill file in a content:// URI suitable for `Intent.ACTION_SEND`. */
    fun shareableUri(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private fun truncate(s: String, max: Int): String =
        if (s.length <= max) s else s.take(max - 1) + "…"
}
