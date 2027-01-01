package com.tabdeck.omarchy.viewmodel

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import com.tabdeck.omarchy.OmarchyApp
import com.tabdeck.omarchy.data.DeckSettingsStore
import com.tabdeck.omarchy.input.KeyChord
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.input.Keymap
import com.tabdeck.omarchy.model.DeckMode
import com.tabdeck.omarchy.theme.DeckTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Shell-level UI state. Everything visual can be derived from this plus a DeckTheme. */
data class ShellUiState(
    val mode: DeckMode = DeckMode.DECK,
    val theme: DeckTheme,
    val legibility: Boolean = false,
    val hubOpen: Boolean = false,
    val settingsOpen: Boolean = false,
    /** Command waiting for the next key press while rebinding, or null. */
    val capturing: KeyCommand? = null,
    val keymap: Keymap = emptyMap(),
)

class DeckViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OmarchyApp).container
    private val store = DeckSettingsStore(application)
    private val packStore = container.themePackStore

    private val _uiState = MutableStateFlow(
        ShellUiState(
            theme = packStore.resolve(store.themeId),
            legibility = store.legibility,
            keymap = store.loadKeymap(),
        )
    )
    val uiState: StateFlow<ShellUiState> = _uiState.asStateFlow()

    /** Commands that the shell forwards to another layer (terminal, hub, games). */
    private val _events = MutableSharedFlow<KeyCommand>(extraBufferCapacity = 8)
    val events: SharedFlow<KeyCommand> = _events.asSharedFlow()

    /**
     * Global key dispatcher, called from Activity.dispatchKeyEvent before the
     * Compose tree or the terminal sees the event.
     * Returns true when the event was consumed.
     */
    fun handleKeyEvent(keyCode: Int, action: Int, metaState: Int, repeatCount: Int): Boolean {
        if (action != KeyEvent.ACTION_DOWN) return false
        val ctrl = (metaState and KeyEvent.META_CTRL_ON) != 0
        val shift = (metaState and KeyEvent.META_SHIFT_ON) != 0
        val alt = (metaState and KeyEvent.META_ALT_ON) != 0
        val state = _uiState.value

        // Rebind capture: the next key press becomes the new chord.
        val capturing = state.capturing
        if (capturing != null) {
            if (repeatCount > 0) return true
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                cancelCapture()
            } else {
                val chord = KeyChord(keyCode = keyCode, ctrl = ctrl, shift = shift, alt = alt)
                setBinding(capturing, chord)
                _uiState.update { it.copy(capturing = null) }
            }
            return true
        }

        // While shortcut settings are open, only Esc closes them; other keys are swallowed.
        if (state.settingsOpen) {
            if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
                closeSettings()
            }
            return true
        }

        val command = state.keymap.entries
            .firstOrNull { it.value.matches(keyCode, ctrl, shift, alt) }
            ?.key ?: return false

        // Swallow auto-repeat for app shortcuts so one press is one action.
        if (repeatCount > 0) return true
        perform(command)
        return true
    }

    /** Runs a command from a shortcut, hub entry, or touch button. */
    fun perform(command: KeyCommand) {
        when (command) {
            KeyCommand.TOGGLE_HUB -> _uiState.update { it.copy(hubOpen = !it.hubOpen) }
            KeyCommand.MODE_DECK -> selectMode(DeckMode.DECK)
            KeyCommand.MODE_FOCUS -> selectMode(DeckMode.FOCUS_SHELL)
            KeyCommand.MODE_INSPECTOR -> selectMode(DeckMode.INSPECTOR)
            KeyCommand.MODE_SUBROUTINE -> selectMode(DeckMode.SUBROUTINE)
            KeyCommand.CLEAR_TERMINAL -> _events.tryEmit(command)
            KeyCommand.TOGGLE_LEGIBILITY -> toggleLegibility()
            KeyCommand.CYCLE_THEME -> cycleTheme()
            KeyCommand.CLOSE_OR_EXIT -> onCloseOrExit()
        }
    }

    fun selectMode(mode: DeckMode) {
        _uiState.update { it.copy(mode = mode, hubOpen = false) }
    }

    fun closeHub() {
        _uiState.update { it.copy(hubOpen = false) }
    }

    fun openSettings() {
        _uiState.update { it.copy(hubOpen = false, settingsOpen = true, capturing = null) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(settingsOpen = false, capturing = null) }
    }

    fun beginCapture(command: KeyCommand) {
        _uiState.update { it.copy(capturing = command) }
    }

    fun cancelCapture() {
        _uiState.update { it.copy(capturing = null) }
    }

    fun toggleLegibility() {
        val next = !_uiState.value.legibility
        store.legibility = next
        _uiState.update { it.copy(legibility = next) }
    }

    fun allThemes(): List<DeckTheme> = packStore.allThemes()

    fun cycleTheme() {
        val themes = allThemes()
        val index = themes.indexOfFirst { it.id == _uiState.value.theme.id }
        val next = if (index < 0) themes.first() else themes[(index + 1) % themes.size]
        applyTheme(next)
    }

    fun setTheme(themeId: String) {
        applyTheme(packStore.resolve(themeId))
    }

    private fun applyTheme(theme: DeckTheme) {
        store.themeId = theme.id
        _uiState.update { it.copy(theme = theme) }
    }

    /** Reloads JSON theme packs from .deck/themes and re-applies the active theme. */
    fun reloadThemes() {
        val refreshed = packStore.resolve(_uiState.value.theme.id)
        _uiState.update { it.copy(theme = refreshed) }
    }

    /** Writes the current theme as an editable JSON pack. Returns a status message. */
    fun exportThemePack(themeId: String): String {
        val theme = allThemes().firstOrNull { it.id == themeId }
            ?: return "Theme not found: $themeId"
        return try {
            val file = packStore.save(theme)
            reloadThemes()
            "Theme pack saved: ${file.absolutePath}"
        } catch (e: Exception) {
            "Theme export failed: ${e.message ?: "error"}"
        }
    }

    /** Saves a binding. If the chord is already used, the two commands swap chords. */
    fun setBinding(command: KeyCommand, chord: KeyChord) {
        val current = _uiState.value.keymap
        val old = current[command]
        val conflict = current.entries.firstOrNull { it.key != command && it.value == chord }?.key
        store.saveBinding(command, chord)
        if (conflict != null && old != null) store.saveBinding(conflict, old)
        _uiState.update { state ->
            val map = state.keymap.toMutableMap()
            if (conflict != null && old != null) map[conflict] = old
            map[command] = chord
            state.copy(keymap = map)
        }
    }

    fun resetKeymap() {
        store.resetKeymap()
        _uiState.update { it.copy(keymap = store.loadKeymap(), capturing = null) }
    }

    private fun onCloseOrExit() {
        val state = _uiState.value
        when {
            state.settingsOpen -> closeSettings()
            state.hubOpen -> closeHub()
            state.mode == DeckMode.SUBROUTINE -> {
                selectMode(DeckMode.DECK)
                _events.tryEmit(KeyCommand.CLOSE_OR_EXIT)
            }
            else -> Unit
        }
    }
}
