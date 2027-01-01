package com.tabdeck.omarchy.viewmodel

import androidx.lifecycle.ViewModel
import com.tabdeck.omarchy.domain.FilesRepository
import com.tabdeck.omarchy.domain.GitRepository
import com.tabdeck.omarchy.domain.TelemetryRepository
import com.tabdeck.omarchy.domain.TerminalRepository
import com.tabdeck.omarchy.domain.UnavailableFilesRepository
import com.tabdeck.omarchy.domain.UnavailableGitRepository
import com.tabdeck.omarchy.domain.UnavailableTelemetryRepository
import com.tabdeck.omarchy.domain.UnavailableTerminalRepository
import com.tabdeck.omarchy.domain.UnavailableVaultRepository
import com.tabdeck.omarchy.domain.UnavailableWifiRepository
import com.tabdeck.omarchy.domain.VaultRepository
import com.tabdeck.omarchy.domain.WifiRepository
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.model.WifiDiagnostics
import kotlinx.coroutines.flow.StateFlow

/**
 * One ViewModel per domain. Each exposes only StateFlow state to the UI.
 * Real repositories are injected in later phases; the default stubs keep
 * Phase 1 honest by reporting "N/A" instead of invented values.
 */

class TelemetryViewModel(
    repository: TelemetryRepository = UnavailableTelemetryRepository(),
) : ViewModel() {
    val telemetry: StateFlow<SystemTelemetry> = repository.telemetry
}

class WifiViewModel(
    repository: WifiRepository = UnavailableWifiRepository(),
) : ViewModel() {
    val diagnostics: StateFlow<WifiDiagnostics> = repository.diagnostics
}

class FilesViewModel(
    repository: FilesRepository = UnavailableFilesRepository(),
) : ViewModel() {
    val state: StateFlow<FileBrowserState> = repository.state
}

class GitViewModel(
    repository: GitRepository = UnavailableGitRepository(),
) : ViewModel() {
    val status: StateFlow<GitStatus> = repository.status
}

class TerminalViewModel(
    repository: TerminalRepository = UnavailableTerminalRepository(),
) : ViewModel() {
    val session: StateFlow<TerminalSessionState> = repository.session
}

class VaultViewModel(
    repository: VaultRepository = UnavailableVaultRepository(),
) : ViewModel() {
    val vault: StateFlow<VaultState> = repository.vault
}
