package com.pavankalyan.gstcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.logic.CalcEngine
import com.pavankalyan.gstcalc.logic.Money
import java.math.BigDecimal
import java.math.RoundingMode

private enum class KeyKind { DIGIT, OP, TAX, MEM, CLR }

private fun kindOf(k: String) = when (k) {
    "MC", "MR", "M+", "M−", "GT" -> KeyKind.MEM
    "TAX+", "TAX−", "=" -> KeyKind.TAX
    "AC", "CE" -> KeyKind.CLR
    "%", "±", "⌫", "÷", "×", "−", "+" -> KeyKind.OP
    else -> KeyKind.DIGIT
}

private val keyNames = mapOf(
    "⌫" to "Backspace", "±" to "Change sign", "÷" to "Divide", "×" to "Multiply", "−" to "Minus", "+" to "Plus",
    "=" to "Equals", "TAX+" to "Add GST", "TAX−" to "Remove GST", "GT" to "Grand total", "AC" to "All clear",
    "CE" to "Clear entry", "." to "Decimal point", "MC" to "Memory clear", "MR" to "Memory recall",
    "M+" to "Memory add", "M−" to "Memory subtract", "%" to "Percent",
)

private val CALC_RATES = listOf("0.25", "3", "5", "18", "40").map { BigDecimal(it) }

@Composable
fun CalcScreen(vm: AppViewModel) {
    val c = LocalAppColors.current
    val s = vm.calc
    val feedback = rememberKeyFeedback(vm.settings)
    val press: (String) -> Unit = { k -> feedback(); vm.calcPress(k) }
    val d = vm.settings.decimals

    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Display
        val disp = CalcEngine.displayText(s)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.lcd)
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "Display $disp" },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Indicator("RATE " + Money.rateLabel(s.rate))
                Indicator(if (s.inter) "IGST" else "CGST+SGST")
                if (s.mem.signum() != 0) Indicator("M")
                if (s.gt.signum() != 0) Indicator("GT")
                Spacer(Modifier.weight(1f))
                Indicator(s.op ?: "", alpha = 0.75f)
            }
            Text(
                s.expr, color = c.lcdInk.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().heightIn(min = 18.dp),
            )
            Text(
                disp, color = c.lcdInk, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold,
                fontSize = when {
                    disp.length <= 11 -> 46.sp
                    disp.length <= 14 -> 38.sp
                    disp.length <= 18 -> 30.sp
                    else -> 24.sp
                },
                maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
            val t = s.tax
            val info = when {
                t == null -> ""
                s.inter -> "Net ₹" + Money.format(t.net, d) + " · IGST ₹" + Money.format(t.tax, d)
                else -> {
                    val tax = t.tax.setScale(d, RoundingMode.HALF_UP)
                    val cg = tax.divide(Money.TWO, d, RoundingMode.HALF_UP)
                    "Net ₹" + Money.format(t.net, d) + " · CGST ₹" + Money.format(cg, d) + " · SGST ₹" + Money.format(tax - cg, d)
                }
            }
            Text(
                info, color = c.lcdInk.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().heightIn(min = 16.dp),
            )
        }

        // Rate strip
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CALC_RATES.forEach { r ->
                RateChip(
                    Money.rateLabel(r), s.rate.compareTo(r) == 0, onClick = { feedback(); vm.calcSetRate(r) },
                    modifier = Modifier.weight(1f), height = 38.dp, fontSize = 13.sp,
                )
            }
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.width(92.dp).height(38.dp).clip(shape).background(c.card).border(1.dp, c.line, shape)
                    .clickable(role = Role.Switch) { feedback(); vm.calcToggleInter() },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (s.inter) "IGST" else "CGST+SGST", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Keypad: 4 full rows, then two rows sharing a tall "=" key.
        val keys = CalcEngine.KEYS
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 4) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until 5) {
                        val k = keys[row * 5 + col]
                        CalcKey(k, Modifier.weight(1f).fillMaxHeight(), press)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().weight(2f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(4f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1", "2", "3", "−").forEach { CalcKey(it, Modifier.weight(1f).fillMaxHeight(), press) }
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("0", "00", ".", "+").forEach { CalcKey(it, Modifier.weight(1f).fillMaxHeight(), press) }
                    }
                }
                CalcKey("=", Modifier.weight(1f).fillMaxHeight(), press)
            }
        }
    }
}

@Composable
private fun Indicator(text: String, alpha: Float = 1f) {
    val c = LocalAppColors.current
    Text(text, color = c.lcdInk.copy(alpha = alpha), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
}

@Composable
private fun CalcKey(k: String, modifier: Modifier, onPress: (String) -> Unit) {
    val c = LocalAppColors.current
    val kind = kindOf(k)
    val (bg, fg, border) = when (kind) {
        KeyKind.DIGIT -> Triple(c.digitBg, c.ink, c.line)
        KeyKind.OP -> Triple(c.opBg, c.opFg, c.opBg)
        KeyKind.TAX -> Triple(c.accent, c.onAccent, c.accent)
        KeyKind.MEM -> Triple(c.memBg, c.memFg, Color.Transparent)
        KeyKind.CLR -> Triple(c.clrBg, c.clrFg, c.clrBg)
    }
    val shape = RoundedCornerShape(if (kind == KeyKind.MEM) 14.dp else 18.dp)
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClickLabel = keyNames[k] ?: k) { onPress(k) }
            .semantics { contentDescription = keyNames[k] ?: k },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            k, color = fg,
            fontFamily = if (kind == KeyKind.DIGIT) SpaceGrotesk else null,
            fontSize = when {
                kind == KeyKind.MEM -> 14.sp
                kind == KeyKind.TAX && k != "=" -> 15.sp
                kind == KeyKind.CLR -> 17.sp
                else -> 24.sp
            },
            fontWeight = if (kind == KeyKind.DIGIT) FontWeight.Medium else FontWeight.Bold,
        )
    }
}
