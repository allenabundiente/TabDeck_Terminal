package com.tabdeck.omarchy.data

import android.content.Context
import com.tabdeck.omarchy.domain.FilesRepository
import com.tabdeck.omarchy.domain.GitRepository
import com.tabdeck.omarchy.domain.TelemetryRepository
import com.tabdeck.omarchy.domain.TerminalRepository
import com.tabdeck.omarchy.domain.UnavailableGitRepository
import com.tabdeck.omarchy.domain.UnavailableTerminalRepository
import com.tabdeck.omarchy.domain.UnavailableVaultRepository
import com.tabdeck.omarchy.domain.VaultRepository
import com.tabdeck.omarchy.domain.WifiRepository
import java.io.File

/** Manual dependency container. Repositories are shared by all ViewModels. */
class AppContainer(context: Context) {

    val workspaceDir: File = File(context.filesDir, "workspace").apply { mkdirs() }
    val deckDir: File = File(context.filesDir, ".deck").apply { mkdirs() }

    val telemetryRepository: TelemetryRepository = AndroidTelemetryRepository(context)
    val wifiRepository: WifiRepository = AndroidWifiRepository(context)
    val filesRepository: FilesRepository = WorkspaceFilesRepository(context, workspaceDir)

    // Replaced by real implementations in Phase 3 (terminal), Phase 4 (git), Phase 7 (vault).
    val gitRepository: GitRepository = UnavailableGitRepository()
    val terminalRepository: TerminalRepository = UnavailableTerminalRepository()
    val vaultRepository: VaultRepository = UnavailableVaultRepository()
}
