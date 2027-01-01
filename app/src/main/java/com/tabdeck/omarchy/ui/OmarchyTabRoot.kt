package com.tabdeck.omarchy.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.model.DeckMode
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.HubAction
import com.tabdeck.omarchy.model.HubActionType
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.viewmodel.DeckViewModel
import com.tabdeck.omarchy.viewmodel.FilesViewModel
import com.tabdeck.omarchy.viewmodel.GitViewModel
import com.tabdeck.omarchy.viewmodel.HubViewModel
import com.tabdeck.omarchy.viewmodel.ShellUiState
import com.tabdeck.omarchy.viewmodel.TelemetryViewModel
import com.tabdeck.omarchy.viewmodel.TerminalViewModel
import com.tabdeck.omarchy.viewmodel.VaultViewModel
import com.tabdeck.omarchy.viewmodel.WifiViewModel
import kotlinx.coroutines.delay

@Composable
fun OmarchyTabRoot(deckViewModel: DeckViewModel) {
    val state by deckViewModel.uiState.collectAsStateWithLifecycle()

    val telemetryVm: TelemetryViewModel = viewModel()
    val wifiVm: WifiViewModel = viewModel()
    val filesVm: FilesViewModel = viewModel()
    val gitVm: GitViewModel = viewModel()
    val terminalVm: TerminalViewModel = viewModel()
    val vaultVm: VaultViewModel = viewModel()
    val hubVm: HubViewModel = viewModel()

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
    val activeGame by vaultVm.activeGame.collectAsStateWithLifecycle()
    val lastHash by vaultVm.lastHash.collectAsStateWithLifecycle()
    val hashError by vaultVm.hashError.collectAsStateWithLifecycle()
    val hubActions by hubVm.actions.collectAsStateWithLifecycle()
    var grantedFlash by remember { mutableStateOf<String?>(null) }
    val hubQuery by hubVm.query.collectAsStateWithLifecycle()
    val hubNotice by hubVm.notice.collectAsStateWithLifecycle()

    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // The Wi-Fi ticker polls every 2 s and picks up the new permission state.
        wifiVm.refresh()
    }

    LaunchedEffect(deckViewModel, terminalVm) {
        deckViewModel.events.collect { command ->
            when (command) {
                KeyCommand.CLEAR_TERMINAL -> terminalVm.clear()
                // Esc exits a running game or returns from the subroutine deck.
                KeyCommand.CLOSE_OR_EXIT -> vaultVm.setActiveGame(null)
                else -> Unit
            }
        }
    }

    LaunchedEffect(grantedFlash) {
        if (grantedFlash != null) {
            delay(1_600)
            grantedFlash = null
        }
    }

    LaunchedEffect(state.hubOpen) {
        if (state.hubOpen) {
            hubVm.refresh()
        } else {
            hubVm.clearQuery()
            hubVm.setNotice(null)
        }
    }

    val closeHub = {
        deckViewModel.closeHub()
        hubVm.clearQuery()
        hubVm.setNotice(null)
    }

    fun runHubAction(action: HubAction) {
        when (action.type) {
            HubActionType.MODE -> {
                deckViewModel.selectMode(DeckMode.valueOf(action.payload))
                hubVm.clearQuery()
                hubVm.setNotice(null)
            }
            HubActionType.TOGGLE_LEGIBILITY -> {
                deckViewModel.perform(KeyCommand.TOGGLE_LEGIBILITY)
                closeHub()
            }
            HubActionType.CYCLE_THEME -> {
                deckViewModel.perform(KeyCommand.CYCLE_THEME)
                closeHub()
            }
            HubActionType.SET_THEME -> {
                deckViewModel.setTheme(action.payload)
                closeHub()
            }
            HubActionType.EXPORT_THEME -> {
                hubVm.setNotice(deckViewModel.exportThemePack(action.payload))
                hubVm.refresh()
            }
            HubActionType.RELOAD_THEMES -> {
                deckViewModel.reloadThemes()
                hubVm.refresh()
                hubVm.setNotice("Theme packs reloaded")
            }
            HubActionType.KEY_SETTINGS -> {
                hubVm.clearQuery()
                hubVm.setNotice(null)
                deckViewModel.openSettings()
            }
            HubActionType.PING -> {
                wifiVm.runPing()
                deckViewModel.selectMode(DeckMode.DECK)
            }
            HubActionType.TELEMETRY -> deckViewModel.selectMode(DeckMode.DECK)
            HubActionType.GIT_PANEL -> {
                gitVm.refresh()
                deckViewModel.selectMode(DeckMode.INSPECTOR)
            }
            HubActionType.OPEN_FOLDER -> {
                filesVm.open(action.payload)
                deckViewModel.selectMode(DeckMode.INSPECTOR)
            }
            HubActionType.TERMINAL_CLEAR -> {
                terminalVm.clear()
                closeHub()
            }
            HubActionType.RESTART_SHELL -> {
                terminalVm.restart()
                deckViewModel.selectMode(DeckMode.FOCUS_SHELL)
            }
            HubActionType.INJECT -> {
                // Secret phrases are checked before raw PTY injection.
                val unlocked = vaultVm.tryUnlock(action.payload)
                if (unlocked != null) {
                    hubVm.clearQuery()
                    hubVm.setNotice(null)
                    deckViewModel.closeHub()
                    vaultVm.clearHashTool()
                    vaultVm.setActiveGame(unlocked)
                    deckViewModel.selectMode(DeckMode.SUBROUTINE)
                    grantedFlash = "ACCESS GRANTED // ${unlocked.title} UNLOCKED"
                } else {
                    terminalVm.write(action.payload + "\n")
                    deckViewModel.selectMode(DeckMode.FOCUS_SHELL)
                    hubVm.clearQuery()
                    hubVm.setNotice(null)
                }
            }
            HubActionType.SCRIPT -> {
                terminalVm.write("sh " + HubViewModel.shellQuote(action.payload) + "\n")
                deckViewModel.selectMode(DeckMode.FOCUS_SHELL)
                hubVm.clearQuery()
                hubVm.setNotice(null)
            }
            HubActionType.LAUNCH_GAME -> {
                val sub = Subroutine.entries.firstOrNull { it.id == action.payload }
                if (sub != null) {
                    hubVm.clearQuery()
                    hubVm.setNotice(null)
                    vaultVm.clearHashTool()
                    vaultVm.setActiveGame(sub)
                    deckViewModel.selectMode(DeckMode.SUBROUTINE)
                } else {
                    closeHub()
                }
            }
        }
    }

    val colors = remember(state.theme, state.legibility) { deckColors(state.theme, state.legibility) }

    CompositionLocalProvider(
        LocalDeckTheme provides state.theme,
        LocalDeckColors provides colors,
        LocalDeckLegibility provides state.legibility,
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
                        DeckMode.SUBROUTINE -> SubroutineScreen(
                            state = state,
                            vault = vault,
                            activeGame = activeGame,
                            lastHash = lastHash,
                            hashError = hashError,
                            vaultVm = vaultVm,
                            onExit = { vaultVm.setActiveGame(null) },
                        )
                    }
                }
                TouchBar(
                    state = state,
                    onMode = { mode ->
                        // Tapping SUB while a game is open leaves the game (touch-only exit).
                        if (mode == DeckMode.SUBROUTINE && state.mode == DeckMode.SUBROUTINE && activeGame != null) {
                            vaultVm.setActiveGame(null)
                        } else {
                            deckViewModel.selectMode(mode)
                        }
                    },
                    onCommand = { command -> deckViewModel.perform(command) },
                    onOpenSettings = {
                        hubVm.clearQuery()
                        hubVm.setNotice(null)
                        deckViewModel.openSettings()
                    },
                )
            }
            DeckFxOverlay()
            if (state.hubOpen) {
                HubOverlay(
                    state = state,
                    query = hubQuery,
                    actions = hubActions,
                    notice = hubNotice,
                    onQueryChange = { hubVm.onQueryChange(it) },
                    onAction = { action -> runHubAction(action) },
                    onClose = closeHub,
                )
            }
            grantedFlash?.let { message -> AccessGrantedOverlay(message) }
            if (state.settingsOpen) {
                KeymapOverlay(
                    state = state,
                    onRebind = { command ->
                        if (state.capturing == command) {
                            deckViewModel.cancelCapture()
                        } else {
                            deckViewModel.beginCapture(command)
                        }
                    },
                    onReset = { deckViewModel.resetKeymap() },
                    onClose = { deckViewModel.closeSettings() },
                )
            }
        }
    }
}

/** GPU-cheap CRT FX: scanlines and vignette. Disabled in legibility mode. */
@Composable
private fun DeckFxOverlay() {
    val theme = LocalDeckTheme.current
    val legibility = LocalDeckLegibility.current
    val colors = LocalDeckColors.current
    if (legibility) return
    val scanAlpha = theme.fx.scanlineAlpha.coerceIn(0f, 0.08f)
    if (scanAlpha <= 0f && !theme.fx.vignetteEnabled) return
    Canvas(Modifier.fillMaxSize()) {
        if (theme.fx.vignetteEnabled) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }
        if (scanAlpha > 0f) {
            val step = 3.dp.toPx()
            val line = colors.accentPrimary.copy(alpha = scanAlpha)
            var y = 0f
            while (y < size.height) {
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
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
    onOpenSettings: () -> Unit,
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
            label = "KEYS",
            onClick = onOpenSettings,
            selected = state.settingsOpen,
        )
        DeckButton(
            label = "HUB",
            onClick = { onCommand(KeyCommand.TOGGLE_HUB) },
            selected = state.hubOpen,
        )
    }
}
