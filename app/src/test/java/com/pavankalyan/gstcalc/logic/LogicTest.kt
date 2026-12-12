package com.pavankalyan.gstcalc.logic

import com.pavankalyan.gstcalc.data.Bill
import com.pavankalyan.gstcalc.data.BillItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class LogicTest {
    private fun bd(s: String) = BigDecimal(s)

    @Test fun indianGrouping() {
        assertEquals("0.00", Money.format(bd("0"), 2))
        assertEquals("999.00", Money.format(bd("999"), 2))
        assertEquals("1,000.00", Money.format(bd("1000"), 2))
        assertEquals("1,00,000.00", Money.format(bd("100000"), 2))
        assertEquals("12,34,56,789.50", Money.format(bd("123456789.5"), 2))
        assertEquals("-1,23,456", Money.format(bd("-123456"), 0))
        assertEquals("12,34,567.5", Money.groupTyped("1234567.5"))
        assertEquals("1,250.5", Money.formatFlexible(bd("1250.50"), 4))
        assertEquals("18%", Money.rateLabel(bd("18.00")))
        assertEquals("0.25%", Money.rateLabel(bd("0.25")))
    }

    @Test fun addAndRemoveGst() {
        val a = Gst.add(bd("10000"), bd("18"))
        assertEquals(0, a.tax.compareTo(bd("1800")))
        assertEquals(0, a.total.compareTo(bd("11800")))
        assertEquals("900.00", Money.format(a.cgst(2)))
        assertEquals("900.00", Money.format(a.sgst(2)))

        val r = Gst.remove(bd("23600"), bd("18"))
        assertEquals("20,000.00", Money.format(r.net))
        assertEquals("3,600.00", Money.format(r.tax))
    }

    @Test fun cgstAndSgstAlwaysAddUp() {
        val r = Gst.add(bd("100.03"), bd("5")) // tax 5.0015 -> 5.00
        assertEquals(0, (r.cgst(2) + r.sgst(2)).compareTo(r.tax.setScale(2, java.math.RoundingMode.HALF_UP)))
        val odd = Gst.add(bd("10.10"), bd("3")) // tax 0.303 -> 0.30 -> 0.15 + 0.15
        assertEquals("0.15", Money.format(odd.cgst(2)))
        assertEquals("0.15", Money.format(odd.sgst(2)))
    }

    @Test fun amountInWords() {
        assertEquals("Rupees One Thousand Seven Hundred Sixty Four Only", Money.inWords(bd("1764")))
        assertEquals("Rupees Twelve Lakh Thirty Four Thousand Five Hundred Sixty Seven and Fifty Paise Only", Money.inWords(bd("1234567.50")))
        assertEquals("Rupees Two Crore Only", Money.inWords(bd("20000000")))
    }

    private fun run(keys: String, start: CalcState = CalcState()): CalcState {
        var s = start
        keys.split(' ').filter { it.isNotEmpty() }.forEach { s = CalcEngine.press(s, it).first }
        return s
    }

    @Test fun calculatorArithmetic() {
        assertEquals("15000", run("1 2 5 0 × 1 2 =").disp)
        assertEquals("6", run("2 + 3 + 1 =").disp)
        assertEquals("10", run("2 + 3 × 2 =").disp) // desk calculators work left to right
        assertEquals("0.5", run("1 ÷ 2 =").disp)
        assertEquals(CalcEngine.ERROR, run("5 ÷ 0 =").disp)
        assertEquals("110", run("1 0 0 + 1 0 % =").disp)
        assertEquals("12", run("1 2 3 ⌫").disp)
        assertEquals("-7", run("7 ±").disp)
        assertEquals("1.5", run(". 5 + 1 =").disp)
    }

    @Test fun calculatorTaxKeys() {
        val plus = run("1 0 0 0 0 TAX+")
        assertEquals("11800", plus.disp)
        assertEquals(0, plus.tax!!.tax.compareTo(bd("1800")))
        val minus = run("2 3 6 0 0 TAX−")
        assertEquals("20000", minus.disp)
        val five = run("1 0 0 TAX+", CalcState(rate = bd("5")))
        assertEquals("105", five.disp)
    }

    @Test fun calculatorMemoryAndGrandTotal() {
        var s = run("1 0 0 M+ 5 0 M+ MR")
        assertEquals("150", s.disp)
        s = run("1 0 + 5 = 2 × 3 =")
        assertEquals("21", run("GT", s).disp)
        assertEquals("0", run("AC GT", s).disp)
    }

    @Test fun billTotalsBySlab() {
        val bill = Bill(
            number = 13, date = 0L, inter = false,
            items = listOf(
                BillItem("USB-C cable", qty = bd("3"), price = bd("199"), rate = bd("18")),
                BillItem("Tea", qty = bd("2"), price = bd("140"), rate = bd("5")),
                BillItem("Mouse", qty = bd("1"), price = bd("649"), rate = bd("18")),
            ),
        )
        val t = bill.totals(roundOff = true, decimals = 2)
        assertEquals(2, t.slabs.size)
        assertEquals("1,526.00", Money.format(t.taxable))
        assertEquals("238.28", Money.format(t.tax))
        assertEquals("1,764.00", Money.format(t.grand))
        assertEquals("-0.28", Money.format(t.roundOff))
    }

    @Test fun inclusiveItemWithDiscount() {
        val item = BillItem("Shoes", qty = bd("1"), price = bd("1180"), discount = bd("0"), rate = bd("18"), inclusive = true)
        assertEquals("1,000.00", Money.format(item.taxable))
        assertEquals("180.00", Money.format(item.tax))
        val disc = BillItem("Bag", qty = bd("2"), price = bd("500"), discount = bd("10"), rate = bd("5"))
        assertEquals("900.00", Money.format(disc.taxable))
        assertEquals("945.00", Money.format(disc.total))
    }
}
