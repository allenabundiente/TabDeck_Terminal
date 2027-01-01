package com.tabdeck.omarchy.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.johnan.terminal.core.ArrowDirection
import com.tabdeck.omarchy.OmarchyApp
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitPanelState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.PingResult
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.model.WifiDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One ViewModel per domain. Telemetry and Wi-Fi use WhileSubscribed flows, so
 * polling stops when the UI is not visible (backgrounded app or another mode).
 */
class TelemetryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.telemetryRepository

    val telemetry: StateFlow<SystemTelemetry> = flow {
        while (true) {
            emit(repository.sample())
            delay(POLL_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SystemTelemetry.UNAVAILABLE)

    private companion object {
        const val POLL_MS = 1_500L
    }
}

class WifiViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.wifiRepository

    private val _rssiHistory = MutableStateFlow<List<Float>>(emptyList())
    val rssiHistory: StateFlow<List<Float>> = _rssiHistory.asStateFlow()

    private val _latencyHistory = MutableStateFlow<List<Float>>(emptyList())
    val latencyHistory: StateFlow<List<Float>> = _latencyHistory.asStateFlow()

    private val _ping = MutableStateFlow<PingResult?>(null)
    val ping: StateFlow<PingResult?> = _ping.asStateFlow()

    private val _pinging = MutableStateFlow(false)
    val pinging: StateFlow<Boolean> = _pinging.asStateFlow()

    val diagnostics: StateFlow<WifiDiagnostics> = flow {
        while (true) {
            emit(repository.snapshot())
            delay(POLL_MS)
        }
    }
        .onEach { d ->
            val rssi = d.rssiDbm
            if (rssi != null) {
                _rssiHistory.update { (it + rssi.toFloat()).takeLast(HISTORY_SIZE) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WifiDiagnostics.UNAVAILABLE)

    fun runPing() {
        if (_pinging.value) return
        viewModelScope.launch {
            _pinging.value = true
            val host = diagnostics.value.gateway?.takeIf { it.isNotBlank() } ?: FALLBACK_HOST
            val result = repository.ping(host)
            _ping.value = result
            result.latencyMs?.let { ms ->
                _latencyHistory.update { (it + ms).takeLast(HISTORY_SIZE) }
            }
            _pinging.value = false
        }
    }

    fun refresh() {
        viewModelScope.launch { /* Polling resumes on the next tick; stateIn restarts when visible. */ }
    }

    private companion object {
        const val POLL_MS = 2_000L
        const val HISTORY_SIZE = 40
        const val FALLBACK_HOST = "1.1.1.1"
    }
}

class FilesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.filesRepository
    val state: StateFlow<FileBrowserState> = repository.state

    fun open(path: String) = viewModelScope.launch { repository.open(path) }
    fun up() = viewModelScope.launch { repository.up() }
    fun setQuery(query: String) = viewModelScope.launch { repository.setQuery(query) }
    fun create(name: String, directory: Boolean) = viewModelScope.launch { repository.create(name, directory) }
    fun rename(path: String, newName: String) = viewModelScope.launch { repository.rename(path, newName) }
    fun delete(path: String) = viewModelScope.launch { repository.delete(path) }
    fun select(path: String) = viewModelScope.launch { repository.select(path) }
    fun clearSelection() = viewModelScope.launch { repository.clearSelection() }
    fun importUris(uris: List<Uri>) = viewModelScope.launch { repository.importUris(uris) }
    fun exportTo(uri: Uri, path: String) = viewModelScope.launch { repository.exportTo(uri, path) }
    fun clearError() = viewModelScope.launch { repository.clearError() }
}

class TerminalViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.terminalRepository
    val session: StateFlow<TerminalSessionState> = repository.session
    val emulator = repository.emulator

    init {
        repository.start()
    }

    fun write(data: String) = repository.write(data)

    fun sendArrow(direction: ArrowDirection, shift: Boolean) {
        val letter = when (direction) {
            ArrowDirection.UP -> "A"
            ArrowDirection.DOWN -> "B"
            ArrowDirection.RIGHT -> "C"
            ArrowDirection.LEFT -> "D"
        }
        // xterm modifier 2 = shift.
        repository.write(if (shift) "\u001b[1;2$letter" else "\u001b[$letter")
    }

    fun resize(rows: Int, cols: Int) = repository.resize(rows, cols)
    fun clear() = repository.clear()
    fun restart() = repository.restart()
}

class GitViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.gitRepository
    val status: StateFlow<GitStatus> = repository.status
    val state: StateFlow<GitPanelState> = repository.state

    fun refresh() = viewModelScope.launch { repository.refresh() }
    fun initialize() = viewModelScope.launch { repository.initialize() }
    fun stage(path: String) = viewModelScope.launch { repository.stage(path) }
    fun unstage(path: String) = viewModelScope.launch { repository.unstage(path) }
    fun commit(message: String) = viewModelScope.launch { repository.commit(message) }
    fun showDiff(path: String) = viewModelScope.launch { repository.showDiff(path) }
    fun setRemote(url: String) = viewModelScope.launch { repository.setRemote(url) }
    fun saveToken(token: String) = viewModelScope.launch { repository.saveToken(token) }
    fun clearToken() = viewModelScope.launch { repository.clearToken() }
    fun push() = viewModelScope.launch { repository.push() }
    fun pull() = viewModelScope.launch { repository.pull() }
}

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as OmarchyApp).container.vaultRepository
    val vault: StateFlow<VaultState> = repository.vault

    private val _activeGame = MutableStateFlow<Subroutine?>(null)
    val activeGame: StateFlow<Subroutine?> = _activeGame.asStateFlow()

    private val _lastHash = MutableStateFlow<String?>(null)
    val lastHash: StateFlow<String?> = _lastHash.asStateFlow()

    private val _hashError = MutableStateFlow<String?>(null)
    val hashError: StateFlow<String?> = _hashError.asStateFlow()

    fun refresh() = repository.refresh()

    fun setActiveGame(subroutine: Subroutine?) {
        _activeGame.value = subroutine
    }

    /** Returns the unlocked subroutine when the phrase hash matches; unlocks it. */
    fun tryUnlock(phrase: String): Subroutine? = repository.unlockedFor(phrase)

    /** Generates and stores a SHA-256 hash for the phrase under a subroutine. */
    fun generateHash(subroutine: Subroutine, phrase: String) {
        try {
            _lastHash.value = repository.savePhraseHash(subroutine, phrase)
            _hashError.value = null
        } catch (e: Exception) {
            _hashError.value = e.message ?: "Hash failed"
        }
    }

    fun clearHashTool() {
        _lastHash.value = null
        _hashError.value = null
    }

    fun recordWpm(wpm: Int) = repository.recordBestWpm(wpm)
    fun recordOrbitalScore(score: Int) = repository.recordOrbitalScore(score)
    fun recordBlockStackLines(lines: Int) = repository.recordBlockStackLines(lines)
    fun recordSshChapter(chapter: Int) = repository.recordSshChapter(chapter)
}
