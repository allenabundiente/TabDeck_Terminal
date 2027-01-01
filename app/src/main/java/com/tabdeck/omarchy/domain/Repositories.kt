package com.tabdeck.omarchy.domain

import android.net.Uri
import com.johnan.terminal.core.TerminalEmulator
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitPanelState
import com.tabdeck.omarchy.model.GitStatus
import com.tabdeck.omarchy.model.PingResult
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.model.SystemTelemetry
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.model.WifiDiagnostics
import kotlinx.coroutines.flow.StateFlow

/**
 * Data/action layer contracts. The presentation layer reads these StateFlows
 * and calls actions, so theme swaps never touch business logic.
 */

interface TelemetryRepository {
    suspend fun sample(): SystemTelemetry
}

interface WifiRepository {
    suspend fun snapshot(): WifiDiagnostics
    suspend fun ping(host: String): PingResult
}

interface FilesRepository {
    val state: StateFlow<FileBrowserState>
    suspend fun open(path: String)
    suspend fun up()
    suspend fun setQuery(query: String)
    suspend fun create(name: String, directory: Boolean)
    suspend fun rename(path: String, newName: String)
    suspend fun delete(path: String)
    suspend fun select(path: String)
    suspend fun clearSelection()
    suspend fun importUris(uris: List<Uri>)
    suspend fun exportTo(uri: Uri, path: String)
    suspend fun clearError()
}

interface GitRepository {
    val status: StateFlow<GitStatus>
    val state: StateFlow<GitPanelState>
    suspend fun refresh()
    suspend fun initialize()
    suspend fun stage(path: String)
    suspend fun unstage(path: String)
    suspend fun commit(message: String)
    suspend fun showDiff(path: String)
    suspend fun setRemote(url: String)
    suspend fun saveToken(token: String)
    suspend fun clearToken()
    suspend fun push()
    suspend fun pull()
}

interface TerminalRepository {
    val session: StateFlow<TerminalSessionState>
    val emulator: TerminalEmulator
    fun start()
    fun write(data: String)
    fun resize(rows: Int, cols: Int)
    fun clear()
    fun restart()
}

interface VaultRepository {
    val vault: StateFlow<VaultState>

    /** Reloads vault progress and hashes from disk. */
    fun refresh()

    /** Matches a typed phrase against stored SHA-256 hashes. Unlocks on match. */
    fun unlockedFor(phrase: String): Subroutine?

    /** Stores the SHA-256 hash of a phrase for a subroutine and returns the digest. */
    fun savePhraseHash(subroutine: Subroutine, phrase: String): String

    fun markUnlocked(subroutine: Subroutine)
    fun recordBestWpm(wpm: Int)
    fun recordOrbitalScore(score: Int)
    fun recordBlockStackLines(lines: Int)
    fun recordSshChapter(chapter: Int)
}
