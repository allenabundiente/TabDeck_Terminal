package com.tabdeck.omarchy.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.johnan.terminal.core.ArrowDirection
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.FilePreview
import com.tabdeck.omarchy.model.PermissionState
import com.tabdeck.omarchy.model.PingResult
import com.tabdeck.omarchy.model.PreviewKind
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.WifiDiagnostics
import com.tabdeck.omarchy.viewmodel.ShellUiState
import com.tabdeck.omarchy.viewmodel.TerminalViewModel
import java.util.Locale

@Composable
fun DeckScreen(
    telemetry: SystemTelemetry,
    wifi: WifiDiagnostics,
    ping: PingResult?,
    pinging: Boolean,
    rssiHistory: List<Float>,
    latencyHistory: List<Float>,
    files: FileBrowserState,
    terminal: TerminalSessionState,
    terminalVm: TerminalViewModel,
    onPing: () -> Unit,
    onRequestWifiPermission: () -> Unit,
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
                modifier = Modifier.weight(1f).fillMaxSize(),
                trailing = telemetry.cpuSource?.let { "CPU $it" } ?: "N/A",
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    StatRow("CPU", formatCpu(telemetry.cpuPercent))
                    StatRow("RAM", ramLabel(telemetry))
                    StatRow("STORAGE", storageLabel(telemetry))
                    StatRow("BATTERY", batteryLabel(telemetry), batteryColor(telemetry))
                    StatRow("POWER", when (telemetry.isCharging) {
                        true -> "CHARGING"
                        false -> "ON BATTERY"
                        null -> "N/A"
                    })
                }
            }
            HudPanel(
                title = "WI-FI DIAGNOSTICS",
                modifier = Modifier.weight(1f).fillMaxSize(),
                trailing = wifi.bandLabel ?: "N/A",
            ) {
                val colors = LocalDeckColors.current
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    StatRow("SSID", wifi.ssid ?: "N/A")
                    StatRow("SIGNAL", wifi.rssiDbm?.let { "$it dBm" } ?: "N/A")
                    StatRow("LINK", wifi.linkSpeedMbps?.let { "$it Mbps" } ?: "N/A")
                    StatRow("IP", wifi.ipAddress ?: "N/A")
                    StatRow("GATEWAY", wifi.gateway ?: "N/A")
                    StatRow("DNS", wifi.dnsServers.firstOrNull() ?: "N/A")
                    StatRow(
                        "LATENCY",
                        when {
                            pinging -> "TESTING..."
                            ping?.latencyMs != null -> String.format(Locale.US, "%.0f ms (%s)", ping.latencyMs, ping.method ?: "?")
                            ping?.error != null -> "FAILED"
                            else -> "NOT RUN"
                        },
                        if (ping?.latencyMs != null) colors.success else colors.textPrimary,
                    )
                    if (ping?.error != null) {
                        Text(
                            text = ping.error,
                            style = deckText(colors.textMuted, sizeSp = 10f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (wifi.error != null) {
                        Text(
                            text = wifi.error,
                            style = deckText(colors.warning, sizeSp = 10f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DeckButton(
                            label = if (pinging) "PINGING" else "RUN PING",
                            onClick = onPing,
                            enabled = !pinging,
                        )
                        if (wifi.permissionState != PermissionState.GRANTED) {
                            DeckButton(
                                label = "GRANT LOCATION",
                                onClick = onRequestWifiPermission,
                                accent = colors.warning,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Sparkline(
                            values = rssiHistory,
                            label = "RSSI dBm ${if (rssiHistory.isNotEmpty()) String.format(Locale.US, "%.0f", rssiHistory.last()) else "N/A"}",
                            modifier = Modifier.weight(1f),
                        )
                        Sparkline(
                            values = latencyHistory,
                            label = "LATENCY ms ${if (latencyHistory.isNotEmpty()) String.format(Locale.US, "%.0f", latencyHistory.last()) else "N/A"}",
                            color = colors.accentSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HudPanel(
                title = "TERMINAL // FOCUS SHELL",
                modifier = Modifier.weight(1.1f).fillMaxSize(),
                trailing = if (terminal.isRunning) "LIVE PTY" else "OFFLINE",
            ) {
                TerminalPane(
                    vm = terminalVm,
                    compact = true,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
            HudPanel(
                title = "FILES // ${files.currentPath}",
                modifier = Modifier.weight(0.9f).fillMaxSize(),
                trailing = "${files.entries.size} items",
            ) {
                val colors = LocalDeckColors.current
                val preview = files.preview
                if (preview == null) {
                    Text(
                        text = "Select a file in Inspector to preview it here.",
                        style = deckText(colors.textMuted, sizeSp = 11f),
                    )
                } else {
                    Text(
                        text = preview.path,
                        style = deckText(colors.accentSecondary, sizeSp = 10f, bold = true),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    PreviewBody(preview, modifier = Modifier.fillMaxWidth().weight(1f), tinted = true)
                }
            }
        }
    }
}

@Composable
fun PreviewBody(
    preview: FilePreview,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    tinted: Boolean = false,
) {
    val colors = LocalDeckColors.current
    val theme = LocalDeckTheme.current
    val bitmap = preview.bitmap
    val phosphor = remember(colors.accentPrimary, theme.fx.phosphorTintStrength) {
        lerp(Color.White, colors.accentPrimary, theme.fx.phosphorTintStrength.coerceIn(0f, 1f))
    }
    when (preview.kind) {
        PreviewKind.IMAGE -> if (bitmap != null) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = "Image preview ${preview.path}",
                contentScale = ContentScale.Fit,
                colorFilter = if (tinted && theme.fx.phosphorTintStrength > 0f) {
                    ColorFilter.tint(phosphor, BlendMode.Modulate)
                } else null,
                modifier = modifier,
            )
        } else {
            Text(preview.message ?: "No image", style = deckText(colors.textMuted, sizeSp = 11f))
        }
        PreviewKind.TEXT -> Column(modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = preview.text ?: "",
                style = deckText(colors.textPrimary, sizeSp = 11f),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (preview.truncated) {
                Text(
                    text = "… preview truncated",
                    style = deckText(colors.warning, sizeSp = 10f),
                )
            }
        }
        PreviewKind.BINARY, PreviewKind.UNAVAILABLE -> Text(
            text = preview.message ?: "No preview",
            style = deckText(colors.textMuted, sizeSp = 11f),
        )
    }
}

@Composable
fun FocusShellScreen(state: ShellUiState, terminal: TerminalSessionState, terminalVm: TerminalViewModel) {
    val colors = LocalDeckColors.current
    HudPanel(
        title = "FOCUS SHELL",
        modifier = Modifier.fillMaxSize().padding(10.dp),
        trailing = if (terminal.isRunning) (terminal.cwd ?: "running") else "offline",
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                text = "OMARCHY-TAB // LOCAL SHELL",
                style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            terminal.lastExitCode?.let { code ->
                Text(
                    text = "EXIT $code  ",
                    style = deckText(if (code == 0) colors.success else colors.warning, sizeSp = 10f, bold = true),
                )
            }
            if (!terminal.isRunning) {
                DeckButton(label = "RESTART", onClick = { terminalVm.restart() })
            }
        }
        Spacer(Modifier.height(6.dp))
        TerminalPane(
            vm = terminalVm,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        Spacer(Modifier.height(6.dp))
        SlimKeyBar(terminalVm)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap terminal to type  |  " +
                keyHint(state, KeyCommand.CLEAR_TERMINAL) + " clear  |  " +
                keyHint(state, KeyCommand.MODE_FOCUS) + " focus  |  " +
                keyHint(state, KeyCommand.TOGGLE_HUB) + " hub  |  " +
                keyHint(state, KeyCommand.TOGGLE_LEGIBILITY) + " legibility",
            style = deckText(colors.textMuted, sizeSp = 10f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Slim terminal key bar: special keys for tablets without a hardware keyboard. */
@Composable
private fun SlimKeyBar(terminalVm: TerminalViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckButton(label = "ESC", onClick = { terminalVm.write("\u001b") })
        DeckButton(label = "TAB", onClick = { terminalVm.write("\t") })
        DeckButton(label = "BKSP", onClick = { terminalVm.write("\u007f") })
        DeckButton(label = "CTRL+C", onClick = { terminalVm.write("\u0003") })
        DeckButton(label = "CTRL+D", onClick = { terminalVm.write("\u0004") })
        DeckButton(label = "CTRL+L", onClick = { terminalVm.write("\u000c") })
        DeckButton(label = "CTRL+Z", onClick = { terminalVm.write("\u001a") })
        DeckButton(label = "←", onClick = { terminalVm.sendArrow(ArrowDirection.LEFT, false) })
        DeckButton(label = "↑", onClick = { terminalVm.sendArrow(ArrowDirection.UP, false) })
        DeckButton(label = "↓", onClick = { terminalVm.sendArrow(ArrowDirection.DOWN, false) })
        DeckButton(label = "→", onClick = { terminalVm.sendArrow(ArrowDirection.RIGHT, false) })
        DeckButton(label = "|", onClick = { terminalVm.write("|") })
        DeckButton(label = "~", onClick = { terminalVm.write("~") })
        DeckButton(label = "/", onClick = { terminalVm.write("/") })
        DeckButton(label = "-", onClick = { terminalVm.write("-") })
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

@Composable
private fun batteryColor(t: SystemTelemetry) = when {
    t.isCharging == true -> LocalDeckColors.current.success
    (t.batteryPercent ?: 100) <= 15 -> LocalDeckColors.current.warning
    else -> LocalDeckColors.current.textPrimary
}
