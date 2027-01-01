package com.tabdeck.omarchy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.viewmodel.ShellUiState

/**
 * Shortcut rebinding overlay. Tap REBIND, then press the new key combination on
 * a hardware keyboard (Esc cancels capture; Back cancels too).
 */
@Composable
fun KeymapOverlay(
    state: ShellUiState,
    onRebind: (KeyCommand) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalDeckColors.current
    val backdrop = remember { MutableInteractionSource() }
    val panel = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = backdrop, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.76f)
                .heightIn(max = 560.dp)
                .background(colors.surface, RectangleShape)
                .border(1.dp, colors.accentPrimary, RectangleShape)
                .clickable(interactionSource = panel, indication = null) { }
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "▸ KEYBOARD SHORTCUTS",
                    style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Ctrl+T = legibility  ·  Ctrl+Shift+T = cycle theme",
                    style = deckText(colors.textMuted, sizeSp = 10f),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(8.dp))

            val capturing = state.capturing
            if (capturing != null) {
                Text(
                    text = "PRESS NEW KEYS FOR: ${capturing.title.uppercase()}",
                    style = deckText(colors.accentSecondary, sizeSp = 12f, bold = true, letterSpacingSp = 1f),
                )
                Text(
                    text = "Hold Ctrl / Shift / Alt with the key if needed. ESC or BACK cancels.",
                    style = deckText(colors.warning, sizeSp = 10f),
                )
            } else {
                Text(
                    text = "Tap REBIND, then press the new combination on a hardware keyboard. " +
                        "If the combination is already in use, the two commands swap keys.",
                    style = deckText(colors.textMuted, sizeSp = 10.5f),
                )
            }

            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                KeyCommand.entries.forEach { command ->
                    val chord = state.keymap[command]
                    val isCapturing = capturing == command
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isCapturing) colors.accentPrimary.copy(alpha = 0.12f) else Color.Transparent,
                            )
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = command.title,
                                style = deckText(
                                    if (isCapturing) colors.accentPrimary else colors.textPrimary,
                                    sizeSp = 11.5f,
                                    bold = true,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = command.description,
                                style = deckText(colors.textMuted, sizeSp = 9.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (isCapturing) "PRESS A KEY..." else chord?.label() ?: "UNBOUND",
                            style = deckText(
                                if (isCapturing) colors.warning else colors.accentSecondary,
                                sizeSp = 11f,
                                bold = true,
                            ),
                            maxLines = 1,
                        )
                        DeckButton(
                            label = if (isCapturing) "CANCEL" else "REBIND",
                            onClick = { if (isCapturing) onRebind(command) else onRebind(command) },
                            selected = isCapturing,
                            enabled = capturing == null || isCapturing,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeckButton(label = "RESET DEFAULTS", onClick = onReset, accent = colors.warning)
                Spacer(Modifier.weight(1f))
                DeckButton(label = "CLOSE", onClick = onClose)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Esc closes this panel. Shortcuts work with a hardware keyboard; touch controls stay available without one.",
                style = deckText(colors.textMuted, sizeSp = 9.5f),
            )
        }
    }
}
