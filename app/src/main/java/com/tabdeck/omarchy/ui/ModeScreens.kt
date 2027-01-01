package com.tabdeck.omarchy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.model.WifiDiagnostics
import com.tabdeck.omarchy.viewmodel.ShellUiState
import java.util.Locale

@Composable
fun DeckScreen(
    telemetry: SystemTelemetry,
    wifi: WifiDiagnostics,
    files: FileBrowserState,
    terminal: TerminalSessionState,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HudPanel(
                title = "SYSTEM TELEMETRY",
                modifier = Modifier.weight(1.1f).fillMaxSize(),
                trailing = "PHASE 2",
            ) {
                StatRow("CPU", formatCpu(telemetry.cpuPercent))
                StatRow("RAM", ramLabel(telemetry))
                StatRow("STORAGE", storageLabel(telemetry))
                StatRow("BATTERY", batteryLabel(telemetry))
            }
            HudPanel(
                title = "WI-FI DIAGNOSTICS",
                modifier = Modifier.weight(0.9f).fillMaxSize(),
                trailing = "PHASE 2",
            ) {
                StatRow("SSID", wifi.ssid ?: "N/A")
                StatRow("RSSI", wifi.rssiDbm?.let { "$it dBm" } ?: "N/A")
                StatRow("LINK", wifi.linkSpeedMbps?.let { "$it Mbps" } ?: "N/A")
                StatRow("BAND", wifi.bandLabel ?: "N/A")
                StatRow("IP", wifi.ipAddress ?: "N/A")
                StatRow("GATEWAY", wifi.gateway ?: "N/A")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HudPanel(
                title = "TERMINAL // FOCUS SHELL",
                modifier = Modifier.weight(1.3f).fillMaxSize(),
                trailing = "PHASE 3",
            ) {
                val colors = LocalDeckColors.current
                Text(
                    text = terminal.message,
                    style = deckText(colors.textMuted, sizeSp = 11f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "No PTY session is running yet. No shell output is simulated.",
                    style = deckText(colors.textMuted, sizeSp = 10f),
                )
            }
            HudPanel(
                title = "FILES // WORKSPACE",
                modifier = Modifier.weight(0.7f).fillMaxSize(),
                trailing = "PHASE 2",
            ) {
                val colors = LocalDeckColors.current
                Text(
                    text = if (files.currentPath.isBlank()) "Workspace path pending" else files.currentPath,
                    style = deckText(colors.textMuted, sizeSp = 10f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${files.entries.size} entries",
                    style = deckText(colors.textPrimary, sizeSp = 11f, bold = true),
                )
            }
        }
    }
}

@Composable
fun FocusShellScreen(state: ShellUiState, terminal: TerminalSessionState) {
    val colors = LocalDeckColors.current
    HudPanel(
        title = "FOCUS SHELL",
        modifier = Modifier.fillMaxSize().padding(10.dp),
        trailing = "PHASE 3",
    ) {
        Column(Modifier.fillMaxWidth().weight(1f)) {
            Text(
                text = "OMARCHY-TAB // LOCAL SHELL",
                style = deckText(colors.accentPrimary, sizeSp = 13f, bold = true, letterSpacingSp = 1.5f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = terminal.message,
                style = deckText(colors.textPrimary, sizeSp = 12f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "This pane becomes the PTY terminal in Phase 3. It uses the same DeckTheme palette.",
                style = deckText(colors.textMuted, sizeSp = 11f),
            )
        }
        Text(
            text = keyHint(state, KeyCommand.MODE_FOCUS) + "  |  " +
                keyHint(state, KeyCommand.TOGGLE_HUB) + " hub  |  " +
                keyHint(state, KeyCommand.TOGGLE_LEGIBILITY) + " legibility",
            style = deckText(colors.textMuted, sizeSp = 10f),
        )
    }
}

@Composable
fun InspectorScreen(files: FileBrowserState, git: GitStatus) {
    val colors = LocalDeckColors.current
    Row(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HudPanel(
            title = "FILES",
            modifier = Modifier.weight(1f).fillMaxSize(),
            trailing = "PHASE 2",
        ) {
            Text(
                text = files.currentPath.ifBlank { "App-private workspace not opened yet" },
                style = deckText(colors.textMuted, sizeSp = 11f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Directory listing, search, rename, delete, and previews arrive in Phase 2.",
                style = deckText(colors.textMuted, sizeSp = 11f),
            )
        }
        HudPanel(
            title = "GIT",
            modifier = Modifier.weight(1f).fillMaxSize(),
            trailing = "PHASE 4",
        ) {
            StatRow("BRANCH", git.branch ?: "N/A")
            StatRow("STATE", if (git.error == null) (if (git.isDirty) "MODIFIED" else "CLEAN") else "N/A")
            Spacer(Modifier.height(6.dp))
            Text(
                text = git.error ?: "Staged ${git.stagedCount} / modified ${git.modifiedCount} / untracked ${git.untrackedCount}",
                style = deckText(colors.textMuted, sizeSp = 11f),
            )
        }
    }
}

@Composable
fun SubroutineScreen(vault: VaultState) {
    val colors = LocalDeckColors.current
    HudPanel(
        title = "SUBROUTINES",
        modifier = Modifier.fillMaxSize().padding(10.dp),
        trailing = "PHASE 7",
    ) {
        Text(
            text = "NO ACTIVE SUBROUTINE",
            style = deckText(colors.accentSecondary, sizeSp = 13f, bold = true, letterSpacingSp = 1.5f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Unlocked: ${vault.unlocked.size} of 4. Secret phrase checks and games arrive in Phase 7.",
            style = deckText(colors.textMuted, sizeSp = 11f),
        )
    }
}

private fun keyHint(state: ShellUiState, command: KeyCommand): String =
    state.keymap[command]?.label() ?: "unbound"

private fun ramLabel(t: SystemTelemetry): String {
    val used = t.ramUsedBytes
    val total = t.ramTotalBytes
    return if (used != null && total != null) "${formatBytes(used)} / ${formatBytes(total)}" else "N/A"
}

private fun storageLabel(t: SystemTelemetry): String {
    val free = t.storageFreeBytes
    val total = t.storageTotalBytes
    return if (free != null && total != null) "${formatBytes(free)} free / ${formatBytes(total)}" else "N/A"
}

private fun batteryLabel(t: SystemTelemetry): String {
    val percent = t.batteryPercent ?: return "N/A"
    val parts = mutableListOf("$percent%")
    t.batteryTemperatureC?.let { parts += String.format(Locale.US, "%.1f°C", it) }
    t.isCharging?.let { if (it) parts += "CHARGING" }
    return parts.joinToString(" · ")
}
