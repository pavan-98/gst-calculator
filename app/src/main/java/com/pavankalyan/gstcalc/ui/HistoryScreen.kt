package com.pavankalyan.gstcalc.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.EntryType
import com.pavankalyan.gstcalc.data.HistoryEntry
import com.pavankalyan.gstcalc.logic.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val FILTERS = listOf("All", "GST", "Calculator", "Bills")

private sealed interface Row2 {
    data class Header(val title: String) : Row2
    data class Item(val entry: HistoryEntry, val first: Boolean, val last: Boolean) : Row2
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(vm: AppViewModel) {
    val c = LocalAppColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var toDelete by remember { mutableStateOf<HistoryEntry?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val d = vm.settings.decimals
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.ENGLISH) }
    val dayFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH) }

    val type = when (filter) {
        "GST" -> EntryType.GST
        "Calculator" -> EntryType.CALC
        "Bills" -> EntryType.BILL
        else -> null
    }
    val q = query.trim().lowercase().replace(",", "")
    val list = vm.history.filter { e ->
        (type == null || e.type == type) &&
            (q.isEmpty() || e.title.lowercase().replace(",", "").contains(q) || Money.plain(e.amount).contains(q))
    }
    val rows = remember(list) {
        val out = ArrayList<Row2>()
        val today = Calendar.getInstance()
        fun dayKey(t: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = t }
            val diff = ((startOfDay(today) - startOfDay(cal)) / 86_400_000L).toInt()
            return when (diff) {
                0 -> "Today"
                1 -> "Yesterday"
                else -> dayFmt.format(Date(t))
            }
        }
        val groups = list.groupBy { dayKey(it.time) }
        groups.forEach { (title, entries) ->
            out.add(Row2.Header(title))
            entries.forEachIndexed { i, e -> out.add(Row2.Item(e, i == 0, i == entries.lastIndex)) }
        }
        out
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent, unfocusedBorderColor = c.line, focusedContainerColor = c.card,
        unfocusedContainerColor = c.card, cursorColor = c.accent, focusedTextColor = c.ink, unfocusedTextColor = c.ink,
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
    ) {
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(40) }, singleLine = true,
                placeholder = { Text("Search amount or bill number", color = c.muted) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = c.muted) },
                shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FILTERS.forEach { f ->
                    val on = f == filter
                    val shape = RoundedCornerShape(17.dp)
                    Box(
                        Modifier.height(36.dp).clip(shape).background(if (on) c.ink else c.card)
                            .border(1.dp, if (on) c.ink else c.line, shape)
                            .selectable(selected = on, role = Role.RadioButton) { filter = f }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(f, color = if (on) c.bg else c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        if (rows.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (vm.history.isEmpty()) "Nothing here yet" else "No matches",
                        color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                    )
                    Text(
                        if (vm.history.isEmpty()) "Your GST calculations, calculator results and saved bills will show up here."
                        else "Try a different search or filter.",
                        color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp),
                    )
                }
            }
        }
        items(rows, key = { r -> if (r is Row2.Item) r.entry.id else "h-" + (r as Row2.Header).title }) { r ->
            when (r) {
                is Row2.Header -> Text(
                    r.title.uppercase(), color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                )
                is Row2.Item -> {
                    val e = r.entry
                    val top = if (r.first) 16.dp else 0.dp
                    val bottom = if (r.last) 16.dp else 0.dp
                    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
                    Column(Modifier.fillMaxWidth().clip(shape).background(c.card)) {
                        if (!r.first) Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(c.line))
                        Row(
                            Modifier.fillMaxWidth()
                                .combinedClickable(
                                    role = Role.Button, onClickLabel = "Open",
                                    onLongClickLabel = "Delete", onLongClick = { toDelete = e },
                                ) { vm.open(e) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val (badge, bg, fg) = when (e.type) {
                                EntryType.GST -> Triple("GST", if (c.dark) Color(0xFF173A31) else Color(0xFFE1F0EA), if (c.dark) Color(0xFF7FE0C0) else Color(0xFF0B6650))
                                EntryType.CALC -> Triple("123", if (c.dark) Color(0xFF1D2A4A) else Color(0xFFE6ECFB), if (c.dark) Color(0xFFA9C1FF) else Color(0xFF1F4FD1))
                                else -> Triple("BILL", if (c.dark) Color(0xFF3B2A18) else Color(0xFFFBEBDD), if (c.dark) Color(0xFFFFC58F) else Color(0xFF9A4A0B))
                            }
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
                                Text(badge, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(e.title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(e.subtitle + " · " + timeFmt.format(Date(e.time)).lowercase(), color = c.muted, fontSize = 12.sp, maxLines = 1)
                            }
                            Text("₹" + Money.format(e.amount, d), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
        if (vm.history.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Tap an entry to open it · Long-press to delete", color = c.muted, fontSize = 12.sp)
                    TextButton(onClick = { confirmClear = true }) {
                        Text("Clear history", color = c.danger, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this entry?") },
            text = { Text(e.title) },
            confirmButton = { TextButton(onClick = { vm.delete(e); toDelete = null }) { Text("Delete", color = c.danger) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel", color = c.ink) } },
            containerColor = c.card, titleContentColor = c.ink, textContentColor = c.muted,
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This removes every saved calculation and bill from this phone. It can't be undone.") },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); confirmClear = false }) { Text("Clear", color = c.danger) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = c.ink) } },
            containerColor = c.card, titleContentColor = c.ink, textContentColor = c.muted,
        )
    }
}

private fun startOfDay(cal: Calendar): Long {
    val c = cal.clone() as Calendar
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}
