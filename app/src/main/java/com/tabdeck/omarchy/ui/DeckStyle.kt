package com.tabdeck.omarchy.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tabdeck.omarchy.R
import com.tabdeck.omarchy.theme.DeckTheme
import com.tabdeck.omarchy.theme.DeckThemes
import java.util.Locale

/** Bundled JetBrains Mono Nerd Font Mono (regular + bold). */
val DeckFontFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

/** Colors resolved for the current theme and legibility mode. */
data class DeckColors(
    val background: Color,
    val surface: Color,
    val border: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val warning: Color,
    val success: Color,
    val textPrimary: Color,
    val textMuted: Color,
)

fun deckColors(theme: DeckTheme, legibility: Boolean): DeckColors {
    val p = theme.palette
    val textMuted = Color(p.textMuted)
    val textPrimary = Color(p.textPrimary)
    val borderInactive = Color(p.borderInactive)
    val accentPrimary = Color(p.accentPrimary)
    return DeckColors(
        background = Color(p.background),
        surface = Color(p.surface),
        border = if (legibility) lerp(borderInactive, accentPrimary, 0.55f) else borderInactive,
        accentPrimary = accentPrimary,
        accentSecondary = Color(p.accentSecondary),
        warning = Color(p.warning),
        success = Color(p.success),
        textPrimary = textPrimary,
        // Legibility mode lifts muted text toward full contrast.
        textMuted = if (legibility) lerp(textMuted, textPrimary, 0.65f) else textMuted,
    )
}

val LocalDeckTheme = staticCompositionLocalOf { DeckThemes.default }
val LocalDeckColors = staticCompositionLocalOf { deckColors(DeckThemes.default, false) }
val LocalDeckLegibility = staticCompositionLocalOf { false }

fun deckText(
    color: Color,
    sizeSp: Float = 12f,
    bold: Boolean = false,
    letterSpacingSp: Float = 0.5f,
): TextStyle = TextStyle(
    fontFamily = DeckFontFamily,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp * 1.35f).sp,
    letterSpacing = letterSpacingSp.sp,
    color = color,
)

// ---------------------------------------------------------------- Formatting

fun formatBytes(bytes: Long?): String {
    if (bytes == null) return "N/A"
    val gb = bytes / 1_073_741_824.0
    if (gb >= 1.0) return String.format(Locale.US, "%.1f GB", gb)
    val mb = bytes / 1_048_576.0
    return String.format(Locale.US, "%.0f MB", mb)
}

fun formatCpu(percent: Float?): String =
    if (percent == null) "N/A" else String.format(Locale.US, "%.0f%%", percent)

fun formatBattery(percent: Int?): String =
    if (percent == null) "N/A" else "$percent%"
