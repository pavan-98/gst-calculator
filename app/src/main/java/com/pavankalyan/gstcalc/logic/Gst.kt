package com.pavankalyan.gstcalc.logic

import java.math.BigDecimal
import java.math.RoundingMode

data class GstResult(val net: BigDecimal, val tax: BigDecimal, val total: BigDecimal) {
    /** CGST share rounded to [decimals]; SGST takes the remainder so the two always add up. */
    fun cgst(decimals: Int): BigDecimal {
        val t = tax.setScale(decimals, RoundingMode.HALF_UP)
        return t.divide(Money.TWO, decimals, RoundingMode.HALF_UP)
    }

    fun sgst(decimals: Int): BigDecimal = tax.setScale(decimals, RoundingMode.HALF_UP) - cgst(decimals)
}

object Gst {
    /** The GST slabs in force since 22 September 2025. */
    val RATES: List<BigDecimal> = listOf("0", "0.25", "3", "5", "18", "40").map { BigDecimal(it) }

    fun add(amount: BigDecimal, rate: BigDecimal): GstResult {
        val tax = amount.multiply(rate).divide(Money.HUNDRED, 10, RoundingMode.HALF_UP)
        return GstResult(amount, tax, amount + tax)
    }

    fun remove(total: BigDecimal, rate: BigDecimal): GstResult {
        val net = total.multiply(Money.HUNDRED).divide(Money.HUNDRED + rate, 10, RoundingMode.HALF_UP)
        return GstResult(net, total - net, total)
    }
}
