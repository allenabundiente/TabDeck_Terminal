package com.tabdeck.omarchy.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.model.DeckMode
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.viewmodel.DeckViewModel
import com.tabdeck.omarchy.viewmodel.FilesViewModel
import com.tabdeck.omarchy.viewmodel.GitViewModel
import com.tabdeck.omarchy.viewmodel.ShellUiState
import com.tabdeck.omarchy.viewmodel.TelemetryViewModel
import com.tabdeck.omarchy.viewmodel.TerminalViewModel
import com.tabdeck.omarchy.viewmodel.VaultViewModel
import com.tabdeck.omarchy.viewmodel.WifiViewModel

@Composable
fun OmarchyTabRoot(deckViewModel: DeckViewModel) {
    val state by deckViewModel.uiState.collectAsStateWithLifecycle()

    val telemetryVm: TelemetryViewModel = viewModel()
    val wifiVm: WifiViewModel = viewModel()
    val filesVm: FilesViewModel = viewModel()
    val gitVm: GitViewModel = viewModel()
    val terminalVm: TerminalViewModel = viewModel()
    val vaultVm: VaultViewModel = viewModel()

    val telemetry by telemetryVm.telemetry.collectAsStateWithLifecycle()
    val wifi by wifiVm.diagnostics.collectAsStateWithLifecycle()
    val rssiHistory by wifiVm.rssiHistory.collectAsStateWithLifecycle()
    val latencyHistory by wifiVm.latencyHistory.collectAsStateWithLifecycle()
    val ping by wifiVm.ping.collectAsStateWithLifecycle()
    val pinging by wifiVm.pinging.collectAsStateWithLifecycle()
    val files by filesVm.state.collectAsStateWithLifecycle()
    val git by gitVm.status.collectAsStateWithLifecycle()
    val gitPanel by gitVm.state.collectAsStateWithLifecycle()
    val terminal by terminalVm.session.collectAsStateWithLifecycle()
    val vault by vaultVm.vault.collectAsStateWithLifecycle()

    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // The Wi-Fi ticker polls every 2 s and picks up the new permission state.
        wifiVm.refresh()
    }

    LaunchedEffect(deckViewModel, terminalVm) {
        deckViewModel.events.collect { command ->
            if (command == KeyCommand.CLEAR_TERMINAL) terminalVm.clear()
        }
    }

    val colors = remember(state.theme, state.legibility) { deckColors(state.theme, state.legibility) }

    CompositionLocalProvider(
        LocalDeckTheme provides state.theme,
        LocalDeckColors provides colors,
    ) {
        Box(Modifier.fillMaxSize().background(colors.background)) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopStatusStrip(state, telemetry, git, terminal)
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when (state.mode) {
                        DeckMode.DECK -> DeckScreen(
                            telemetry = telemetry,
                            wifi = wifi,
                            ping = ping,
                            pinging = pinging,
                            rssiHistory = rssiHistory,
                            latencyHistory = latencyHistory,
                            files = files,
                            terminal = terminal,
                            terminalVm = terminalVm,
                            onPing = { wifiVm.runPing() },
                            onRequestWifiPermission = {
                                val permissions = mutableListOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissions += Manifest.permission.NEARBY_WIFI_DEVICES
                                }
                                wifiPermissionLauncher.launch(permissions.toTypedArray())
                            },
                        )
                        DeckMode.FOCUS_SHELL -> FocusShellScreen(state, terminal, terminalVm)
                        DeckMode.INSPECTOR -> InspectorScreen(filesVm, files, gitVm, gitPanel)
                        DeckMode.SUBROUTINE -> SubroutineScreen(vault)
                    }
                }
                TouchBar(
                    state = state,
                    onMode = { mode -> deckViewModel.selectMode(mode) },
                    onCommand = { command -> deckViewModel.perform(command) },
                )
            }
            if (state.hubOpen) {
                HubOverlay(
                    state = state,
                    onCommand = { command -> deckViewModel.perform(command) },
                    onClose = { deckViewModel.closeHub() },
                )
            }
        }
    }
}

@Composable
private fun TopStatusStrip(
    state: ShellUiState,
    telemetry: SystemTelemetry,
    git: GitStatus,
    terminal: TerminalSessionState,
) {
    val colors = LocalDeckColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(1.dp, colors.border, RectangleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "OMARCHY-TAB",
            style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
        )
        StripDivider()
        Text(
            text = state.theme.displayName,
            style = deckText(colors.accentSecondary, sizeSp = 11f, bold = true),
            maxLines = 1,
        )
        StripDivider()
        Text(
            text = "MODE ${state.mode.label}",
            style = deckText(colors.textPrimary, sizeSp = 11f, bold = true),
            maxLines = 1,
        )
        StripDivider()
        Text(
            text = git.branch?.let { "GIT $it${if (git.isDirty) "*" else ""}" } ?: "GIT N/A",
            style = deckText(if (git.isDirty) colors.warning else colors.textMuted, sizeSp = 11f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StripDivider()
        Text(
            text = "BAT ${formatBattery(telemetry.batteryPercent)}",
            style = deckText(colors.textMuted, sizeSp = 11f),
            maxLines = 1,
        )
        StripDivider()
        Text(
            text = terminal.cwd?.let { "CWD $it" } ?: "CWD N/A",
            style = deckText(colors.textMuted, sizeSp = 11f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.padding(horizontal = 6.dp))
        Text(
            text = if (state.legibility) "LEGIBILITY ON" else "LEGIBILITY OFF",
            style = deckText(
                if (state.legibility) colors.success else colors.textMuted,
                sizeSp = 10f,
                bold = state.legibility,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun StripDivider() {
    val colors = LocalDeckColors.current
    Text(
        text = " │ ",
        style = deckText(colors.border, sizeSp = 11f),
    )
}

@Composable
private fun TouchBar(
    state: ShellUiState,
    onMode: (DeckMode) -> Unit,
    onCommand: (KeyCommand) -> Unit,
) {
    val colors = LocalDeckColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(1.dp, colors.border, RectangleShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckButton(
            label = "DECK",
            onClick = { onMode(DeckMode.DECK) },
            selected = state.mode == DeckMode.DECK,
        )
        DeckButton(
            label = "FOCUS",
            onClick = { onMode(DeckMode.FOCUS_SHELL) },
            selected = state.mode == DeckMode.FOCUS_SHELL,
        )
        DeckButton(
            label = "INSPECT",
            onClick = { onMode(DeckMode.INSPECTOR) },
            selected = state.mode == DeckMode.INSPECTOR,
        )
        DeckButton(
            label = "SUB",
            onClick = { onMode(DeckMode.SUBROUTINE) },
            selected = state.mode == DeckMode.SUBROUTINE,
        )
        Spacer(Modifier.weight(1f))
        DeckButton(
            label = if (state.legibility) "LEGIBILITY ON" else "LEGIBILITY",
            onClick = { onCommand(KeyCommand.TOGGLE_LEGIBILITY) },
            selected = state.legibility,
            accent = colors.success,
        )
        DeckButton(
            label = "THEME: ${state.theme.displayName}",
            onClick = { onCommand(KeyCommand.CYCLE_THEME) },
            accent = colors.accentSecondary,
        )
        DeckButton(
            label = "HUB",
            onClick = { onCommand(KeyCommand.TOGGLE_HUB) },
            selected = state.hubOpen,
        )
    }
}

@Composable
private fun HubOverlay(
    state: ShellUiState,
    onCommand: (KeyCommand) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalDeckColors.current
    val backdropInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onClose,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.72f)
                .background(colors.surface, RectangleShape)
                .border(1.dp, colors.accentPrimary, RectangleShape)
                .clickable(interactionSource = panelInteraction, indication = null) { }
                .padding(14.dp),
        ) {
            Text(
                text = "▸ COMMAND HUB",
                style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Filtering and script actions arrive in Phase 5. Shortcuts can be rebound later.",
                style = deckText(colors.textMuted, sizeSp = 10f),
            )
            Spacer(Modifier.height(10.dp))

            HubRow("Deck view", state.keymap[KeyCommand.MODE_DECK]?.label(), colors.accentPrimary) {
                onCommand(KeyCommand.MODE_DECK)
            }
            HubRow("Focus shell", state.keymap[KeyCommand.MODE_FOCUS]?.label(), colors.accentPrimary) {
                onCommand(KeyCommand.MODE_FOCUS)
            }
            HubRow("Inspector", state.keymap[KeyCommand.MODE_INSPECTOR]?.label(), colors.accentPrimary) {
                onCommand(KeyCommand.MODE_INSPECTOR)
            }
            HubRow("Subroutine", state.keymap[KeyCommand.MODE_SUBROUTINE]?.label(), colors.accentPrimary) {
                onCommand(KeyCommand.MODE_SUBROUTINE)
            }
            HubRow(
                "Legibility mode",
                state.keymap[KeyCommand.TOGGLE_LEGIBILITY]?.label(),
                colors.success,
            ) { onCommand(KeyCommand.TOGGLE_LEGIBILITY) }
            HubRow(
                "Cycle theme (${state.theme.displayName})",
                state.keymap[KeyCommand.CYCLE_THEME]?.label(),
                colors.accentSecondary,
            ) { onCommand(KeyCommand.CYCLE_THEME) }
            HubRow("Close hub", state.keymap[KeyCommand.CLOSE_OR_EXIT]?.label(), colors.textMuted) {
                onClose()
            }
        }
    }
}

@Composable
private fun HubRow(
    title: String,
    shortcut: String?,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = LocalDeckColors.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = deckText(colors.textPrimary, sizeSp = 12f),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = shortcut ?: "unbound",
            style = deckText(accent, sizeSp = 11f, bold = true),
        )
    }
}
