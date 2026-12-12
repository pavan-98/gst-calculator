package com.pavankalyan.gstcalc.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.BuildConfig
import com.pavankalyan.gstcalc.data.AppViewModel
import com.pavankalyan.gstcalc.data.Brand
import com.pavankalyan.gstcalc.logic.Gst
import com.pavankalyan.gstcalc.logic.Money

const val DEVELOPER_NAME = "Pavan Kalyan Neerukonda"
const val COPYRIGHT_YEAR = "2026"

private val GSTIN_RE = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

private sealed interface Editor {
    data object Rate : Editor
    data object Supply : Editor
    data object Decimals : Editor
    data class Text(val key: String, val title: String, val initial: String) : Editor
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val c = LocalAppColors.current
    val s = vm.settings
    var editor by remember { mutableStateOf<Editor?>(null) }
    val context = LocalContext.current
    var brandMenu by remember { mutableStateOf<String?>(null) }
    var showPad by remember { mutableStateOf(false) }
    val version = vm.brandVersion
    val logo = remember(version) { Brand.load(Brand.logoFile(context))?.asImageBitmap() }
    val signature = remember(version) { Brand.load(Brand.signatureFile(context))?.asImageBitmap() }
    val failed = { ok: Boolean -> if (!ok) Toast.makeText(context, "Could not read that image", Toast.LENGTH_SHORT).show() }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setLogo(uri, failed)
    }
    val pickSignature = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setSignatureImage(uri, failed)
    }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.showSettings = false }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.ink)
            }
            Text("Settings", color = c.ink, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Group("Appearance")
            Segmented(
                options = listOf("System", "Light", "Dark"),
                selected = when (s.theme) { "light" -> 1; "dark" -> 2; else -> 0 },
                onSelect = { i -> vm.updateSettings { it.copy(theme = listOf("system", "light", "dark")[i]) } },
                modifier = Modifier.fillMaxWidth(), height = 40.dp, fontSize = 14.sp,
            )

            Group("Defaults")
            ListCard {
                ValueRow("Default GST rate", Money.rateLabel(s.defaultRateValue), first = true) { editor = Editor.Rate }
                ValueRow("Default supply", if (s.defaultInter) "Inter-state" else "Within state") { editor = Editor.Supply }
                ValueRow("Decimal places", s.decimals.toString()) { editor = Editor.Decimals }
                SwitchRow("Round off bill totals", s.roundOff) { v -> vm.updateSettings { it.copy(roundOff = v) } }
            }

            Group("Calculator")
            ListCard {
                SwitchRow("Key sound", s.keySound, first = true) { v -> vm.updateSettings { it.copy(keySound = v) } }
                SwitchRow("Vibrate on key press", s.vibrate) { v -> vm.updateSettings { it.copy(vibrate = v) } }
            }

            Group("Business details on bills")
            ListCard {
                ValueRow("Business name", s.businessName.ifBlank { "Not set" }, first = true) {
                    editor = Editor.Text("businessName", "Business name", s.businessName)
                }
                ValueRow("GSTIN", s.gstin.ifBlank { "Not set" }) { editor = Editor.Text("gstin", "GSTIN", s.gstin) }
                ValueRow("Address & phone", s.address.ifBlank { "Not set" }.lines().first()) {
                    editor = Editor.Text("address", "Address & phone", s.address)
                }
                BrandRow("Logo", logo, "Add", showDivider = true) {
                    if (logo == null) pickLogo.launch(imageOnly) else brandMenu = "logo"
                }
                BrandRow("Signature", signature, "Add", showDivider = true) { brandMenu = "signature" }
                if (signature != null) {
                    SwitchRow("Sign bills", s.signOnBills) { v -> vm.updateSettings { it.copy(signOnBills = v) } }
                }
            }

            Group("About")
            ListCard {
                InfoRow("App", "GST Calc " + BuildConfig.VERSION_NAME, first = true)
                InfoRow("Developed by", DEVELOPER_NAME)
            }
            Text(
                "© $COPYRIGHT_YEAR $DEVELOPER_NAME. All rights reserved.",
                color = c.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Text(
                "Works offline · No ads, no tracking",
                color = c.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    when (brandMenu) {
        "logo" -> ActionDialog(
            "Logo",
            listOf(
                "Choose a different image" to { brandMenu = null; pickLogo.launch(imageOnly) },
                "Remove logo" to { brandMenu = null; vm.removeLogo() },
            ),
            onDismiss = { brandMenu = null }, destructiveLast = true,
        )
        "signature" -> ActionDialog(
            "Signature",
            buildList {
                add("Draw signature" to { brandMenu = null; showPad = true })
                add("Choose a photo of your signature" to { brandMenu = null; pickSignature.launch(imageOnly) })
                if (signature != null) add("Remove signature" to { brandMenu = null; vm.removeSignature() })
            },
            onDismiss = { brandMenu = null }, destructiveLast = signature != null,
        )
    }
    if (showPad) {
        SignaturePadDialog(onDismiss = { showPad = false }) { bmp ->
            vm.setSignatureDrawing(bmp)
            showPad = false
        }
    }

    when (val e = editor) {
        Editor.Rate -> RateDialog(s.defaultRate, onDismiss = { editor = null }) { r ->
            vm.updateSettings { it.copy(defaultRate = r) }
            editor = null
        }
        Editor.Supply -> ChoiceDialog(
            "Default supply", listOf("Within state", "Inter-state"), if (s.defaultInter) 1 else 0, { editor = null },
        ) { i -> vm.updateSettings { it.copy(defaultInter = i == 1) }; editor = null }
        Editor.Decimals -> ChoiceDialog(
            "Decimal places", listOf("0", "1", "2", "3"), s.decimals, { editor = null },
        ) { i -> vm.updateSettings { it.copy(decimals = i) }; editor = null }
        is Editor.Text -> TextDialog(e, onDismiss = { editor = null }) { value ->
            vm.updateSettings {
                when (e.key) {
                    "businessName" -> it.copy(businessName = value)
                    "gstin" -> it.copy(gstin = value)
                    else -> it.copy(address = value)
                }
            }
            editor = null
        }
        null -> {}
    }
}

@Composable
private fun Group(title: String) {
    val c = LocalAppColors.current
    Text(
        title.uppercase(), color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun ListCard(content: @Composable () -> Unit) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.line, shape)) { content() }
}

@Composable
private fun Divider(show: Boolean) {
    val c = LocalAppColors.current
    if (show) Box(Modifier.fillMaxWidth().padding(start = 14.dp).height(1.dp).background(c.line))
}

@Composable
private fun ValueRow(label: String, value: String, first: Boolean = false, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Divider(!first)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = c.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, first: Boolean = false, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Divider(!first)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .selectable(selected = checked, role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        AppSwitch(checked, onChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String, first: Boolean = false) {
    val c = LocalAppColors.current
    Divider(!first)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = c.muted, fontSize = 14.sp, textAlign = TextAlign.End)
    }
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val c = LocalAppColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { i, o ->
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).selectable(selected = i == selected, role = Role.RadioButton) { onPick(i) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = c.accent))
                        Text(o, color = c.ink, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = c.accent) } },
        containerColor = c.card, titleContentColor = c.ink,
    )
}

@Composable
private fun RateDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val c = LocalAppColors.current
    val std = Gst.RATES.map { Money.plain(it) }
    var custom by remember { mutableStateOf(if (current in std) "" else current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Default GST rate") },
        text = {
            Column {
                std.forEach { r ->
                    val on = r == current && custom.isEmpty()
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).selectable(selected = on, role = Role.RadioButton) { onSave(r) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = on, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = c.accent))
                        Text("$r%", color = c.ink, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                OutlinedTextField(
                    value = custom, onValueChange = { custom = cleanNumberInput(it, 6) }, singleLine = true,
                    label = { Text("Other rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, focusedLabelColor = c.accent, cursorColor = c.accent),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { Money.parse(custom)?.let { onSave(Money.plain(it)) } ?: onDismiss() }) {
                Text(if (custom.isNotEmpty()) "Save" else "Close", color = c.accent)
            }
        },
        containerColor = c.card, titleContentColor = c.ink,
    )
}

@Composable
private fun TextDialog(e: Editor.Text, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val c = LocalAppColors.current
    var value by remember { mutableStateOf(e.initial) }
    val isGstin = e.key == "gstin"
    val multi = e.key == "address"
    val v = value.trim()
    val error = isGstin && v.isNotEmpty() && !GSTIN_RE.matches(v)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(e.title) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = if (isGstin) it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15) else it.take(if (multi) 200 else 60) },
                    singleLine = !multi, minLines = if (multi) 3 else 1, isError = error,
                    keyboardOptions = KeyboardOptions(capitalization = if (isGstin) KeyboardCapitalization.Characters else KeyboardCapitalization.Words),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, cursorColor = c.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        error -> "A GSTIN has 15 characters, like 29ABCDE1234F1Z5."
                        isGstin -> "Printed on your bill PDFs. Leave empty to hide it."
                        else -> "Printed at the top of your bill PDFs."
                    },
                    color = if (error) c.danger else c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = { TextButton(enabled = !error, onClick = { onSave(v) }) { Text("Save", color = if (error) c.muted else c.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.ink) } },
        containerColor = c.card, titleContentColor = c.ink,
    )
}
