package com.pavankalyan.gstcalc.logic

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Number helpers that use Indian digit grouping (1,23,45,678.00). */
object Money {
    val HUNDRED: BigDecimal = BigDecimal(100)
    val TWO: BigDecimal = BigDecimal(2)
    val MC: MathContext = MathContext(24, RoundingMode.HALF_UP)

    fun parse(text: String): BigDecimal? {
        val t = text.replace(",", "").trim()
        if (t.isEmpty() || t == "." || t == "-") return null
        return t.toBigDecimalOrNull()
    }

    /** Fixed number of decimals, e.g. format(11800, 2) = "11,800.00". */
    fun format(value: BigDecimal, decimals: Int = 2): String {
        val r = value.setScale(decimals, RoundingMode.HALF_UP)
        val neg = r.signum() < 0
        val parts = r.abs().toPlainString().split('.')
        val whole = groupIndian(parts[0])
        val frac = if (parts.size > 1) "." + parts[1] else ""
        return (if (neg) "-" else "") + whole + frac
    }

    /** Up to [maxDecimals] decimals, trailing zeros dropped: 1250.5 -> "1,250.5". */
    fun formatFlexible(value: BigDecimal, maxDecimals: Int = 4): String {
        var r = value.setScale(maxDecimals, RoundingMode.HALF_UP)
        r = if (r.signum() == 0) BigDecimal.ZERO else r.stripTrailingZeros()
        if (r.scale() < 0) r = r.setScale(0)
        val neg = r.signum() < 0
        val parts = r.abs().toPlainString().split('.')
        val whole = groupIndian(parts[0])
        val frac = if (parts.size > 1) "." + parts[1] else ""
        return (if (neg) "-" else "") + whole + frac
    }

    /** Groups a raw typed number string, keeping exactly what was typed after the point. */
    fun groupTyped(raw: String): String {
        if (raw.isEmpty()) return raw
        val neg = raw.startsWith("-")
        val body = if (neg) raw.substring(1) else raw
        val dot = body.indexOf('.')
        val whole = if (dot >= 0) body.substring(0, dot) else body
        val rest = if (dot >= 0) body.substring(dot) else ""
        return (if (neg) "-" else "") + groupIndian(whole.ifEmpty { "0" }) + rest
    }

    fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        var rest = digits.dropLast(3)
        val groups = ArrayList<String>()
        while (rest.length > 2) {
            groups.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) groups.add(0, rest)
        return groups.joinToString(",") + "," + last3
    }

    fun rateLabel(rate: BigDecimal): String {
        if (rate.signum() == 0) return "0%"
        var r = rate.stripTrailingZeros()
        if (r.scale() < 0) r = r.setScale(0)
        return r.toPlainString() + "%"
    }

    fun plain(value: BigDecimal): String {
        if (value.signum() == 0) return "0"
        var r = value.stripTrailingZeros()
        if (r.scale() < 0) r = r.setScale(0)
        return r.toPlainString()
    }

    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
        "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    )
    private val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

    private fun twoDigits(n: Int): String =
        if (n < 20) ones[n] else (tens[n / 10] + if (n % 10 != 0) " " + ones[n % 10] else "")

    private fun threeDigits(n: Int): String {
        val h = n / 100
        val r = n % 100
        val parts = ArrayList<String>()
        if (h > 0) parts.add(ones[h] + " Hundred")
        if (r > 0) parts.add(twoDigits(r))
        return parts.joinToString(" ")
    }

    /** Amount in words, Indian system: "Rupees One Lakh Twenty Thousand and Fifty Paise Only". */
    fun inWords(amount: BigDecimal): String {
        val r = amount.abs().setScale(2, RoundingMode.HALF_UP)
        var rupees = r.toBigInteger().toLong()
        val paise = r.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        if (rupees == 0L && paise == 0) return "Rupees Zero Only"
        val parts = ArrayList<String>()
        val crore = rupees / 10_000_000
        rupees %= 10_000_000
        val lakh = (rupees / 100_000).toInt()
        rupees %= 100_000
        val thousand = (rupees / 1000).toInt()
        val rest = (rupees % 1000).toInt()
        if (crore > 0) parts.add((if (crore >= 1000) inWordsLong(crore) else threeDigits(crore.toInt())) + " Crore")
        if (lakh > 0) parts.add(twoDigits(lakh) + " Lakh")
        if (thousand > 0) parts.add(twoDigits(thousand) + " Thousand")
        if (rest > 0) parts.add(threeDigits(rest))
        val sb = StringBuilder("Rupees ")
        sb.append(if (parts.isEmpty()) "Zero" else parts.joinToString(" "))
        if (paise > 0) sb.append(" and ").append(twoDigits(paise)).append(" Paise")
        sb.append(" Only")
        return sb.toString()
    }

    private fun inWordsLong(n: Long): String = inWords(BigDecimal(n)).removePrefix("Rupees ").removeSuffix(" Only")
}
