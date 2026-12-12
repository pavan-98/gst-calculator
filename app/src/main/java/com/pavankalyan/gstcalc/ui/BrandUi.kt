package com.pavankalyan.gstcalc.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A settings row showing a small preview of the logo or signature. */
@Composable
fun BrandRow(label: String, image: ImageBitmap?, emptyText: String, showDivider: Boolean, onClick: () -> Unit) {
    val c = LocalAppColors.current
    if (showDivider) Box(Modifier.fillMaxWidth().padding(start = 14.dp).height(1.dp).background(c.line))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (image != null) {
            Box(
                Modifier.height(44.dp).width(96.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                    .border(1.dp, c.line, RoundedCornerShape(8.dp)).padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(image, contentDescription = "$label preview", contentScale = ContentScale.Fit)
            }
        } else {
            Text(emptyText, color = c.muted, fontSize = 14.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
    }
}

/** A simple list of actions in a dialog. */
@Composable
fun ActionDialog(title: String, actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit, destructiveLast: Boolean = false) {
    val c = LocalAppColors.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                actions.forEachIndexed { i, (label, action) ->
                    val danger = destructiveLast && i == actions.lastIndex
                    Text(
                        label, color = if (danger) c.danger else c.ink, fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { action() }.padding(vertical = 14.dp, horizontal = 4.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.accent) } },
        containerColor = c.card, titleContentColor = c.ink,
    )
}

/** A pad to sign on with a finger. Returns the signature cropped, in black ink on a transparent background. */
@Composable
fun SignaturePadDialog(onDismiss: () -> Unit, onSave: (Bitmap) -> Unit) {
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { 3.dp.toPx() }
    var strokes by remember { mutableStateOf(listOf<List<Offset>>()) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Draw your signature", color = c.ink, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Sign inside the box with your finger. It is printed above \"Authorised signatory\" on your bills.", color = c.muted, fontSize = 13.sp)
            Box(
                Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                    .border(1.dp, c.inputLine, RoundedCornerShape(14.dp))
                    .onSizeChanged { size = it }
                    .pointerInput(Unit) {
                        // Raw pointer tracking: a stroke starts exactly where the finger lands, with no drag threshold.
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            strokes = strokes + listOf(listOf(down.position, down.position + Offset(0.5f, 0.5f)))
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                val last = strokes.last()
                                strokes = strokes.dropLast(1) + listOf(last + change.position)
                                if (!change.pressed) break
                            }
                        }
                    },
            ) {
                if (strokes.isEmpty()) {
                    Text("Sign here", color = Color(0xFFB8BFC7), fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = 40.dp).fillMaxWidth().height(1.dp).background(Color(0xFFDCE0E4)))
                Canvas(Modifier.matchParentSize()) {
                    strokes.forEach { pts ->
                        if (pts.isEmpty()) return@forEach
                        val path = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, Color(0xFF12151C), style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { strokes = emptyList() }, enabled = strokes.isNotEmpty()) { Text("Clear", color = if (strokes.isNotEmpty()) c.ink else c.muted) }
                Box(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel", color = c.ink) }
                val canSave = strokes.isNotEmpty() && size.width > 0
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (canSave) c.accent else c.track)
                        .clickable(enabled = canSave, role = Role.Button) {
                            renderSignature(strokes, size, strokeWidthPx)?.let(onSave)
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Save", color = if (canSave) c.onAccent else c.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
            }
        }
    }
}

private fun renderSignature(strokes: List<List<Offset>>, size: IntSize, strokeWidth: Float): Bitmap? {
    val pts = strokes.flatten()
    if (pts.isEmpty() || size.width <= 0 || size.height <= 0) return null
    val pad = strokeWidth * 2
    val minX = max(0f, pts.minOf { it.x } - pad)
    val minY = max(0f, pts.minOf { it.y } - pad)
    val maxX = min(size.width.toFloat(), pts.maxOf { it.x } + pad)
    val maxY = min(size.height.toFloat(), pts.maxOf { it.y } + pad)
    val w = (maxX - minX).roundToInt().coerceAtLeast(1)
    val h = (maxY - minY).roundToInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.rgb(18, 21, 28)
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { s ->
        if (s.isEmpty()) return@forEach
        val path = android.graphics.Path()
        path.moveTo(s[0].x - minX, s[0].y - minY)
        s.drop(1).forEach { path.lineTo(it.x - minX, it.y - minY) }
        canvas.drawPath(path, paint)
    }
    return bmp
}
