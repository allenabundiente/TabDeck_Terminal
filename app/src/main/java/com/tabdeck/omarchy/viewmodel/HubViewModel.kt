package com.tabdeck.omarchy.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tabdeck.omarchy.OmarchyApp
import com.tabdeck.omarchy.model.DeckMode
import com.tabdeck.omarchy.model.HubAction
import com.tabdeck.omarchy.model.HubActionType
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.theme.DeckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Supplies the filterable command hub list: view switches, diagnostics, git,
 * theme switches, workspace folders and user scripts from <HOME>/.deck/scripts.
 */
class HubViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OmarchyApp).container
    private val scriptsDir = File(container.deckDir, "scripts").apply { mkdirs() }
    private val workspaceDir = container.workspaceDir

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _scripts = MutableStateFlow<List<File>>(emptyList())
    private val _folders = MutableStateFlow<List<String>>(emptyList())
    private val _themes = MutableStateFlow<List<DeckTheme>>(container.themePackStore.allThemes())
    private val vault = container.vaultRepository.vault

    /** User-visible notice shown by the hub (for example ACCESS GRANTED in Phase 7). */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val actions: StateFlow<List<HubAction>> = combine(
        _scripts,
        _folders,
        _themes,
        vault,
    ) { scripts, folders, themes, vaultState ->
        buildActions(scripts, folders, themes, vaultState.unlocked)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        buildActions(emptyList(), emptyList(), _themes.value, vault.value.unlocked),
    )

    init {
        viewModelScope.launch { ensureStarterScript() }
        refresh()
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun setNotice(value: String?) {
        _notice.value = value
    }

    fun refresh() {
        viewModelScope.launch {
            val themes = withContext(Dispatchers.IO) { container.themePackStore.allThemes() }
            val (scripts, folders) = withContext(Dispatchers.IO) {
                scriptsDir.mkdirs()
                val scripts = (scriptsDir.listFiles() ?: emptyArray())
                    .filter { it.isFile && it.name.endsWith(".sh", ignoreCase = true) }
                    .sortedBy { it.name.lowercase() }
                val folders = (workspaceDir.listFiles() ?: emptyArray())
                    .filter { it.isDirectory && !it.name.startsWith(".") }
                    .map { "/${it.name}" }
                    .sorted()
                    .take(8)
                scripts to folders
            }
            _scripts.value = scripts
            _folders.value = folders
            _themes.value = themes
        }
    }

    private fun ensureStarterScript() {
        if (scriptsDir.listFiles().isNullOrEmpty()) {
            try {
                File(scriptsDir, "deck-info.sh").writeText(STARTER_SCRIPT)
            } catch (_: Exception) {
                // Best effort.
            }
        }
    }

    private fun buildActions(
        scripts: List<File>,
        folders: List<String>,
        themes: List<DeckTheme>,
        unlocked: Set<Subroutine>,
    ): List<HubAction> {
        val list = mutableListOf<HubAction>()
        list += HubAction(
            id = "mode_deck", title = "Deck view",
            subtitle = "Telemetry, Wi-Fi, terminal and previews",
            category = "VIEW", type = HubActionType.MODE, payload = DeckMode.DECK.name,
        )
        list += HubAction(
            id = "mode_focus", title = "Focus shell",
            subtitle = "Full-width PTY terminal",
            category = "VIEW", type = HubActionType.MODE, payload = DeckMode.FOCUS_SHELL.name,
        )
        list += HubAction(
            id = "mode_inspector", title = "Inspector",
            subtitle = "File browser, previews and Git panel",
            category = "VIEW", type = HubActionType.MODE, payload = DeckMode.INSPECTOR.name,
        )
        list += HubAction(
            id = "mode_sub", title = "Subroutine deck",
            subtitle = "Vault, hash tool and unlocked games",
            category = "VIEW", type = HubActionType.MODE, payload = DeckMode.SUBROUTINE.name,
        )
        // Hidden VAULT entries appear only after a subroutine has been unlocked.
        unlocked.forEach { sub ->
            list += HubAction(
                id = "game_${sub.id}",
                title = "VAULT // ${sub.title}",
                subtitle = "Launch unlocked subroutine",
                category = "VAULT",
                type = HubActionType.LAUNCH_GAME,
                payload = sub.id,
            )
        }
        list += HubAction(
            id = "ping", title = "Run Wi-Fi ping test",
            subtitle = "ICMP ping to gateway, TCP fallback, rolling graph",
            category = "NETWORK", type = HubActionType.PING,
        )
        list += HubAction(
            id = "telemetry", title = "Battery and storage check",
            subtitle = "Open live system telemetry",
            category = "SYSTEM", type = HubActionType.TELEMETRY,
        )
        list += HubAction(
            id = "git", title = "Inspect Git status",
            subtitle = "Open Inspector and refresh the repository",
            category = "GIT", type = HubActionType.GIT_PANEL,
        )
        list += HubAction(
            id = "keymap", title = "Rebind keyboard shortcuts",
            subtitle = "Change or reset shortcut keys (Ctrl+T, Ctrl+Shift+T, Ctrl+Space...)",
            category = "INPUT", type = HubActionType.KEY_SETTINGS,
        )
        list += HubAction(
            id = "legibility", title = "Toggle legibility mode",
            subtitle = "Scanline-free, higher-contrast text",
            category = "DISPLAY", type = HubActionType.TOGGLE_LEGIBILITY,
        )
        list += HubAction(
            id = "theme_next", title = "Cycle theme",
            subtitle = "Next skin: Cyan, Amber, Red",
            category = "THEME", type = HubActionType.CYCLE_THEME,
        )
        themes.forEach { theme ->
            list += HubAction(
                id = "theme_${theme.id}",
                title = "Theme: ${theme.displayName}",
                subtitle = "Apply this skin",
                category = "THEME",
                type = HubActionType.SET_THEME,
                payload = theme.id,
            )
        }
        list += HubAction(
            id = "theme_reload",
            title = "Reload theme packs",
            subtitle = "Read JSON skins from .deck/themes/*.json",
            category = "THEME",
            type = HubActionType.RELOAD_THEMES,
        )
        themes.forEach { theme ->
            list += HubAction(
                id = "theme_export_${theme.id}",
                title = "Export theme JSON: ${theme.displayName}",
                subtitle = "Write .deck/themes/${theme.id}.json to edit or share",
                category = "THEME",
                type = HubActionType.EXPORT_THEME,
                payload = theme.id,
            )
        }
        list += HubAction(
            id = "clear", title = "Clear terminal",
            subtitle = "Clear the active PTY screen",
            category = "TERMINAL", type = HubActionType.TERMINAL_CLEAR,
        )
        list += HubAction(
            id = "restart", title = "Restart shell",
            subtitle = "Start a new PTY shell in the workspace",
            category = "TERMINAL", type = HubActionType.RESTART_SHELL,
        )
        folders.forEach { path ->
            list += HubAction(
                id = "folder_$path",
                title = "Open folder $path",
                subtitle = "Jump to this workspace folder in Inspector",
                category = "FOLDER",
                type = HubActionType.OPEN_FOLDER,
                payload = path,
            )
        }
        scripts.forEach { script ->
            list += HubAction(
                id = "script_${script.name}",
                title = "Run script: ${script.name}",
                subtitle = "Inject: sh ${shellQuote(script.absolutePath)}",
                category = "SCRIPT",
                type = HubActionType.SCRIPT,
                payload = script.absolutePath,
            )
        }
        return list
    }

    companion object {
        fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

        private val STARTER_SCRIPT = """
            #!/system/bin/sh
            # Starter script for the Omarchy-Tab command hub.
            # Runs with the bundled BusyBox sh. Add more .sh files to this folder.
            echo "OMARCHY-TAB // DECK INFO"
            uname -a
            echo
            echo "WORKSPACE"
            ls -la
            echo
            echo "STORAGE"
            df -h . 2>/dev/null
        """.trimIndent() + "\n"
    }
}
