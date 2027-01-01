package com.tabdeck.omarchy.data

import android.content.Context
import com.johnan.terminal.core.TerminalEmulator
import com.johnan.terminal.core.terminalConfig
import com.tabdeck.omarchy.domain.TerminalRepository
import com.tabdeck.omarchy.model.TerminalSessionState
import com.tabdeck.omarchy.terminal.NativePty
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Local PTY shell. Runs bundled BusyBox ash from nativeLibraryDir (extracted
 * by Android from jniLibs, the only place Android allows exec for app files).
 * If BusyBox is missing, it falls back to /system/bin/sh so the terminal still
 * works, and says so in the session state.
 *
 * BusyBox ash runs applets in standalone mode, so no executable symlinks are
 * needed in PATH. Symlinks are still recreated in <HOME>/.deck/bin for tools
 * that inspect PATH, but they are never executed from writable storage.
 */
class PtyTerminalRepository(
    context: Context,
    private val workspaceDir: File,
    private val deckDir: File,
) : TerminalRepository {

    private val appContext = context.applicationContext
    private val nativeLibraryDir: String = appContext.applicationInfo.nativeLibraryDir
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    private val busybox = File(nativeLibraryDir, "libbusybox.so")

    override val emulator: TerminalEmulator = TerminalEmulator(
        config = terminalConfig {
            initialRows = 24
            initialCols = 80
            maxScrollback = 2000
            cursorBlinkingDefault = true
        },
        onTerminalResponse = { response -> writeRaw(response.toByteArray(Charsets.UTF_8)) },
    )

    private val _session = MutableStateFlow(TerminalSessionState(message = "Starting local shell..."))
    override val session: StateFlow<TerminalSessionState> = _session.asStateFlow()

    private var fd: Int = -1
    private var readerJob: Job? = null
    private var lastRows = 24
    private var lastCols = 80
    @Volatile
    private var started = false
    @Volatile
    private var sessionJob: Job? = null

    override fun start() {
        if (started) return
        started = true
        launchSession()
    }

    override fun restart() {
        if (fd >= 0 || sessionJob?.isActive == true) return
        _session.value = TerminalSessionState(message = "Restarting local shell...")
        launchSession()
    }

    /** Runs one PTY session. Any Throwable (also UnsatisfiedLinkError) stays in the session state. */
    private fun launchSession(forceSystemShell: Boolean = false) {
        sessionJob = scope.launch {
            try {
                runSession(forceSystemShell)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val current = fd
                fd = -1
                if (current >= 0) {
                    try {
                        NativePty.close(current)
                    } catch (_: Throwable) {
                    }
                }
                sessionJob = null
                _session.update {
                    it.copy(
                        isRunning = false,
                        message = "Shell failed: ${t.message ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    private suspend fun runSession(forceSystemShell: Boolean = false) {
        workspaceDir.mkdirs()
        deckDir.mkdirs()
        recreateAppletSymlinks()

        val haveBusybox = busybox.exists() && busybox.canRead()
        val useBusybox = haveBusybox && !forceSystemShell
        val exePath = if (useBusybox) busybox.absolutePath else "/system/bin/sh"
        val shellLabel = when {
            useBusybox -> "busybox ash (bundled)"
            haveBusybox -> "/system/bin/sh (system fallback, BusyBox blocked: exit 159)"
            else -> "/system/bin/sh (system fallback)"
        }

        val home = appContext.filesDir.absolutePath
        val env = arrayOf(
            "TERM=xterm-256color",
            "HOME=$home",
            "PATH=$nativeLibraryDir:/system/bin",
            "SHELL=$exePath",
            "LANG=C.UTF-8",
            "PWD=${workspaceDir.absolutePath}",
            // OSC 7 lets the emulator report CWD to the status strip; \w and \$ are ash prompt escapes.
            "PS1=\u001b]7;file://localhost\\w\u0007omarchy:\\w\\$ ",
        )
        val argv = arrayOf("sh", "-i")

        val opened = NativePty.open(
            exePath = exePath,
            argv = argv,
            env = env,
            cwd = workspaceDir.absolutePath,
            rows = lastRows,
            cols = lastCols,
        )
        if (opened < 0) {
            _session.value = TerminalSessionState(
                isRunning = false,
                cwd = workspaceDir.absolutePath,
                message = "Could not open a local PTY. Shell: $shellLabel. Tap RESTART to try again.",
            )
            return
        }
        fd = opened
        _session.value = TerminalSessionState(
            isRunning = true,
            cwd = workspaceDir.absolutePath,
            message = "Shell running: $shellLabel",
        )

        // Mirror emulator CWD into the session state when the shell reports OSC 7.
        val cwdJob = scope.launch {
            try {
                emulator.currentWorkingDirectory.collect { cwd ->
                    if (cwd != null) _session.update { it.copy(cwd = cwd) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // CWD in the status strip is optional.
            }
        }

        val buffer = ByteArray(8192)
        try {
            while (true) {
                val n = NativePty.read(opened, buffer, buffer.size)
                if (n <= 0) break
                emulator.processOutput(String(buffer, 0, n, Charsets.UTF_8))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Fall through to exit handling.
        } finally {
            cwdJob.cancel()
            val exit = NativePty.exitStatus(opened)
            NativePty.close(opened)
            fd = -1
            // Exit 159 = 128 + SIGSYS: Android's app seccomp filter killed BusyBox.
            // Fall back to the system shell once, and say so in the session message.
            if (useBusybox && exit == 159) {
                emulator.processOutputSync("\r\n[BusyBox was blocked by this device (exit 159). Starting /system/bin/sh instead.]\r\n")
                _session.update {
                    it.copy(
                        isRunning = false,
                        lastExitCode = 159,
                        message = "BusyBox blocked (exit 159). Switching to /system/bin/sh...",
                    )
                }
                runSession(forceSystemShell = true)
                return
            }
            sessionJob = null
            _session.update {
                it.copy(
                    isRunning = false,
                    lastExitCode = exit.takeIf { code -> code >= 0 },
                    message = "Session ended (exit ${if (exit >= 0) exit else "?"}). Tap RESTART to start a new shell.",
                )
            }
        }
    }

    /**
     * Recreates applet symlinks after app updates. They live in app-private
     * storage for tooling and discoverability only; the shell never executes
     * them from there (SEE hints in the project notes).
     */
    private fun recreateAppletSymlinks() {
        if (!busybox.exists()) return
        val binDir = File(deckDir, "bin")
        binDir.mkdirs()
        val stamp = File(binDir, ".stamp")
        // The native lib is re-extracted on every update; its mtime changes.
        val expected = "${busybox.lastModified()}:${busybox.length()}"
        if (stamp.exists() && stamp.readText() == expected) return
        val applets = listOf(
            "sh", "ash", "ls", "cp", "mv", "rm", "mkdir", "rmdir", "cat", "echo", "grep",
            "find", "sed", "awk", "tar", "vi", "chmod", "chown", "touch", "head", "tail",
            "wc", "sort", "uniq", "cut", "tr", "tee", "date", "env", "pwd", "whoami", "id",
            "uname", "df", "du", "ps", "kill", "sleep", "which", "xargs", "diff", "patch",
        )
        for (name in applets) {
            val link = File(binDir, name)
            try {
                if (link.exists()) link.delete()
                // Symlink target is the nativeLibraryDir binary (never a copy in writable storage).
                android.system.Os.symlink(busybox.absolutePath, link.absolutePath)
            } catch (_: Throwable) {
                // Best effort.
            }
        }
        try {
            stamp.writeText(expected)
        } catch (_: Throwable) {
            // Best effort.
        }
    }

    override fun write(data: String) {
        writeRaw(data.toByteArray(Charsets.UTF_8))
    }

    private fun writeRaw(bytes: ByteArray) {
        val current = fd
        if (current < 0) return
        try {
            NativePty.write(current, bytes, 0, bytes.size)
        } catch (_: Throwable) {
            // Shell may have exited between checks, or libpty is missing.
        }
    }

    override fun resize(rows: Int, cols: Int) {
        if (rows <= 0 || cols <= 0) return
        if (rows == lastRows && cols == lastCols) return
        lastRows = rows
        lastCols = cols
        scope.launch {
            try {
                emulator.resize(rows, cols)
            } catch (_: Throwable) {
            }
            val current = fd
            if (current >= 0) {
                try {
                    NativePty.resize(current, rows, cols)
                } catch (_: Throwable) {
                }
            }
        }
    }

    override fun clear() {
        emulator.processOutputSync("\u001b[2J\u001b[3J\u001b[H")
    }
}
