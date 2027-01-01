package com.tabdeck.omarchy.domain

import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.model.WifiDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Data/action layer contracts. The presentation layer only reads these StateFlows
 * and calls actions, so theme swaps never touch business logic.
 *
 * Phase 1 provides no-op implementations that report honest "unavailable" states.
 * Later phases replace the implementations without changing the UI contracts.
 */

interface TelemetryRepository {
    val telemetry: StateFlow<SystemTelemetry>
}

interface WifiRepository {
    val diagnostics: StateFlow<WifiDiagnostics>
}

interface FilesRepository {
    val state: StateFlow<FileBrowserState>
}

interface GitRepository {
    val status: StateFlow<GitStatus>
}

interface TerminalRepository {
    val session: StateFlow<TerminalSessionState>
}

interface VaultRepository {
    val vault: StateFlow<VaultState>
}

// ---------------------------------------------------------------- Phase 1 stubs

class UnavailableTelemetryRepository : TelemetryRepository {
    override val telemetry: StateFlow<SystemTelemetry> = MutableStateFlow(SystemTelemetry.UNAVAILABLE)
}

class UnavailableWifiRepository : WifiRepository {
    override val diagnostics: StateFlow<WifiDiagnostics> = MutableStateFlow(WifiDiagnostics.UNAVAILABLE)
}

class UnavailableFilesRepository : FilesRepository {
    override val state: StateFlow<FileBrowserState> = MutableStateFlow(FileBrowserState())
}

class UnavailableGitRepository : GitRepository {
    override val status: StateFlow<GitStatus> = MutableStateFlow(GitStatus.UNAVAILABLE)
}

class UnavailableTerminalRepository : TerminalRepository {
    override val session: StateFlow<TerminalSessionState> = MutableStateFlow(TerminalSessionState.IDLE)
}

class UnavailableVaultRepository : VaultRepository {
    override val vault: StateFlow<VaultState> = MutableStateFlow(VaultState())
}
