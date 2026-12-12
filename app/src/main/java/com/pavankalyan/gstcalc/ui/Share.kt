package com.pavankalyan.gstcalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.Bill
import com.pavankalyan.gstcalc.data.Settings
import com.pavankalyan.gstcalc.logic.Money
import java.io.File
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
        val file = try {
            BillPdf.write(context, bill, settings)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not create the PDF", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Bill #" + AppViewModel.billNumberText(bill.number))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("", uri)
        context.startActivity(Intent.createChooser(send, "Share bill PDF").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

/** Draws a bill as an A4 tax-invoice style PDF. */
private object BillPdf {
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

    fun write(context: Context, bill: Bill, s: Settings): File {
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

        // Header
        val business = s.businessName.trim()
        text(business.ifEmpty { "Tax Invoice" }, M, title)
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
            left.getOrNull(i)?.let { text(fit(it, body, 300f), M, body) }
            right.getOrNull(i)?.let { text(it, R, rightP) }
            y += 13f
        }
        y += 4f
        canvas.drawLine(M, y, R, y, line)
        y += 18f

        // Items table
        val cols = floatArrayOf(M, M + 22, 262f, 312f, 352f, 412f, 448f, 510f, R)
        val heads = listOf("#", "Item", "HSN/SAC", "Qty", "Rate", "Disc", "Taxable", "GST", "Amount")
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
        y += 26f
        canvas.drawLine(M, y, R, y, line)
        y += 14f
        text("This is a computer-generated bill.", M, small)
        canvas.drawText("Made with GST Calc", R, y, paint(8.5f, color = grey, align = Paint.Align.RIGHT))

        page?.let { doc.finishPage(it) }
        val dir = File(context.cacheDir, "bills").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "Bill-" + AppViewModel.billNumberText(bill.number) + ".pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
