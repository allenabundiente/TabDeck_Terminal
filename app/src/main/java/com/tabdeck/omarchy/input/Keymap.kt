package com.tabdeck.omarchy.input

import android.view.KeyEvent

/** Every rebindable shortcut in the app. */
enum class KeyCommand(val title: String, val description: String) {
    TOGGLE_HUB("Command hub", "Open or close the command hub"),
    MODE_DECK("Deck view", "Switch to Deck"),
    MODE_FOCUS("Focus shell", "Switch to Focus Shell"),
    MODE_INSPECTOR("Inspector", "Switch to Inspector"),
    MODE_SUBROUTINE("Subroutine", "Switch to the active subroutine"),
    CLEAR_TERMINAL("Clear terminal", "Clear the active terminal"),
    TOGGLE_LEGIBILITY("Legibility mode", "Turn off scanlines and boost text contrast"),
    CYCLE_THEME("Cycle theme", "Switch to the next theme preset"),
    CLOSE_OR_EXIT("Close / exit", "Close the hub, or leave a subroutine"),
}

/** A key plus modifier flags. Key codes are android.view.KeyEvent constants. */
data class KeyChord(
    val keyCode: Int,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
) {
    fun matches(otherKeyCode: Int, otherCtrl: Boolean, otherShift: Boolean, otherAlt: Boolean): Boolean =
        keyCode == otherKeyCode && ctrl == otherCtrl && shift == otherShift && alt == otherAlt

    fun encode(): String = "$keyCode,$ctrl,$shift,$alt"

    fun label(): String = buildString {
        if (ctrl) append("Ctrl+")
        if (alt) append("Alt+")
        if (shift) append("Shift+")
        append(keyName(keyCode))
    }

    companion object {
        fun decode(raw: String): KeyChord? {
            val parts = raw.split(',')
            if (parts.size != 4) return null
            val code = parts[0].toIntOrNull() ?: return null
            return KeyChord(
                keyCode = code,
                ctrl = parts[1].toBoolean(),
                shift = parts[2].toBoolean(),
                alt = parts[3].toBoolean(),
            )
        }

        fun keyName(code: Int): String = when (code) {
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_ENTER -> "ENTER"
            KeyEvent.KEYCODE_TAB -> "TAB"
            KeyEvent.KEYCODE_DEL -> "BACKSPACE"
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (code - KeyEvent.KEYCODE_A)).toString()
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> ('0' + (code - KeyEvent.KEYCODE_0)).toString()
            else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
        }
    }
}

typealias Keymap = Map<KeyCommand, KeyChord>

object DefaultKeymap {
    val bindings: Keymap = mapOf(
        KeyCommand.TOGGLE_HUB to KeyChord(KeyEvent.KEYCODE_SPACE, ctrl = true),
        KeyCommand.MODE_DECK to KeyChord(KeyEvent.KEYCODE_1, ctrl = true),
        KeyCommand.MODE_FOCUS to KeyChord(KeyEvent.KEYCODE_2, ctrl = true),
        KeyCommand.MODE_INSPECTOR to KeyChord(KeyEvent.KEYCODE_3, ctrl = true),
        KeyCommand.MODE_SUBROUTINE to KeyChord(KeyEvent.KEYCODE_4, ctrl = true),
        KeyCommand.CLEAR_TERMINAL to KeyChord(KeyEvent.KEYCODE_L, ctrl = true),
        KeyCommand.TOGGLE_LEGIBILITY to KeyChord(KeyEvent.KEYCODE_T, ctrl = true),
        KeyCommand.CYCLE_THEME to KeyChord(KeyEvent.KEYCODE_T, ctrl = true, shift = true),
        KeyCommand.CLOSE_OR_EXIT to KeyChord(KeyEvent.KEYCODE_ESCAPE),
    )
}
