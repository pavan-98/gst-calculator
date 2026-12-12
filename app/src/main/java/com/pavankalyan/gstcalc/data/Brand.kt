package com.pavankalyan.gstcalc.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** The business logo and signature printed on bill PDFs, stored as PNG files in app storage. */
object Brand {
    fun logoFile(context: Context) = File(context.filesDir, "brand_logo.png")
    fun signatureFile(context: Context) = File(context.filesDir, "brand_signature.png")

    fun load(file: File): Bitmap? = if (file.exists()) BitmapFactory.decodeFile(file.path) else null

    /**
     * Copies a picked image into [dest], scaled to at most [maxSize] px. When [clearWhite] is set,
     * white paper behind a photographed signature is made transparent.
     */
    fun import(context: Context, uri: Uri, dest: File, maxSize: Int, clearWhite: Boolean): Boolean {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // With inJustDecodeBounds, decodeStream always returns null; only the stream itself can be missing.
        val stream = resolver.openInputStream(uri) ?: return false
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false

        val rotation = try {
            resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        } catch (e: Exception) {
            0
        }
        if (rotation != 0) {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        val longest = max(bmp.width, bmp.height)
        if (longest > maxSize) {
            val f = maxSize.toFloat() / longest
            bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * f).roundToInt().coerceAtLeast(1), (bmp.height * f).roundToInt().coerceAtLeast(1), true)
        }
        if (clearWhite) bmp = clearWhiteBackground(bmp)
        save(bmp, dest)
        return true
    }

    fun save(bmp: Bitmap, dest: File) {
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tmp.renameTo(dest)
    }

    private fun clearWhiteBackground(src: Bitmap): Bitmap {
        val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            if (lum > 200) px[i] = 0
            else if (lum > 140) {
                val a = ((200 - lum) * 255 / 60).coerceIn(0, 255)
                px[i] = (a shl 24) or (c and 0x00FFFFFF)
            }
        }
        bmp.setPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return bmp
    }
}
