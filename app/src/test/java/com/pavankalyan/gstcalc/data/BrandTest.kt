package com.pavankalyan.gstcalc.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BrandTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun sourceImage(w: Int, h: Int, format: Bitmap.CompressFormat, name: String): Uri {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        for (x in w / 4 until w * 3 / 4) for (y in h / 3 until h * 2 / 3) bmp.setPixel(x, y, Color.BLACK)
        val f = File(context.cacheDir, name)
        f.outputStream().use { bmp.compress(format, 95, it) }
        return Uri.fromFile(f)
    }

    @Test
    fun importsAndScalesLogo() {
        val dest = Brand.logoFile(context)
        assertTrue(Brand.import(context, sourceImage(2000, 1000, Bitmap.CompressFormat.JPEG, "logo.jpg"), dest, 800, false))
        val out = Brand.load(dest)!!
        assertEquals(800, out.width)
        assertEquals(400, out.height)
    }

    @Test
    fun signaturePhotoLosesWhitePaper() {
        val dest = Brand.signatureFile(context)
        assertTrue(Brand.import(context, sourceImage(600, 300, Bitmap.CompressFormat.PNG, "sign.png"), dest, 900, true))
        val out = Brand.load(dest)!!
        assertEquals(0, Color.alpha(out.getPixel(2, 2)))
        assertEquals(255, Color.alpha(out.getPixel(out.width / 2, out.height / 2)))
    }

    @Test
    fun rejectsNonImage() {
        val f = File(context.cacheDir, "notes.txt").apply { writeText("not an image") }
        assertTrue(!Brand.import(context, Uri.fromFile(f), File(context.filesDir, "x.png"), 800, false))
    }
}
