package com.tabdeck.omarchy.model

import android.graphics.Bitmap

/** Top-level view modes of the deck. */
enum class DeckMode(val label: String) {
    DECK("DECK"),
    FOCUS_SHELL("FOCUS"),
    INSPECTOR("INSPECT"),
    SUBROUTINE("SUBROUTINE"),
}

// ---------------------------------------------------------------- Files

data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
)

enum class PreviewKind { TEXT, IMAGE, BINARY, UNAVAILABLE }

data class FilePreview(
    val path: String,
    val kind: PreviewKind,
    val text: String? = null,
    val bitmap: Bitmap? = null,
    val message: String? = null,
    val truncated: Boolean = false,
)

data class FileBrowserState(
    val currentPath: String = "/",
    val entries: List<FileEntry> = emptyList(),
    val query: String = "",
    val selectedPath: String? = null,
    val preview: FilePreview? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

// ---------------------------------------------------------------- Git

data class GitStatus(
    val branch: String? = null,
    val isDirty: Boolean = false,
    val stagedCount: Int = 0,
    val modifiedCount: Int = 0,
    val untrackedCount: Int = 0,
    val error: String? = null,
) {
    companion object {
        val UNAVAILABLE = GitStatus(error = "Reading repository")
    }
}

data class GitFileChange(
    val path: String,
    /** A = added, M = modified, D = deleted, U = untracked */
    val code: String,
    val staged: Boolean,
)

data class GitCommit(
    val id: String,
    val message: String,
    val author: String,
    val timeMillis: Long,
)

data class GitPanelState(
    val status: GitStatus = GitStatus.UNAVAILABLE,
    val initialized: Boolean = false,
    val changes: List<GitFileChange> = emptyList(),
    val selectedPath: String? = null,
    val diff: String = "",
    val log: List<GitCommit> = emptyList(),
    val remoteUrl: String = "",
    val hasToken: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
)

// ---------------------------------------------------------------- Telemetry

data class SystemTelemetry(
    val cpuPercent: Float? = null,
    val cpuSource: String? = null,
    val ramUsedBytes: Long? = null,
    val ramTotalBytes: Long? = null,
    val storageFreeBytes: Long? = null,
    val storageTotalBytes: Long? = null,
    val batteryPercent: Int? = null,
    val batteryTemperatureC: Float? = null,
    val isCharging: Boolean? = null,
) {
    companion object {
        val UNAVAILABLE = SystemTelemetry()
    }
}

// ---------------------------------------------------------------- Wi-Fi

enum class PermissionState { UNKNOWN, GRANTED, DENIED }

data class WifiDiagnostics(
    val ssid: String? = null,
    val rssiDbm: Int? = null,
    val linkSpeedMbps: Int? = null,
    val bandLabel: String? = null,
    val ipAddress: String? = null,
    val gateway: String? = null,
    val dnsServers: List<String> = emptyList(),
    val permissionState: PermissionState = PermissionState.UNKNOWN,
    val locationEnabled: Boolean? = null,
    val wifiConnected: Boolean? = null,
    val error: String? = null,
) {
    companion object {
        val UNAVAILABLE = WifiDiagnostics(error = "Reading Wi-Fi state")
    }
}

data class PingResult(
    val latencyMs: Float? = null,
    val method: String? = null,
    val error: String? = null,
)

// ---------------------------------------------------------------- Terminal

data class TerminalSessionState(
    val isRunning: Boolean = false,
    val cwd: String? = null,
    val lastExitCode: Int? = null,
    val message: String = "PTY terminal engine arrives in Phase 3",
) {
    companion object {
        val IDLE = TerminalSessionState()
    }
}

// ---------------------------------------------------------------- Command Hub

enum class HubActionType {
    MODE,
    TOGGLE_LEGIBILITY,
    CYCLE_THEME,
    SET_THEME,
    EXPORT_THEME,
    RELOAD_THEMES,
    KEY_SETTINGS,
    PING,
    TELEMETRY,
    GIT_PANEL,
    OPEN_FOLDER,
    TERMINAL_CLEAR,
    RESTART_SHELL,
    INJECT,
    SCRIPT,
    LAUNCH_GAME,
}

data class HubAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val type: HubActionType,
    val payload: String = "",
    val shortcut: String? = null,
)

// ---------------------------------------------------------------- Vault / Subroutines

enum class Subroutine(val id: String, val title: String) {
    SSH_TRAINER("ssh_trainer", "SSH TRAINER"),
    ICE_BREAKER("ice_breaker", "ICE-BREAKER"),
    ORBITAL_VECTOR("orbital_vector", "ORBITAL VECTOR"),
    BLOCK_STACK("block_stack", "BLOCK STACK"),
}

data class VaultState(
    val unlocked: Set<Subroutine> = emptySet(),
    val sshChapter: Int = 0,
    val bestWpm: Int = 0,
    val orbitalHighScore: Int = 0,
    val blockStackLines: Int = 0,
)
