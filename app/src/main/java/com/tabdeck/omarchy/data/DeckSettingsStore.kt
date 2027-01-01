package com.tabdeck.omarchy.data

import android.content.Context
import android.content.SharedPreferences
import com.tabdeck.omarchy.input.DefaultKeymap
import com.tabdeck.omarchy.input.KeyChord
import com.tabdeck.omarchy.input.KeyCommand
import com.tabdeck.omarchy.input.Keymap

/** Persistent shell preferences: active theme, legibility mode, and key bindings. */
class DeckSettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeId: String?
        get() = prefs.getString(KEY_THEME, null)
        set(value) {
            prefs.edit().putString(KEY_THEME, value).apply()
        }

    var legibility: Boolean
        get() = prefs.getBoolean(KEY_LEGIBILITY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LEGIBILITY, value).apply()
        }

    /** HTTPS remote URL for the workspace repository (not a secret). */
    var gitRemote: String?
        get() = prefs.getString(KEY_GIT_REMOTE, null)
        set(value) {
            prefs.edit().putString(KEY_GIT_REMOTE, value).apply()
        }

    /** Returns the default bindings with any saved per-command overrides applied. */
    fun loadKeymap(): Keymap {
        val result = DefaultKeymap.bindings.toMutableMap()
        for (command in KeyCommand.entries) {
            val raw = prefs.getString(KEYMAP_PREFIX + command.name, null) ?: continue
            val chord = KeyChord.decode(raw) ?: continue
            result[command] = chord
        }
        return result
    }

    fun saveBinding(command: KeyCommand, chord: KeyChord) {
        prefs.edit().putString(KEYMAP_PREFIX + command.name, chord.encode()).apply()
    }

    fun resetKeymap() {
        val editor = prefs.edit()
        for (command in KeyCommand.entries) {
            editor.remove(KEYMAP_PREFIX + command.name)
        }
        editor.apply()
    }

    private companion object {
        const val PREFS_NAME = "deck_settings"
        const val KEY_THEME = "theme_id"
        const val KEY_LEGIBILITY = "legibility"
        const val KEY_GIT_REMOTE = "git_remote"
        const val KEYMAP_PREFIX = "keymap."
    }
}
