package com.pavankalyan.gstcalc.data

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Keeps settings in SharedPreferences and history (including saved bills) in a JSON file. */
class Repository(context: Context) {
    private val prefs = context.getSharedPreferences("gstcalc", Context.MODE_PRIVATE)
    private val historyFile = File(context.filesDir, "history.json")

    fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            theme = prefs.getString("theme", d.theme) ?: d.theme,
            defaultRate = prefs.getString("defaultRate", d.defaultRate) ?: d.defaultRate,
            defaultInter = prefs.getBoolean("defaultInter", d.defaultInter),
            decimals = prefs.getInt("decimals", d.decimals),
            roundOff = prefs.getBoolean("roundOff", d.roundOff),
            keySound = prefs.getBoolean("keySound", d.keySound),
            vibrate = prefs.getBoolean("vibrate", d.vibrate),
            businessName = prefs.getString("businessName", "") ?: "",
            gstin = prefs.getString("gstin", "") ?: "",
            address = prefs.getString("address", "") ?: "",
            signOnBills = prefs.getBoolean("signOnBills", d.signOnBills),
        )
    }

    fun saveSettings(s: Settings) {
        prefs.edit()
            .putString("theme", s.theme).putString("defaultRate", s.defaultRate)
            .putBoolean("defaultInter", s.defaultInter).putInt("decimals", s.decimals)
            .putBoolean("roundOff", s.roundOff).putBoolean("keySound", s.keySound)
            .putBoolean("vibrate", s.vibrate).putString("businessName", s.businessName)
            .putString("gstin", s.gstin).putString("address", s.address)
            .putBoolean("signOnBills", s.signOnBills)
            .apply()
    }

    var nextBillNumber: Int
        get() = prefs.getInt("nextBillNumber", 1)
        set(v) = prefs.edit().putInt("nextBillNumber", v).apply()

    fun loadHistory(): List<HistoryEntry> = try {
        if (!historyFile.exists()) emptyList() else {
            val arr = JSONArray(historyFile.readText())
            (0 until arr.length()).map { HistoryEntry.fromJson(arr.getJSONObject(it)) }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(historyFile.parentFile, "history.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(historyFile)
    }
}
