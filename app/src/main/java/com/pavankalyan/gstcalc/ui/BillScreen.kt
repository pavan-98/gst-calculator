package com.pavankalyan.gstcalc.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.BillItem
import com.pavankalyan.gstcalc.logic.Gst
import com.pavankalyan.gstcalc.logic.Money
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BillScreen(vm: AppViewModel) {
    val c = LocalAppColors.current
    val b = vm.bill
    val s = vm.settings
    val d = s.decimals
    val context = LocalContext.current
    val totals = b.totals(s.roundOff, d)
    var editing by remember { mutableStateOf<Int?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) Share.savePdf(context, uri, vm.bill, vm.settings)
    }
    val dateText = remember(b.date) { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(b.date)) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bill #" + AppViewModel.billNumberText(b.number), color = c.ink, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(dateText, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.height(36.dp).clip(shape).border(1.dp, c.inputLine, shape).background(c.card)
                    .clickable(role = Role.Button) { vm.newBill() }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text("New bill", color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
        Segmented(
            options = listOf("Within state (CGST + SGST)", "Inter-state (IGST)"),
            selected = if (b.inter) 1 else 0,
            onSelect = { vm.setBillInter(it == 1) },
            modifier = Modifier.fillMaxWidth(), height = 36.dp, fontSize = 12.sp, radius = 12.dp,
        )

        if (b.items.isEmpty()) {
            AppCard(padding = PaddingValues(18.dp)) {
                Text("No items yet", color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    "Add items with their quantity, price and GST rate. The bill works out CGST, SGST or IGST for each slab and can be shared as a PDF.",
                    color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        b.items.forEachIndexed { i, it ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.line, shape)
                    .clickable(role = Role.Button, onClickLabel = "Edit item") { editing = i; sheetOpen = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(it.name.ifBlank { "Item ${i + 1}" }, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val disc = if (it.discount.signum() != 0) " · −" + Money.rateLabel(it.discount) else ""
                    val incl = if (it.inclusive) " incl." else ""
                    Text(
                        Money.formatFlexible(it.qty, 3) + " × ₹" + Money.format(it.price, d) + disc + " · GST " + Money.rateLabel(it.rate) + incl,
                        color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(start = 10.dp)) {
                    Text("₹" + Money.format(it.total, d), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("GST ₹" + Money.format(it.tax, d), color = c.muted, fontSize = 12.sp)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(46.dp)
                .drawBehind {
                    drawRoundRect(
                        color = c.muted, cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                    )
                }
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { editing = null; sheetOpen = true },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add item", color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }

        if (b.items.isNotEmpty()) {
            AppCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
                Text("Tax summary by slab", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SlabRow("Rate", "Taxable", "GST", "Total", header = true)
                totals.slabs.forEach { sl ->
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                    SlabRow(Money.rateLabel(sl.rate), "₹" + Money.format(sl.taxable, d), "₹" + Money.format(sl.tax, d), "₹" + Money.format(sl.taxable + sl.tax, d))
                }
                val taxR = totals.tax.setScale(d, RoundingMode.HALF_UP)
                val cg = taxR.divide(Money.TWO, d, RoundingMode.HALF_UP)
                Text(
                    if (b.inter) "Charged as IGST ₹" + Money.format(taxR, d)
                    else "Split as CGST ₹" + Money.format(cg, d) + " + SGST ₹" + Money.format(taxR - cg, d),
                    color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryRow("Taxable value", "₹" + Money.format(totals.taxable, d), c.ink)
                    SummaryRow("Total GST", "₹" + Money.format(totals.tax, d), c.ink)
                    if (s.roundOff) {
                        val ro = totals.roundOff
                        SummaryRow("Round off", (if (ro.signum() < 0) "−₹" else "+₹") + Money.format(ro.abs(), d), c.ink)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Grand total", color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("₹" + Money.format(totals.grand, d), color = c.accent, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                    }
                    Text(Money.inWords(totals.grand), color = c.muted, fontSize = 12.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shape = RoundedCornerShape(14.dp)
                Box(
                    Modifier.weight(1f).height(48.dp).clip(shape).background(c.card).border(1.dp, c.inputLine, shape)
                        .clickable(role = Role.Button) {
                            vm.saveBill()
                            Toast.makeText(context, "Bill saved to history", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("Save bill", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                Row(
                    Modifier.weight(1f).height(48.dp).clip(shape).background(c.card).border(1.dp, c.inputLine, shape)
                        .clickable(role = Role.Button) {
                            val saved = vm.saveBill()
                            savePdf.launch(Share.pdfName(saved))
                        },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, tint = c.ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PDF", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    Modifier.weight(1f).height(48.dp).clip(shape).background(c.accent)
                        .clickable(role = Role.Button) {
                            val saved = vm.saveBill()
                            Share.billPdf(context, saved, vm.settings)
                        },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", color = c.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (sheetOpen) {
        val idx = editing
        ItemSheet(
            initial = idx?.let { b.items.getOrNull(it) },
            defaultRate = s.defaultRateValue,
            itemNumber = (idx ?: b.items.size) + 1,
            decimals = d,
            onDismiss = { sheetOpen = false },
            onSave = { item -> vm.saveItem(idx, item); sheetOpen = false },
            onDelete = if (idx != null) ({ vm.removeItem(idx); sheetOpen = false }) else null,
        )
    }
}

@Composable
private fun SlabRow(rate: String, taxable: String, gst: String, total: String, header: Boolean = false) {
    val c = LocalAppColors.current
    val color = if (header) c.muted else c.ink
    val size = if (header) 12.sp else 13.sp
    val weight = if (header) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(rate, color = color, fontSize = size, fontWeight = if (header) weight else FontWeight.SemiBold, modifier = Modifier.weight(0.2f))
        Text(taxable, color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.weight(0.3f))
        Text(gst, color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.weight(0.25f))
        Text(total, color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.weight(0.3f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemSheet(
    initial: BillItem?,
    defaultRate: BigDecimal,
    itemNumber: Int,
    decimals: Int,
    onDismiss: () -> Unit,
    onSave: (BillItem) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var hsn by rememberSaveable { mutableStateOf(initial?.hsn ?: "") }
    var qty by rememberSaveable { mutableStateOf(initial?.qty?.let { Money.plain(it) } ?: "1") }
    var price by rememberSaveable { mutableStateOf(initial?.price?.let { Money.plain(it) } ?: "") }
    var disc by rememberSaveable { mutableStateOf(initial?.discount?.let { if (it.signum() == 0) "" else Money.plain(it) } ?: "") }
    val startRate = initial?.rate ?: defaultRate
    val startIsStd = Gst.RATES.any { it.compareTo(startRate) == 0 }
    var rate by rememberSaveable { mutableStateOf(Money.plain(startRate)) }
    var otherRate by rememberSaveable { mutableStateOf(!startIsStd) }
    var incl by rememberSaveable { mutableStateOf(initial?.inclusive ?: false) }

    val item = BillItem(
        name = name.trim().ifEmpty { "Item $itemNumber" }, hsn = hsn.trim(),
        qty = Money.parse(qty) ?: BigDecimal.ZERO, price = Money.parse(price) ?: BigDecimal.ZERO,
        discount = (Money.parse(disc) ?: BigDecimal.ZERO).min(Money.HUNDRED), rate = Money.parse(rate) ?: BigDecimal.ZERO,
        inclusive = incl,
    )
    val valid = item.qty.signum() > 0 && item.price.signum() > 0

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent, unfocusedBorderColor = c.inputLine, focusedLabelColor = c.accent,
        unfocusedLabelColor = c.muted, cursorColor = c.accent, focusedTextColor = c.ink, unfocusedTextColor = c.ink,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = c.card) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (initial == null) "Add item" else "Edit item", color = c.ink, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(80) }, label = { Text("Item name") }, singleLine = true,
                placeholder = { Text("Item $itemNumber") }, shape = RoundedCornerShape(12.dp), colors = fieldColors,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hsn, onValueChange = { v -> hsn = v.filter { it.isLetterOrDigit() }.take(8) },
                    label = { Text("HSN / SAC") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                )
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    StepButton(Icons.Outlined.Remove, "Decrease quantity") {
                        val q = (Money.parse(qty) ?: BigDecimal.ONE) - BigDecimal.ONE
                        qty = Money.plain(q.max(BigDecimal.ONE))
                    }
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = cleanNumberInput(it, 9) }, label = { Text("Qty") }, singleLine = true,
                        shape = RoundedCornerShape(12.dp), colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    )
                    StepButton(Icons.Outlined.Add, "Increase quantity") {
                        val q = (Money.parse(qty) ?: BigDecimal.ZERO) + BigDecimal.ONE
                        qty = Money.plain(q)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = price, onValueChange = { price = cleanNumberInput(it, 12) }, label = { Text("Unit price (₹)") },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors, visualTransformation = IndianGrouping,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = disc, onValueChange = { disc = cleanNumberInput(it, 5) }, label = { Text("Discount (%)") },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                )
            }
            SectionLabel("GST rate")
            val labels = Gst.RATES.map { Money.rateLabel(it) } + "Other"
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                labels.chunked(4).forEachIndexed { row, chunk ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunk.forEachIndexed { col, label ->
                            val i = row * 4 + col
                            val isOther = i == Gst.RATES.size
                            val on = if (isOther) otherRate else !otherRate && (Money.parse(rate)?.compareTo(Gst.RATES[i]) == 0)
                            RateChip(label, on, onClick = {
                                if (isOther) otherRate = true else { otherRate = false; rate = Money.plain(Gst.RATES[i]) }
                            }, modifier = Modifier.weight(1f), height = 42.dp, fontSize = 13.sp)
                        }
                        repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (otherRate) {
                OutlinedTextField(
                    value = rate, onValueChange = { rate = cleanNumberInput(it, 6) }, label = { Text("GST rate (%)") },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Price already includes GST", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                AppSwitch(incl, { incl = it })
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.soft).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Taxable ₹" + Money.format(item.taxable, decimals) + " · GST ₹" + Money.format(item.tax, decimals), color = c.onSoft, fontSize = 12.sp)
                    Text("Line total", color = c.onSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("₹" + Money.format(item.total, decimals), color = c.onSoft, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val shape = RoundedCornerShape(14.dp)
                if (onDelete != null) {
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(shape).border(1.dp, c.inputLine, shape)
                            .clickable(role = Role.Button) { onDelete() },
                        contentAlignment = Alignment.Center,
                    ) { Text("Delete", color = c.danger, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
                Box(
                    Modifier.weight(2f).height(52.dp).clip(shape).background(if (valid) c.accent else c.track)
                        .clickable(enabled = valid, role = Role.Button) { onSave(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (initial == null) "Add to bill" else "Update item",
                        color = if (valid) c.onAccent else c.muted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (!valid) {
                Text("Enter a quantity and a unit price to add the item.", color = c.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c.track).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = c.ink, modifier = Modifier.size(18.dp)) }
}
