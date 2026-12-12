package com.pavankalyan.gstcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.GstState
import com.pavankalyan.gstcalc.logic.Gst
import com.pavankalyan.gstcalc.logic.GstResult
import com.pavankalyan.gstcalc.logic.Money
import java.math.BigDecimal

@Composable
fun GstScreen(vm: AppViewModel) {
    val c = LocalAppColors.current
    val g = vm.gst
    val d = vm.settings.decimals
    val context = LocalContext.current
    val result = g.result() ?: GstResult(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Segmented(
            options = listOf("Add GST", "Remove GST"),
            selected = if (g.addMode) 0 else 1,
            onSelect = { i -> vm.updateGst { it.copy(addMode = i == 0) } },
            modifier = Modifier.fillMaxWidth(),
        )

        AppCard(padding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(if (g.addMode) "Amount (excluding GST)" else "Amount (including GST)", Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(c.track)
                        .clickable(role = Role.Button) { vm.clearGst() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) { Text("Clear", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("₹", color = c.muted, fontSize = 34.sp, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = g.amount,
                    onValueChange = { v -> vm.updateGst { it.copy(amount = cleanNumberInput(v)) } },
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 34.sp, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = IndianGrouping,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    decorationBox = { inner ->
                        Box {
                            if (g.amount.isEmpty()) {
                                Text("0", color = c.muted.copy(alpha = 0.6f), fontSize = 34.sp, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold)
                            }
                            inner()
                        }
                    },
                )
            }
        }

        SectionLabel("GST rate")
        RateGrid(g, onPick = { r -> vm.updateGst { it.copy(rate = r, custom = false) } }, onCustom = { vm.updateGst { it.copy(custom = true) } })
        if (g.custom) {
            AppCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Custom rate", color = c.muted, fontSize = 13.sp)
                    BasicTextField(
                        value = g.customRate,
                        onValueChange = { v -> vm.updateGst { it.copy(customRate = cleanNumberInput(v, 6)) } },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    Text("%", color = c.ink, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Supply", Modifier.weight(1f))
            Segmented(
                options = listOf("Within state", "Inter-state"),
                selected = if (g.inter) 1 else 0,
                onSelect = { i -> vm.updateGst { it.copy(inter = i == 1) } },
                modifier = Modifier.width(250.dp),
                height = 38.dp, fontSize = 13.sp, radius = 12.dp,
            )
        }

        ResultCard(g, result, d,
            onCopy = { Share.copy(context, gstText(g, result, d)) },
            onToBill = { vm.gstToBill() },
            onShare = { vm.saveGstNow(); Share.text(context, gstText(g, result, d)) },
        )
    }
}

@Composable
private fun RateGrid(g: GstState, onPick: (BigDecimal) -> Unit, onCustom: () -> Unit) {
    val labels = Gst.RATES.map { Money.rateLabel(it) } + "Custom"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.chunked(4).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chunk.forEachIndexed { col, label ->
                    val idx = row * 4 + col
                    val isCustom = idx == Gst.RATES.size
                    val on = if (isCustom) g.custom else !g.custom && g.rate.compareTo(Gst.RATES[idx]) == 0
                    RateChip(label, on, onClick = { if (isCustom) onCustom() else onPick(Gst.RATES[idx]) }, modifier = Modifier.weight(1f))
                }
                repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ResultCard(g: GstState, r: GstResult, d: Int, onCopy: () -> Unit, onToBill: () -> Unit, onShare: () -> Unit) {
    val c = LocalAppColors.current
    val rate = g.effectiveRate
    val half = rate.divide(Money.TWO)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.result).padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        SummaryRow("Net amount", "₹ " + Money.format(r.net, d), c.onResult)
        if (g.inter) {
            SummaryRow("IGST @ " + Money.rateLabel(rate), "₹ " + Money.format(r.tax, d), c.onResult)
        } else {
            SummaryRow("CGST @ " + Money.rateLabel(half), "₹ " + Money.format(r.cgst(d), d), c.onResult)
            SummaryRow("SGST @ " + Money.rateLabel(half), "₹ " + Money.format(r.sgst(d), d), c.onResult)
        }
        SummaryRow("Total GST", "₹ " + Money.format(r.tax, d), c.onResult)
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.resultLine))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Total amount", color = c.onResult.copy(alpha = 0.85f), fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            val total = "₹ " + Money.format(r.total, d)
            Text(
                total, color = c.onResult, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold,
                fontSize = if (total.length > 16) 22.sp else 28.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 1,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
            ResultButton("Copy", Icons.Outlined.ContentCopy, false, onCopy, Modifier.weight(1f))
            ResultButton("To bill", Icons.Outlined.Add, false, onToBill, Modifier.weight(1f))
            ResultButton("Share", Icons.Outlined.Share, true, onShare, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ResultButton(label: String, icon: ImageVector, filled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.height(44.dp).clip(shape)
            .background(if (filled) c.onResult else Color.Transparent)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.resultLine, shape))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (filled) c.result else c.onResult
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

fun gstText(g: GstState, r: GstResult, d: Int): String {
    val rate = g.effectiveRate
    val half = rate.divide(Money.TWO)
    val sb = StringBuilder()
    sb.append("GST calculation (").append(if (g.addMode) "GST added" else "GST removed").append(")\n")
    sb.append("Net amount: ₹").append(Money.format(r.net, d)).append('\n')
    if (g.inter) {
        sb.append("IGST @ ").append(Money.rateLabel(rate)).append(": ₹").append(Money.format(r.tax, d)).append('\n')
    } else {
        sb.append("CGST @ ").append(Money.rateLabel(half)).append(": ₹").append(Money.format(r.cgst(d), d)).append('\n')
        sb.append("SGST @ ").append(Money.rateLabel(half)).append(": ₹").append(Money.format(r.sgst(d), d)).append('\n')
    }
    sb.append("Total GST: ₹").append(Money.format(r.tax, d)).append('\n')
    sb.append("Total amount: ₹").append(Money.format(r.total, d))
    return sb.toString()
}
