package com.tabdeck.omarchy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.johnan.terminal.core.TerminalColorScheme
import com.johnan.terminal.ui.TerminalCursorStyle
import com.johnan.terminal.ui.TerminalRenderer
import com.johnan.terminal.ui.terminalUiConfig
import com.tabdeck.omarchy.viewmodel.TerminalViewModel

/** Maps the active DeckTheme palette onto the terminal's 16 ANSI colors. */
fun deckTerminalColors(colors: DeckColors): TerminalColorScheme = TerminalColorScheme(
    id = "deck",
    name = "Deck",
    background = colors.background,
    foreground = colors.textPrimary,
    cursor = colors.accentPrimary,
    black = colors.surface,
    red = colors.accentSecondary,
    green = colors.success,
    yellow = colors.warning,
    blue = colors.accentPrimary,
    magenta = colors.accentSecondary,
    cyan = colors.accentPrimary,
    white = colors.textPrimary,
    brightBlack = colors.textMuted,
    brightRed = colors.accentSecondary,
    brightGreen = colors.success,
    brightYellow = colors.warning,
    brightBlue = colors.accentPrimary,
    brightMagenta = colors.accentSecondary,
    brightCyan = colors.accentPrimary,
    brightWhite = colors.textPrimary,
)

/**
 * Live PTY terminal rendered by kmp-terminal-emulator. All colors come from
 * DeckTheme, so theme swaps and legibility mode apply with no restart.
 */
@Composable
fun TerminalPane(
    vm: TerminalViewModel,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalDeckColors.current
    val session by vm.session.collectAsStateWithLifecycle()
    val terminalState by vm.emulator.screenState.collectAsStateWithLifecycle()
    val colorScheme = remember(colors) { deckTerminalColors(colors) }
    val fontSizeSp = if (compact) 9f else 13f
    val config = remember(colorScheme, fontSizeSp) {
        terminalUiConfig {
            typography {
                fontSize = fontSizeSp.sp
                fontFamily = DeckFontFamily
                lineHeightMultiplier = 1.05f
            }
            cursor {
                style = TerminalCursorStyle.BLOCK
                blink = true
                overrideColor = colors.accentPrimary
            }
            gestures {
                enableTouchToFocus = true
                enableSelection = true
                enablePinchToZoom = true
                enableMouseDirectSelection = false
            }
            keyBar {
                isVisible = false
            }
            render {
                showPromptMarks = true
                showProgressBar = false
                showUrlHoverPill = false
                enableAccessibilityLiveRegion = true
            }
        }
    }

    Box(modifier = modifier.background(colors.background)) {
        TerminalRenderer(
            terminalState = terminalState,
            onInput = { input -> vm.write(input) },
            onArrowKey = { direction, shift -> vm.sendArrow(direction, shift) },
            onLog = {},
            modifier = Modifier.fillMaxSize(),
            config = config,
            colorScheme = colorScheme,
            fontSize = fontSizeSp,
            onResize = { rows, cols -> vm.resize(rows, cols) },
        )

        if (!session.isRunning) {
            Box(
                modifier = Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Text(
                        text = session.message,
                        style = deckText(colors.textPrimary, sizeSp = 11f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (session.lastExitCode != null || session.message.contains("ended") || session.message.contains("Could not")) {
                        DeckButton(label = "RESTART SHELL", onClick = { vm.restart() })
                    }
                }
            }
        }
    }
}
