package com.tabdeck.omarchy.theme

/** Corner treatment for HUD panels and buttons. */
enum class CornerStyle { Sharp, CutCorner }

/**
 * All palette tokens, stored as 0xAARRGGBB longs so a theme stays plain data
 * and can be serialized to JSON later.
 */
data class DeckPalette(
    val background: Long,
    val surface: Long,
    val borderInactive: Long,
    val accentPrimary: Long,
    val accentSecondary: Long,
    val warning: Long,
    val success: Long,
    val textPrimary: Long,
    val textMuted: Long,
)

data class DeckTypography(
    val fontFamily: String = "JetBrains Mono Nerd Font Mono",
    val baseSizeSp: Float = 13f,
    val terminalLineHeight: Float = 1.25f,
)

data class DeckChrome(
    val cornerStyle: CornerStyle = CornerStyle.Sharp,
    val borderStrokeDp: Float = 1f,
    val cropMarks: Boolean = true,
    val bracketCorners: Boolean = true,
)

data class DeckFx(
    val scanlineAlpha: Float = 0.03f,
    val vignetteEnabled: Boolean = false,
    val phosphorTintStrength: Float = 0.15f,
)

/** A complete, swappable visual skin. Business logic never reads this directly. */
data class DeckTheme(
    val id: String,
    val displayName: String,
    val palette: DeckPalette,
    val typography: DeckTypography = DeckTypography(),
    val chrome: DeckChrome = DeckChrome(),
    val fx: DeckFx = DeckFx(),
)

/** Starter presets from the build plan. Phase 6 adds JSON packs and live editing. */
object DeckThemes {

    val OmarchyCyan = DeckTheme(
        id = "omarchy_cyan",
        displayName = "OMARCHY CYAN",
        palette = DeckPalette(
            background = 0xFF080B12,
            surface = 0xFF0E1420,
            borderInactive = 0xFF1E2A3F,
            accentPrimary = 0xFF00F0FF,
            accentSecondary = 0xFFFF2A85,
            warning = 0xFFFCEE0A,
            success = 0xFF00FF9C,
            textPrimary = 0xFFE2ECFF,
            textMuted = 0xFF627292,
        ),
        fx = DeckFx(scanlineAlpha = 0.03f, vignetteEnabled = false, phosphorTintStrength = 0.15f),
    )

    val HyperionAmber = DeckTheme(
        id = "hyperion_amber",
        displayName = "HYPERION AMBER",
        palette = DeckPalette(
            background = 0xFF070504,
            surface = 0xFF120C06,
            borderInactive = 0xFF4D3500,
            accentPrimary = 0xFFFFB000,
            accentSecondary = 0xFFFFD866,
            warning = 0xFFFFE066,
            success = 0xFFFFB000,
            textPrimary = 0xFFFFE6A3,
            textMuted = 0xFF8C6200,
        ),
        fx = DeckFx(scanlineAlpha = 0.05f, vignetteEnabled = true, phosphorTintStrength = 0.25f),
    )

    val RedRetroFuturism = DeckTheme(
        id = "red_retro_futurism",
        displayName = "RED RETRO-FUTURISM",
        palette = DeckPalette(
            background = 0xFF090303,
            surface = 0xFF140606,
            borderInactive = 0xFF4A1210,
            accentPrimary = 0xFFFF2414,
            accentSecondary = 0xFFFF5E3A,
            warning = 0xFFFF9900,
            success = 0xFFFF4D4D,
            textPrimary = 0xFFFFD6D1,
            textMuted = 0xFF8C332B,
        ),
        fx = DeckFx(scanlineAlpha = 0.04f, vignetteEnabled = true, phosphorTintStrength = 0.2f),
    )

    val presets: List<DeckTheme> = listOf(OmarchyCyan, HyperionAmber, RedRetroFuturism)

    val default: DeckTheme = OmarchyCyan

    fun byId(id: String?): DeckTheme = presets.firstOrNull { it.id == id } ?: default

    fun next(currentId: String?): DeckTheme {
        val index = presets.indexOfFirst { it.id == currentId }
        if (index < 0) return default
        return presets[(index + 1) % presets.size]
    }
}
