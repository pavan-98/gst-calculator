package com.pavankalyan.gstcalc.data

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pavankalyan.gstcalc.logic.CalcEngine
import com.pavankalyan.gstcalc.logic.CalcState
import com.pavankalyan.gstcalc.logic.Gst
import com.pavankalyan.gstcalc.logic.GstResult
import com.pavankalyan.gstcalc.logic.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.math.BigDecimal

data class GstState(
    val addMode: Boolean = true,
    val amount: String = "",
    val rate: BigDecimal = BigDecimal(18),
    val custom: Boolean = false,
    val customRate: String = "",
    val inter: Boolean = false,
) {
    val effectiveRate: BigDecimal get() = if (custom) Money.parse(customRate) ?: BigDecimal.ZERO else rate

    fun result(): GstResult? {
        val amt = Money.parse(amount) ?: return null
        return if (addMode) Gst.add(amt, effectiveRate) else Gst.remove(amt, effectiveRate)
    }

    fun toJson(): String = JSONObject()
        .put("addMode", addMode).put("amount", amount).put("rate", rate.toPlainString())
        .put("custom", custom).put("customRate", customRate).put("inter", inter).toString()

    companion object {
        fun fromJson(s: String): GstState {
            val o = JSONObject(s)
            return GstState(
                addMode = o.optBoolean("addMode", true), amount = o.optString("amount"),
                rate = BigDecimal(o.optString("rate", "18")), custom = o.optBoolean("custom"),
                customRate = o.optString("customRate"), inter = o.optBoolean("inter"),
            )
        }
    }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)

    var settings by mutableStateOf(repo.loadSettings())
        private set

    val history = mutableStateListOf<HistoryEntry>().apply { addAll(repo.loadHistory()) }

    var gst by mutableStateOf(GstState(rate = settings.defaultRateValue, inter = settings.defaultInter))
        private set

    var calc by mutableStateOf(CalcState(rate = settings.defaultRateValue, inter = settings.defaultInter))
        private set

    var bill by mutableStateOf(Bill(repo.nextBillNumber, System.currentTimeMillis(), settings.defaultInter))
        private set

    /** Tab the UI should switch to (set by actions such as "To bill" or opening a history entry). */
    var requestedTab by mutableStateOf<Int?>(null)

    var showSettings by mutableStateOf(false)

    /** Bumped whenever the logo or signature changes, so their previews reload. */
    var brandVersion by mutableIntStateOf(0)
        private set

    private val appContext = app.applicationContext

    private var gstSaveJob: Job? = null
    private var lastGstEntryId: Long? = null

    // ---------- GST tab ----------

    fun updateGst(block: (GstState) -> GstState) {
        gst = block(gst)
        scheduleGstSave()
    }

    fun clearGst() {
        gstSaveJob?.cancel()
        lastGstEntryId = null
        gst = GstState(rate = settings.defaultRateValue, inter = settings.defaultInter)
    }

    fun onTabLeft() {
        lastGstEntryId = null
    }

    private fun scheduleGstSave() {
        gstSaveJob?.cancel()
        gstSaveJob = viewModelScope.launch {
            delay(1500)
            saveGstNow()
        }
    }

    fun saveGstNow() {
        gstSaveJob?.cancel()
        val g = gst
        val r = g.result() ?: return
        if (r.total.signum() == 0) return
        val payload = g.toJson()
        val top = history.firstOrNull()
        val last = lastGstEntryId
        if (top != null && top.id == last && top.payload == payload) return
        val amt = Money.parse(g.amount) ?: return
        val title = "₹" + Money.formatFlexible(amt, 2) + (if (g.addMode) " + GST " else " − GST ") + Money.rateLabel(g.effectiveRate)
        val subtitle = if (g.inter) "Inter-state" else "Within state"
        val shown = if (g.addMode) r.total else r.net
        if (top != null && top.id == last) {
            history[0] = top.copy(time = System.currentTimeMillis(), title = title, subtitle = subtitle, amount = shown, payload = payload)
        } else {
            val e = HistoryEntry(newId(), EntryType.GST, System.currentTimeMillis(), title, subtitle, shown, payload)
            history.add(0, e)
            lastGstEntryId = e.id
        }
        persistHistory()
    }

    fun gstToBill() {
        val g = gst
        val amt = Money.parse(g.amount) ?: return
        saveGstNow()
        val item = BillItem(
            name = "Item " + (bill.items.size + 1), qty = BigDecimal.ONE, price = amt,
            rate = g.effectiveRate, inclusive = !g.addMode,
        )
        bill = bill.copy(items = bill.items + item, inter = if (bill.items.isEmpty()) g.inter else bill.inter)
        requestedTab = 2
    }

    // ---------- Calculator tab ----------

    fun calcPress(key: String) {
        val (next, event) = CalcEngine.press(calc, key)
        calc = next
        if (event != null) {
            val payload = JSONObject().put("value", event.result.toPlainString()).put("expr", event.title).toString()
            addEntry(HistoryEntry(newId(), EntryType.CALC, System.currentTimeMillis(), event.title, "Calculator", event.result, payload))
        }
    }

    fun calcSetRate(rate: BigDecimal) {
        calc = calc.copy(rate = rate)
    }

    fun calcToggleInter() {
        calc = calc.copy(inter = !calc.inter)
    }

    // ---------- Bill tab ----------

    fun saveItem(index: Int?, item: BillItem) {
        val items = bill.items.toMutableList()
        if (index == null || index !in items.indices) items.add(item) else items[index] = item
        bill = bill.copy(items = items)
    }

    fun removeItem(index: Int) {
        if (index in bill.items.indices) bill = bill.copy(items = bill.items.filterIndexed { i, _ -> i != index })
    }

    fun setBillInter(inter: Boolean) {
        bill = bill.copy(inter = inter)
    }

    /** Saves the bill into history (updating it if it was saved before). */
    fun saveBill(): Bill {
        val b = bill
        if (b.items.isEmpty()) return b
        val totals = b.totals(settings.roundOff, settings.decimals)
        val title = "Bill #" + billNumberText(b.number) + " · " + b.items.size + if (b.items.size == 1) " item" else " items"
        val subtitle = if (b.inter) "Inter-state" else "Within state"
        val payload = b.toJson().toString()
        val existing = history.indexOfFirst { it.id == b.savedEntryId }
        val saved: Bill
        if (existing >= 0) {
            val e = history.removeAt(existing).copy(time = System.currentTimeMillis(), title = title, subtitle = subtitle, amount = totals.grand, payload = payload)
            history.add(0, e)
            saved = b
        } else {
            val e = HistoryEntry(newId(), EntryType.BILL, System.currentTimeMillis(), title, subtitle, totals.grand, payload)
            history.add(0, e)
            saved = b.copy(savedEntryId = e.id)
            if (repo.nextBillNumber <= b.number) repo.nextBillNumber = b.number + 1
        }
        bill = saved
        persistHistory()
        return saved
    }

    fun newBill() {
        bill = Bill(repo.nextBillNumber, System.currentTimeMillis(), settings.defaultInter)
    }

    // ---------- History ----------

    fun open(entry: HistoryEntry) {
        when (entry.type) {
            EntryType.GST -> {
                gstSaveJob?.cancel()
                gst = GstState.fromJson(entry.payload)
                lastGstEntryId = entry.id
                requestedTab = 0
            }
            EntryType.CALC -> {
                val o = JSONObject(entry.payload)
                calc = calc.copy(
                    disp = Money.plain(BigDecimal(o.optString("value", "0"))), expr = o.optString("expr"),
                    acc = null, op = null, fresh = true, tax = null,
                )
                requestedTab = 1
            }
            EntryType.BILL -> {
                bill = Bill.fromJson(JSONObject(entry.payload), entry.id)
                requestedTab = 2
            }
        }
    }

    fun delete(entry: HistoryEntry) {
        history.removeAll { it.id == entry.id }
        if (bill.savedEntryId == entry.id) bill = bill.copy(savedEntryId = null)
        persistHistory()
    }

    fun clearHistory() {
        history.clear()
        bill = bill.copy(savedEntryId = null)
        lastGstEntryId = null
        persistHistory()
    }

    // ---------- Settings ----------

    fun updateSettings(block: (Settings) -> Settings) {
        settings = block(settings)
        repo.saveSettings(settings)
    }

    // ---------- Logo and signature ----------

    fun hasLogo() = Brand.logoFile(appContext).exists()
    fun hasSignature() = Brand.signatureFile(appContext).exists()

    fun setLogo(uri: Uri, onDone: (Boolean) -> Unit) = importBrand(uri, Brand.logoFile(appContext), 800, false, onDone)

    fun setSignatureImage(uri: Uri, onDone: (Boolean) -> Unit) =
        importBrand(uri, Brand.signatureFile(appContext), 900, true, onDone)

    fun setSignatureDrawing(bmp: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            Brand.save(bmp, Brand.signatureFile(appContext))
            launch(Dispatchers.Main) { brandVersion++ }
        }
    }

    fun removeLogo() {
        Brand.logoFile(appContext).delete()
        brandVersion++
    }

    fun removeSignature() {
        Brand.signatureFile(appContext).delete()
        brandVersion++
    }

    private fun importBrand(uri: Uri, dest: java.io.File, max: Int, clearWhite: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                Brand.import(appContext, uri, dest, max, clearWhite)
            } catch (e: Exception) {
                android.util.Log.e("GstCalc", "Image import failed", e)
                false
            }
            launch(Dispatchers.Main) {
                brandVersion++
                onDone(ok)
            }
        }
    }

    // ---------- helpers ----------

    private fun addEntry(e: HistoryEntry) {
        history.add(0, e)
        persistHistory()
    }

    private val writeLock = Mutex()
    private var lastId = 0L
    private fun newId(): Long {
        val now = System.currentTimeMillis()
        lastId = if (now > lastId) now else lastId + 1
        return lastId
    }

    private fun persistHistory() {
        while (history.size > 500) history.removeAt(history.lastIndex)
        val snapshot = history.toList()
        viewModelScope.launch(Dispatchers.IO) { writeLock.withLock { repo.saveHistory(snapshot) } }
    }

    companion object {
        fun billNumberText(n: Int): String = n.toString().padStart(4, '0')
    }
}
