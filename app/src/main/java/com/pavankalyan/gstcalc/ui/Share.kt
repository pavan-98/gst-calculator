package com.pavankalyan.gstcalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.Bill
import com.pavankalyan.gstcalc.data.Brand
import com.pavankalyan.gstcalc.data.Settings
import com.pavankalyan.gstcalc.logic.Money
import java.io.File
import java.io.OutputStream
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Share {
    fun copy(context: Context, text: String) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText("GST calculation", text))
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }

    fun text(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, "Share calculation"))
    }

    fun billPdf(context: Context, bill: Bill, settings: Settings) {
        if (bill.items.isEmpty()) return
        try {
            val dir = File(context.cacheDir, "bills").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, pdfName(bill))
            file.outputStream().use { BillPdf.render(context, bill, settings, it) }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Bill #" + AppViewModel.billNumberText(bill.number))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri("", uri)
            context.startActivity(Intent.createChooser(send, "Share bill PDF").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Throwable) {
            Log.e("GstCalc", "Share PDF failed", e)
            Toast.makeText(context, "Could not share the PDF: " + (e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
        }
    }

    /** Writes the bill PDF to a file the user picked with the system "save" screen. */
    fun savePdf(context: Context, uri: Uri, bill: Bill, settings: Settings) {
        try {
            val out = context.contentResolver.openOutputStream(uri) ?: error("could not open the file")
            out.use { BillPdf.render(context, bill, settings, it) }
            Toast.makeText(context, "PDF saved", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            Log.e("GstCalc", "Save PDF failed", e)
            Toast.makeText(context, "Could not save the PDF: " + (e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
        }
    }

    fun pdfName(bill: Bill) = "Bill-" + AppViewModel.billNumberText(bill.number) + ".pdf"
}

/** Draws a bill as an A4 tax-invoice style PDF. */
internal object BillPdf {
    private const val W = 595
    private const val H = 842
    private const val M = 36f
    private const val R = W - M

    private val accent = Color.rgb(15, 123, 95)
    private val ink = Color.rgb(18, 21, 28)
    private val grey = Color.rgb(91, 100, 112)
    private val lineGrey = Color.rgb(220, 224, 228)

    private fun paint(size: Float, bold: Boolean = false, color: Int = ink, align: Paint.Align = Paint.Align.LEFT) = Paint().apply {
        isAntiAlias = true
        textSize = size
        this.color = color
        textAlign = align
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun fit(text: String, p: Paint, width: Float): String {
        if (p.measureText(text) <= width) return text
        val n = p.breakText(text, true, width - p.measureText("…"), null)
        return text.take(n) + "…"
    }

    fun render(context: Context, bill: Bill, s: Settings, out: OutputStream) {
        val d = s.decimals
        val totals = bill.totals(s.roundOff, d)
        val doc = PdfDocument()
        var pageNo = 0
        var page: PdfDocument.Page? = null
        lateinit var canvas: Canvas
        var y = M

        val title = paint(18f, bold = true)
        val body = paint(9.5f)
        val bodyBold = paint(9.5f, bold = true)
        val small = paint(8.5f, color = grey)
        val line = Paint().apply { color = lineGrey; strokeWidth = 0.8f }
        val fill = Paint().apply { color = Color.rgb(241, 243, 245) }

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            y = M
        }

        fun text(t: String, x: Float, p: Paint) = canvas.drawText(t, x, y, p)

        newPage()

        // Header: optional logo, business name and details on the left; bill details on the right.
        val logo = Brand.load(Brand.logoFile(context))
        val top = y - 13f
        var textX = M
        var logoBottom = top
        if (logo != null && logo.width > 0 && logo.height > 0) {
            val h = 52f
            val w = minOf(150f, h * logo.width / logo.height)
            val lh = w * logo.height / logo.width
            canvas.drawBitmap(logo, null, RectF(M, top, M + w, top + lh), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            textX = M + w + 12f
            logoBottom = top + lh
        }
        val business = s.businessName.trim()
        text(fit(business.ifEmpty { "Tax Invoice" }, title, 330f - textX + M), textX, title)
        text("TAX INVOICE", R, paint(10f, bold = true, color = accent, align = Paint.Align.RIGHT))
        y += 16f
        val left = mutableListOf<String>()
        s.address.trim().lines().filter { it.isNotBlank() }.forEach { left.add(it.trim()) }
        if (s.gstin.isNotBlank()) left.add("GSTIN: " + s.gstin.trim().uppercase())
        val dateText = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(bill.date))
        val right = listOf(
            "Bill no: " + AppViewModel.billNumberText(bill.number),
            "Date: $dateText",
            "Supply: " + if (bill.inter) "Inter-state (IGST)" else "Within state (CGST + SGST)",
        )
        val rightP = paint(9.5f, align = Paint.Align.RIGHT)
        for (i in 0 until maxOf(left.size, right.size)) {
            left.getOrNull(i)?.let { text(fit(it, body, 330f - textX + M), textX, body) }
            right.getOrNull(i)?.let { text(it, R, rightP) }
            y += 13f
        }
        y = maxOf(y, logoBottom + 8f)
        y += 4f
        canvas.drawLine(M, y, R, y, line)
        y += 18f

        // Items table
        // Column edges: one more edge than there are columns (9 columns -> 10 edges).
        val cols = floatArrayOf(M, M + 20, 204f, 254f, 292f, 354f, 390f, 456f, 492f, R)
        val heads = listOf("#", "Item", "HSN/SAC", "Qty", "Rate", "Disc", "Taxable", "GST", "Amount")
        check(cols.size == heads.size + 1)
        fun rightAt(i: Int) = cols[i + 1] - 3
        fun drawHeader() {
            canvas.drawRect(M, y - 12f, R, y + 6f, fill)
            heads.forEachIndexed { i, h ->
                if (i <= 2) text(h, cols[i] + 3, bodyBold)
                else canvas.drawText(h, rightAt(i), y, paint(9.5f, bold = true, align = Paint.Align.RIGHT))
            }
            y += 20f
        }
        drawHeader()
        val rightBody = paint(9.5f, align = Paint.Align.RIGHT)
        bill.items.forEachIndexed { idx, it ->
            if (y > H - 60) {
                newPage()
                drawHeader()
            }
            text((idx + 1).toString(), cols[0] + 3, body)
            text(fit(it.name, body, cols[2] - cols[1] - 6), cols[1] + 3, body)
            text(fit(it.hsn, body, cols[3] - cols[2] - 6), cols[2] + 3, body)
            canvas.drawText(Money.formatFlexible(it.qty, 3), rightAt(3), y, rightBody)
            canvas.drawText(Money.format(it.price, d), rightAt(4), y, rightBody)
            canvas.drawText(if (it.discount.signum() == 0) "-" else Money.rateLabel(it.discount), rightAt(5), y, rightBody)
            canvas.drawText(Money.format(it.taxable, d), rightAt(6), y, rightBody)
            canvas.drawText(Money.rateLabel(it.rate), rightAt(7), y, rightBody)
            canvas.drawText(Money.format(it.total, d), rightAt(8), y, rightBody)
            y += 6f
            canvas.drawLine(M, y, R, y, line)
            y += 13f
        }
        if (bill.items.any { it.inclusive }) {
            text("Prices of some items already included GST; their taxable value was worked back from the price.", M, small)
            y += 12f
        }

        // Slab summary + totals need about 200pt
        val needed = 70f + totals.slabs.size * 16f + 120f
        if (y + needed > H - M) newPage()
        y += 10f
        text("Tax summary", M, bodyBold)
        y += 14f
        val sCols = if (bill.inter) listOf("Rate", "Taxable", "IGST", "Total tax") else listOf("Rate", "Taxable", "CGST", "SGST", "Total tax")
        val sx = if (bill.inter) floatArrayOf(M, 140f, 220f, 300f) else floatArrayOf(M, 140f, 210f, 280f, 350f)
        canvas.drawRect(M, y - 12f, sx.last() + 6f, y + 6f, fill)
        sCols.forEachIndexed { i, h ->
            if (i == 0) text(h, M + 3, bodyBold) else canvas.drawText(h, sx[i] + 2, y, paint(9.5f, bold = true, align = Paint.Align.RIGHT))
        }
        y += 20f
        totals.slabs.forEach { sl ->
            val taxR = sl.tax.setScale(d, RoundingMode.HALF_UP)
            val cg = taxR.divide(Money.TWO, d, RoundingMode.HALF_UP)
            val values = if (bill.inter) listOf(Money.format(sl.taxable, d), Money.format(taxR, d), Money.format(taxR, d))
            else listOf(Money.format(sl.taxable, d), Money.format(cg, d), Money.format(taxR - cg, d), Money.format(taxR, d))
            text(Money.rateLabel(sl.rate), M + 3, body)
            values.forEachIndexed { i, v -> canvas.drawText(v, sx[i + 1] + 2, y, rightBody) }
            y += 16f
        }

        // Totals block on the right
        y += 8f
        val taxR = totals.tax.setScale(d, RoundingMode.HALF_UP)
        val cg = taxR.divide(Money.TWO, d, RoundingMode.HALF_UP)
        val rows = mutableListOf("Taxable value" to Money.format(totals.taxable, d))
        if (bill.inter) rows.add("IGST" to Money.format(taxR, d))
        else {
            rows.add("CGST" to Money.format(cg, d))
            rows.add("SGST" to Money.format(taxR - cg, d))
        }
        if (s.roundOff) rows.add("Round off" to (if (totals.roundOff.signum() < 0) "-" else "+") + Money.format(totals.roundOff.abs(), d))
        val labelX = R - 200f
        rows.forEach { (k, v) ->
            text(k, labelX, body)
            canvas.drawText("₹ $v", R, y, rightBody)
            y += 15f
        }
        canvas.drawLine(labelX, y - 8f, R, y - 8f, line)
        y += 8f
        text("Grand total", labelX, paint(12f, bold = true))
        canvas.drawText("₹ " + Money.format(totals.grand, d), R, y, paint(13f, bold = true, color = accent, align = Paint.Align.RIGHT))
        y += 22f
        text(fit(Money.inWords(totals.grand), body, R - M), M, paint(9.5f, bold = true))
        y += 16f

        // Signature block on the right
        val signature = if (s.signOnBills) Brand.load(Brand.signatureFile(context)) else null
        if (signature != null || s.businessName.isNotBlank()) {
            if (y + 100f > H - M) newPage()
            val blockX = R - 170f
            y += 12f
            if (s.businessName.isNotBlank()) {
                text(fit("For " + s.businessName.trim(), body, 170f), blockX, paint(9.5f, bold = true))
            }
            y += 6f
            if (signature != null && signature.width > 0 && signature.height > 0) {
                val maxW = 160f
                val maxH = 46f
                val scale = minOf(maxW / signature.width, maxH / signature.height)
                val w = signature.width * scale
                val h = signature.height * scale
                canvas.drawBitmap(signature, null, RectF(blockX, y, blockX + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                y += h + 4f
            } else {
                y += 40f
            }
            canvas.drawLine(blockX, y, R, y, line)
            y += 12f
            text("Authorised signatory", blockX, small)
            y += 8f
        }

        y += 18f
        canvas.drawLine(M, y, R, y, line)
        y += 14f
        text("This is a computer-generated bill.", M, small)
        canvas.drawText("Made with GST Calc", R, y, paint(8.5f, color = grey, align = Paint.Align.RIGHT))

        page?.let { doc.finishPage(it) }
        try {
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }
}
