package com.tabdeck.omarchy.data

import com.tabdeck.omarchy.theme.CornerStyle
import com.tabdeck.omarchy.theme.DeckChrome
import com.tabdeck.omarchy.theme.DeckFx
import com.tabdeck.omarchy.theme.DeckPalette
import com.tabdeck.omarchy.theme.DeckTheme
import com.tabdeck.omarchy.theme.DeckThemes
import com.tabdeck.omarchy.theme.DeckTypography
import org.json.JSONObject
import java.io.File

/** JSON encode/decode for DeckTheme skins (palette, typography, chrome, FX). */
object ThemeJson {

    fun encode(theme: DeckTheme): String {
        val root = JSONObject()
        root.put("id", theme.id)
        root.put("displayName", theme.displayName)
        val p = theme.palette
        root.put(
            "palette",
            JSONObject()
                .put("background", hex(p.background))
                .put("surface", hex(p.surface))
                .put("borderInactive", hex(p.borderInactive))
                .put("accentPrimary", hex(p.accentPrimary))
                .put("accentSecondary", hex(p.accentSecondary))
                .put("warning", hex(p.warning))
                .put("success", hex(p.success))
                .put("textPrimary", hex(p.textPrimary))
                .put("textMuted", hex(p.textMuted)),
        )
        root.put(
            "typography",
            JSONObject()
                .put("fontFamily", theme.typography.fontFamily)
                .put("baseSizeSp", theme.typography.baseSizeSp.toDouble())
                .put("terminalLineHeight", theme.typography.terminalLineHeight.toDouble()),
        )
        root.put(
            "chrome",
            JSONObject()
                .put("cornerStyle", theme.chrome.cornerStyle.name)
                .put("borderStrokeDp", theme.chrome.borderStrokeDp.toDouble())
                .put("cropMarks", theme.chrome.cropMarks)
                .put("bracketCorners", theme.chrome.bracketCorners),
        )
        root.put(
            "fx",
            JSONObject()
                .put("scanlineAlpha", theme.fx.scanlineAlpha.toDouble())
                .put("vignetteEnabled", theme.fx.vignetteEnabled)
                .put("phosphorTintStrength", theme.fx.phosphorTintStrength.toDouble()),
        )
        return root.toString(2)
    }

    fun decode(text: String): DeckTheme? {
        return try {
            val root = JSONObject(text)
            val id = root.optString("id").trim()
            val displayName = root.optString("displayName").trim()
            if (id.isEmpty() || displayName.isEmpty()) return null
            val p = root.optJSONObject("palette") ?: return null
            val palette = DeckPalette(
                background = parseHex(p.optString("background")) ?: return null,
                surface = parseHex(p.optString("surface")) ?: return null,
                borderInactive = parseHex(p.optString("borderInactive")) ?: return null,
                accentPrimary = parseHex(p.optString("accentPrimary")) ?: return null,
                accentSecondary = parseHex(p.optString("accentSecondary")) ?: return null,
                warning = parseHex(p.optString("warning")) ?: return null,
                success = parseHex(p.optString("success")) ?: return null,
                textPrimary = parseHex(p.optString("textPrimary")) ?: return null,
                textMuted = parseHex(p.optString("textMuted")) ?: return null,
            )
            val t = root.optJSONObject("typography")
            val typography = DeckTypography(
                fontFamily = t?.optString("fontFamily")?.takeIf { it.isNotBlank() } ?: "JetBrains Mono Nerd Font Mono",
                baseSizeSp = (t?.optDouble("baseSizeSp", 13.0)?.toFloat() ?: 13f).coerceIn(9f, 20f),
                terminalLineHeight = (t?.optDouble("terminalLineHeight", 1.25)?.toFloat() ?: 1.25f).coerceIn(0.9f, 2f),
            )
            val c = root.optJSONObject("chrome")
            val chrome = DeckChrome(
                cornerStyle = if (c?.optString("cornerStyle") == CornerStyle.CutCorner.name) CornerStyle.CutCorner else CornerStyle.Sharp,
                borderStrokeDp = (c?.optDouble("borderStrokeDp", 1.0)?.toFloat() ?: 1f).coerceIn(0.5f, 4f),
                cropMarks = c?.optBoolean("cropMarks", true) ?: true,
                bracketCorners = c?.optBoolean("bracketCorners", true) ?: true,
            )
            val f = root.optJSONObject("fx")
            val fx = DeckFx(
                scanlineAlpha = (f?.optDouble("scanlineAlpha", 0.03)?.toFloat() ?: 0.03f).coerceIn(0f, 0.08f),
                vignetteEnabled = f?.optBoolean("vignetteEnabled", false) ?: false,
                phosphorTintStrength = (f?.optDouble("phosphorTintStrength", 0.15)?.toFloat() ?: 0.15f).coerceIn(0f, 1f),
            )
            DeckTheme(id = id, displayName = displayName, palette = palette, typography = typography, chrome = chrome, fx = fx)
        } catch (_: Exception) {
            null
        }
    }

    private fun hex(value: Long): String = "#%08X".format(value)

    private fun parseHex(raw: String): Long? {
        var s = raw.trim().removePrefix("#")
        if (s.length == 6) s = "FF$s"
        if (s.length != 8) return null
        return s.toLongOrNull(16)
    }
}

/**
 * Theme packs live in <HOME>/.deck/themes as JSON files. Presets from DeckThemes are
 * always available; packs with a preset id are ignored so presets stay stable.
 */
class ThemePackStore(private val dir: File) {

    fun loadPacks(): List<DeckTheme> {
        dir.mkdirs()
        val presetIds = DeckThemes.presets.map { it.id }.toSet()
        return (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.endsWith(".json", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { file ->
                try {
                    ThemeJson.decode(file.readText())
                } catch (_: Exception) {
                    null
                }
            }
            .filter { it.id !in presetIds }
            .distinctBy { it.id }
    }

    fun allThemes(): List<DeckTheme> = DeckThemes.presets + loadPacks()

    fun resolve(id: String?): DeckTheme =
        allThemes().firstOrNull { it.id == id } ?: DeckThemes.default

    fun save(theme: DeckTheme): File {
        dir.mkdirs()
        val file = File(dir, "${theme.id}.json")
        file.writeText(ThemeJson.encode(theme))
        return file
    }
}
