package com.pavankalyan.gstcalc.ui

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.Settings
import com.pavankalyan.gstcalc.logic.Money

@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    fontSize: TextUnit = 15.sp,
    radius: Dp = 14.dp,
) {
    val c = LocalAppColors.current
    val inner = RoundedCornerShape(radius - 3.dp)
    Row(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(c.track)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .then(if (on && !c.dark) Modifier.shadow(1.dp, inner) else Modifier)
                    .clip(inner)
                    .background(if (on) c.segOn else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) c.ink else c.muted, fontWeight = FontWeight.SemiBold, fontSize = fontSize, maxLines = 1)
            }
        }
    }
}

@Composable
fun RateChip(label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 44.dp, fontSize: TextUnit = 15.sp) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .height(height)
            .clip(shape)
            .background(if (on) c.accent else c.card)
            .border(1.dp, if (on) c.accent else c.line, shape)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (on) c.onAccent else c.ink, fontWeight = FontWeight.SemiBold, fontSize = fontSize, maxLines = 1)
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.line, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Text(text, modifier = modifier, color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = if (c.dark) Color(0xFF39414A) else Color(0xFFB8BFC7),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** Returns a function that gives a key click (vibration and/or sound) according to settings. */
@Composable
fun rememberKeyFeedback(settings: Settings): () -> Unit {
    val view = LocalView.current
    return {
        if (settings.vibrate) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (settings.keySound) view.playSoundEffect(SoundEffectConstants.CLICK)
    }
}

/** Shows a typed number with Indian grouping while editing, keeping the cursor in place. */
object IndianGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || raw.startsWith(".")) return TransformedText(text, OffsetMapping.Identity)
        val out = Money.groupTyped(raw)
        val o2t = IntArray(raw.length + 1)
        val t2o = IntArray(out.length + 1)
        var k = 0
        for (j in out.indices) {
            if (out[j] == ',') {
                t2o[j] = k
            } else {
                o2t[k] = j
                t2o[j] = k
                k++
            }
        }
        o2t[raw.length] = out.length
        t2o[out.length] = raw.length
        return TransformedText(
            AnnotatedString(out),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = o2t[offset.coerceIn(0, raw.length)]
                override fun transformedToOriginal(offset: Int) = t2o[offset.coerceIn(0, out.length)]
            },
        )
    }
}

/** Keeps only digits and a single decimal point, with a sensible length limit. */
fun cleanNumberInput(input: String, maxLen: Int = 15): String {
    val sb = StringBuilder()
    var dot = false
    for (ch in input) {
        if (ch.isDigit()) sb.append(ch)
        else if (ch == '.' && !dot) {
            dot = true
            sb.append(ch)
        }
    }
    return sb.toString().take(maxLen)
}

@Composable
fun SummaryRow(label: String, value: String, color: Color, modifier: Modifier = Modifier, bold: Boolean = true) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = color.copy(alpha = 0.85f), fontSize = 14.sp)
        Text(value, color = color, fontSize = 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}
