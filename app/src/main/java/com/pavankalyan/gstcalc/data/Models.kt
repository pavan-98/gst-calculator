package com.pavankalyan.gstcalc.data

import com.pavankalyan.gstcalc.logic.Money
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

data class Settings(
    val theme: String = "system",
    val defaultRate: String = "18",
    val defaultInter: Boolean = false,
    val decimals: Int = 2,
    val roundOff: Boolean = true,
    val keySound: Boolean = false,
    val vibrate: Boolean = true,
    val businessName: String = "",
    val gstin: String = "",
    val address: String = "",
    val signOnBills: Boolean = true,
) {
    val defaultRateValue: BigDecimal get() = Money.parse(defaultRate) ?: BigDecimal(18)
}

data class BillItem(
    val name: String,
    val hsn: String = "",
    val qty: BigDecimal = BigDecimal.ONE,
    val price: BigDecimal = BigDecimal.ZERO,
    val discount: BigDecimal = BigDecimal.ZERO,
    val rate: BigDecimal = BigDecimal(18),
    val inclusive: Boolean = false,
) {
    val gross: BigDecimal
        get() = qty.multiply(price).multiply(Money.HUNDRED - discount).divide(Money.HUNDRED, 10, RoundingMode.HALF_UP)
    val taxable: BigDecimal
        get() = if (inclusive) gross.multiply(Money.HUNDRED).divide(Money.HUNDRED + rate, 10, RoundingMode.HALF_UP) else gross
    val tax: BigDecimal
        get() = if (inclusive) gross - taxable else taxable.multiply(rate).divide(Money.HUNDRED, 10, RoundingMode.HALF_UP)
    val total: BigDecimal get() = taxable + tax

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("hsn", hsn).put("qty", qty.toPlainString()).put("price", price.toPlainString())
        .put("discount", discount.toPlainString()).put("rate", rate.toPlainString()).put("inclusive", inclusive)

    companion object {
        fun fromJson(o: JSONObject) = BillItem(
            name = o.optString("name"), hsn = o.optString("hsn"),
            qty = BigDecimal(o.optString("qty", "1")), price = BigDecimal(o.optString("price", "0")),
            discount = BigDecimal(o.optString("discount", "0")), rate = BigDecimal(o.optString("rate", "18")),
            inclusive = o.optBoolean("inclusive"),
        )
    }
}

data class Slab(val rate: BigDecimal, val taxable: BigDecimal, val tax: BigDecimal)

data class BillTotals(
    val slabs: List<Slab>,
    val taxable: BigDecimal,
    val tax: BigDecimal,
    val exact: BigDecimal,
    val roundOff: BigDecimal,
    val grand: BigDecimal,
)

data class Bill(
    val number: Int,
    val date: Long,
    val inter: Boolean,
    val items: List<BillItem> = emptyList(),
    val savedEntryId: Long? = null,
) {
    fun totals(roundOff: Boolean, decimals: Int): BillTotals {
        val slabs = items.groupBy { it.rate.stripTrailingZeros() }
            .map { (rate, list) ->
                Slab(rate, list.fold(BigDecimal.ZERO) { a, i -> a + i.taxable }, list.fold(BigDecimal.ZERO) { a, i -> a + i.tax })
            }
            .sortedBy { it.rate }
        val taxable = slabs.fold(BigDecimal.ZERO) { a, s -> a + s.taxable }
        val tax = slabs.fold(BigDecimal.ZERO) { a, s -> a + s.tax }
        val exact = (taxable + tax).setScale(decimals, RoundingMode.HALF_UP)
        val grand = if (roundOff) exact.setScale(0, RoundingMode.HALF_UP).setScale(decimals) else exact
        return BillTotals(slabs, taxable, tax, exact, grand - exact, grand)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("number", number).put("date", date).put("inter", inter)
        .put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject, entryId: Long?): Bill {
            val arr = o.optJSONArray("items") ?: JSONArray()
            return Bill(
                number = o.optInt("number", 1), date = o.optLong("date", System.currentTimeMillis()),
                inter = o.optBoolean("inter"),
                items = (0 until arr.length()).map { BillItem.fromJson(arr.getJSONObject(it)) },
                savedEntryId = entryId,
            )
        }
    }
}

object EntryType {
    const val GST = "gst"
    const val CALC = "calc"
    const val BILL = "bill"
}

data class HistoryEntry(
    val id: Long,
    val type: String,
    val time: Long,
    val title: String,
    val subtitle: String,
    val amount: BigDecimal,
    val payload: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("type", type).put("time", time).put("title", title)
        .put("subtitle", subtitle).put("amount", amount.toPlainString()).put("payload", payload)

    companion object {
        fun fromJson(o: JSONObject) = HistoryEntry(
            id = o.getLong("id"), type = o.getString("type"), time = o.getLong("time"),
            title = o.optString("title"), subtitle = o.optString("subtitle"),
            amount = BigDecimal(o.optString("amount", "0")), payload = o.optString("payload", "{}"),
        )
    }
}
