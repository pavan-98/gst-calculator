package com.pavankalyan.gstcalc.logic

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class TaxInfo(val net: BigDecimal, val tax: BigDecimal, val total: BigDecimal)

data class CalcState(
    val disp: String = "0",
    val acc: BigDecimal? = null,
    val op: String? = null,
    val fresh: Boolean = true,
    val expr: String = "",
    val tax: TaxInfo? = null,
    val mem: BigDecimal = BigDecimal.ZERO,
    val gt: BigDecimal = BigDecimal.ZERO,
    val rate: BigDecimal = BigDecimal(18),
    val inter: Boolean = false,
) {
    val isError: Boolean get() = disp == CalcEngine.ERROR
}

/** A finished calculation worth keeping in history. */
data class CalcEvent(val title: String, val result: BigDecimal)

/** Logic of a desk GST calculator: arithmetic, %, memory, grand total and TAX+/TAX- keys. */
object CalcEngine {
    const val ERROR = "Error"
    private const val MAX_DIGITS = 15
    private val DIV = MathContext(20, RoundingMode.HALF_UP)

    val KEYS = listOf(
        "MC", "MR", "M+", "M−", "GT",
        "TAX+", "TAX−", "%", "±", "⌫",
        "7", "8", "9", "÷", "AC",
        "4", "5", "6", "×", "CE",
        "1", "2", "3", "−", "=",
        "0", "00", ".", "+",
    )

    private fun value(s: CalcState): BigDecimal =
        if (s.isError) BigDecimal.ZERO else Money.parse(s.disp) ?: BigDecimal.ZERO

    private fun calc(a: BigDecimal, b: BigDecimal, op: String): BigDecimal? = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a.multiply(b)
        "÷" -> if (b.signum() == 0) null else a.divide(b, DIV)
        else -> b
    }

    private fun clean(n: BigDecimal?): String {
        if (n == null) return ERROR
        var r = n.round(MathContext(MAX_DIGITS, RoundingMode.HALF_UP))
        if (r.signum() == 0) return "0"
        r = r.stripTrailingZeros()
        if (r.scale() < 0) r = r.setScale(0)
        return r.toPlainString()
    }

    private fun fmt(n: BigDecimal) = Money.formatFlexible(n, 4)

    fun press(state: CalcState, key: String): Pair<CalcState, CalcEvent?> {
        var s = state
        var event: CalcEvent? = null
        when {
            key == "00" || (key.length == 1 && key[0].isDigit()) -> {
                s = if (s.fresh || s.disp == "0" || s.isError) {
                    s.copy(disp = if (key == "00") "0" else key)
                } else if (s.disp.count { it.isDigit() } + key.length <= MAX_DIGITS) {
                    s.copy(disp = s.disp + key)
                } else s
                s = s.copy(fresh = false, tax = null)
            }
            key == "." -> {
                s = if (s.fresh || s.isError) s.copy(disp = "0.")
                else if (!s.disp.contains('.')) s.copy(disp = s.disp + ".") else s
                s = s.copy(fresh = false)
            }
            key in listOf("+", "−", "×", "÷") -> {
                if (s.isError) return Pair(s, null)
                var acc = s.acc
                var disp = s.disp
                if (s.op != null && !s.fresh && acc != null) {
                    val r = calc(acc, value(s), s.op!!)
                    if (r == null) return Pair(s.copy(disp = ERROR, acc = null, op = null, fresh = true), null)
                    acc = r
                    disp = clean(r)
                } else if (s.op == null || acc == null) {
                    acc = value(s)
                }
                s = s.copy(acc = acc, disp = disp, op = key, fresh = true, expr = fmt(acc) + " " + key, tax = null)
            }
            key == "=" -> {
                val acc = s.acc
                val op = s.op
                if (op != null && acc != null) {
                    val b = value(s)
                    val r = calc(acc, b, op)
                    val title = fmt(acc) + " " + op + " " + fmt(b) + " ="
                    s = s.copy(expr = title, disp = clean(r), op = null, acc = null, fresh = true)
                    if (r != null) {
                        s = s.copy(gt = s.gt + r)
                        event = CalcEvent(title, r)
                    }
                }
            }
            key == "%" -> {
                val acc = s.acc
                val b = if ((s.op == "+" || s.op == "−") && acc != null) {
                    acc.multiply(value(s)).divide(Money.HUNDRED, DIV)
                } else value(s).divide(Money.HUNDRED, DIV)
                s = s.copy(disp = clean(b), fresh = false)
            }
            key == "TAX+" || key == "TAX−" -> {
                val acc = s.acc
                val op = s.op
                val v = if (op != null && acc != null && !s.fresh) calc(acc, value(s), op) ?: BigDecimal.ZERO else value(s)
                val title: String
                val shown: BigDecimal
                val res: GstResult
                if (key == "TAX+") {
                    res = Gst.add(v, s.rate)
                    shown = res.total.setScale(2, RoundingMode.HALF_UP)
                    title = fmt(v) + " + GST " + Money.rateLabel(s.rate)
                } else {
                    res = Gst.remove(v, s.rate)
                    shown = res.net.setScale(2, RoundingMode.HALF_UP)
                    title = fmt(v) + " − GST " + Money.rateLabel(s.rate)
                }
                s = s.copy(
                    disp = clean(shown), expr = title, tax = TaxInfo(res.net, res.tax, res.total),
                    op = null, acc = null, fresh = true,
                )
                event = CalcEvent(title, shown)
            }
            key == "±" -> if (s.disp != "0" && !s.isError) {
                s = s.copy(disp = if (s.disp.startsWith("-")) s.disp.substring(1) else "-" + s.disp)
            }
            key == "⌫" -> if (!s.fresh && !s.isError) {
                var d = if (s.disp.length > 1) s.disp.dropLast(1) else "0"
                if (d == "-" || d.isEmpty()) d = "0"
                s = s.copy(disp = d)
            }
            key == "AC" -> s = s.copy(disp = "0", acc = null, op = null, fresh = true, expr = "", tax = null, gt = BigDecimal.ZERO)
            key == "CE" -> s = s.copy(disp = "0", fresh = true)
            key == "MC" -> s = s.copy(mem = BigDecimal.ZERO)
            key == "MR" -> s = s.copy(disp = clean(s.mem), fresh = true)
            key == "M+" -> s = s.copy(mem = s.mem + value(s), fresh = true)
            key == "M−" -> s = s.copy(mem = s.mem - value(s), fresh = true)
            key == "GT" -> s = s.copy(disp = clean(s.gt), fresh = true)
        }
        return Pair(s, event)
    }

    fun displayText(s: CalcState): String = if (s.isError || s.disp.contains('E')) s.disp else Money.groupTyped(s.disp)
}
