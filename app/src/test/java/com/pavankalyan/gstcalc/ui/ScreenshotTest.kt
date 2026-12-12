package com.pavankalyan.gstcalc.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.BillItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal

/** Renders each screen and saves PNGs to app/build/screens so the UI can be checked without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("build/screens").apply { mkdirs() }

    /** Draws the app window (or the top-most window, e.g. a bottom sheet) into a PNG. */
    private fun save(name: String, root: Boolean = true) {
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        val views = windowViews()
        val view = if (root) views.first() else views.last()
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun windowViews(): List<View> {
        val wmg = Class.forName("android.view.WindowManagerGlobal")
        val instance = wmg.getMethod("getInstance").invoke(null)
        val field = wmg.getDeclaredField("mViews").apply { isAccessible = true }
        return (field.get(instance) as List<View>).filter { it.width > 0 && it.height > 0 }
    }

    private fun tab(label: String) {
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
    }

    @Test
    fun screens() {
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        vm.clearHistory()
        rule.setContent { AppRoot(vm) }

        vm.updateGst { it.copy(amount = "10000") }
        save("01-gst")

        tab("Calculator")
        "1 0 0 0 0 TAX+".split(' ').forEach { vm.calcPress(it) }
        vm.calcPress("M+")
        save("02-calculator")

        tab("Bill")
        vm.saveItem(null, BillItem("USB-C charging cable", qty = BigDecimal(3), price = BigDecimal(199), rate = BigDecimal(18)))
        vm.saveItem(null, BillItem("Packaged tea, 250 g", hsn = "0902", qty = BigDecimal(2), price = BigDecimal(140), rate = BigDecimal(5)))
        vm.saveItem(null, BillItem("Wireless mouse", hsn = "8471", qty = BigDecimal(1), price = BigDecimal(649), rate = BigDecimal(18)))
        save("03-bill")
        vm.saveBill()

        rule.onAllNodesWithText("Add item").onFirst().performClick()
        rule.mainClock.advanceTimeBy(1000)
        save("04-add-item", root = false)
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeBy(1000)

        vm.updateGst { it.copy(amount = "4500", rate = BigDecimal(5), inter = true) }
        vm.saveGstNow()
        tab("History")
        save("05-history")

        vm.showSettings = true
        vm.updateSettings { it.copy(businessName = "Sri Lakshmi Traders", gstin = "36ABCDE1234F1Z5") }
        save("06-settings")
        rule.onNodeWithText("All rights reserved", substring = true).performScrollTo()
        save("06b-settings-about")
        vm.showSettings = false

        vm.updateSettings { it.copy(theme = "dark") }
        tab("GST")
        vm.updateGst { it.copy(addMode = false, amount = "23600", rate = BigDecimal(18), inter = false) }
        save("07-gst-dark")
        tab("Calculator")
        save("08-calculator-dark")
    }
}
