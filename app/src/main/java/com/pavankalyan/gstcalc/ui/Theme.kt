package com.pavankalyan.gstcalc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pavankalyan.gstcalc.R

data class AppColors(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val line: Color,
    val track: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val result: Color,
    val onResult: Color,
    val resultLine: Color,
    val segOn: Color,
    val lcd: Color,
    val lcdInk: Color,
    val digitBg: Color,
    val opBg: Color,
    val opFg: Color,
    val memBg: Color,
    val memFg: Color,
    val clrBg: Color,
    val clrFg: Color,
    val soft: Color,
    val onSoft: Color,
    val danger: Color,
    val inputLine: Color,
)

val LightColors = AppColors(
    dark = false,
    bg = Color(0xFFF5F6F8), card = Color.White, line = Color(0xFFE3E6EA), track = Color(0xFFE9ECEF),
    ink = Color(0xFF12151C), muted = Color(0xFF5B6470), accent = Color(0xFF0F7B5F), onAccent = Color.White,
    result = Color(0xFF0F7B5F), onResult = Color.White, resultLine = Color(0x4DFFFFFF), segOn = Color.White,
    lcd = Color(0xFFE3ECE6), lcdInk = Color(0xFF10261C), digitBg = Color.White,
    opBg = Color(0xFFE1F0EA), opFg = Color(0xFF0F7B5F), memBg = Color(0xFFE9ECEF), memFg = Color(0xFF2E353E),
    clrBg = Color(0xFFFBE7DF), clrFg = Color(0xFFA3370F), soft = Color(0xFFE1F0EA), onSoft = Color(0xFF0B4F3E),
    danger = Color(0xFFA3370F), inputLine = Color(0xFFCDD2D8),
)

val DarkColors = AppColors(
    dark = true,
    bg = Color(0xFF0E1114), card = Color(0xFF171B20), line = Color(0xFF262C33), track = Color(0xFF1C2127),
    ink = Color(0xFFEEF1F4), muted = Color(0xFF9AA4AF), accent = Color(0xFF7FE0C0), onAccent = Color(0xFF062A1F),
    result = Color(0xFF7FE0C0), onResult = Color(0xFF062A1F), resultLine = Color(0x40062A1F), segOn = Color(0xFF2A3139),
    lcd = Color(0xFF0B1F18), lcdInk = Color(0xFFBFF3DE), digitBg = Color(0xFF1C2127),
    opBg = Color(0xFF173A31), opFg = Color(0xFF7FE0C0), memBg = Color(0xFF15191E), memFg = Color(0xFFC5CDD5),
    clrBg = Color(0xFF3A1F17), clrFg = Color(0xFFFFB59A), soft = Color(0xFF173A31), onSoft = Color(0xFFBFF3DE),
    danger = Color(0xFFFFB59A), inputLine = Color(0xFF39414A),
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

@Composable
fun GstTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.ink,
            surface = c.card, onSurface = c.ink, surfaceVariant = c.track, onSurfaceVariant = c.muted,
            outline = c.inputLine, surfaceContainerHigh = c.card, surfaceContainerLow = c.card, surfaceContainer = c.card,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.ink,
            surface = c.card, onSurface = c.ink, surfaceVariant = c.track, onSurfaceVariant = c.muted,
            outline = c.inputLine, surfaceContainerHigh = c.card, surfaceContainerLow = c.card, surfaceContainer = c.card,
        )
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
