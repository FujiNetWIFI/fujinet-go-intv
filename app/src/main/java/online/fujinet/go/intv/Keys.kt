package online.fujinet.go.intv

import android.view.InputDevice
import android.view.KeyEvent
import online.fujinet.go.intv.core.Native

/** Hardware keys as the session's keysyms (intvsession.h): Android's key codes
 *  are the physical keys of a US keyboard, so a key stays where it is on any. */
object Keys {
    private const val FIRST = 0x1000
    val ESCAPE = symbol(KeyEvent.KEYCODE_ESCAPE)

    fun isKeyboard(e: KeyEvent): Boolean {
        val d = e.device ?: return true       // injected
        return d.isVirtual || d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC || d.supportsSource(InputDevice.SOURCE_KEYBOARD)
    }

    /** In the order of INTVSESSION_KEYSYM_*. */
    private fun named(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> 0
        KeyEvent.KEYCODE_DPAD_DOWN -> 1
        KeyEvent.KEYCODE_DPAD_LEFT -> 2
        KeyEvent.KEYCODE_DPAD_RIGHT -> 3
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> 4 + code - KeyEvent.KEYCODE_NUMPAD_0
        KeyEvent.KEYCODE_NUMPAD_DOT -> 14
        KeyEvent.KEYCODE_NUMPAD_ENTER -> 15
        KeyEvent.KEYCODE_SHIFT_LEFT -> 16
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 17
        KeyEvent.KEYCODE_CTRL_LEFT -> 18
        KeyEvent.KEYCODE_CTRL_RIGHT -> 19
        KeyEvent.KEYCODE_ALT_LEFT -> 20
        KeyEvent.KEYCODE_ALT_RIGHT -> 21
        KeyEvent.KEYCODE_ESCAPE -> 22
        KeyEvent.KEYCODE_ENTER -> 23
        KeyEvent.KEYCODE_DEL -> 24
        else -> -1
    }

    /** A key's symbol or, for one that types, its plain character; or 0. */
    fun symbol(code: Int): Int {
        named(code).let { if (it >= 0) return FIRST + it }
        return when (code) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 'a'.code + code - KeyEvent.KEYCODE_A
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> '0'.code + code - KeyEvent.KEYCODE_0
            KeyEvent.KEYCODE_SPACE -> ' '.code
            KeyEvent.KEYCODE_COMMA -> ','.code
            KeyEvent.KEYCODE_PERIOD -> '.'.code
            KeyEvent.KEYCODE_SLASH -> '/'.code
            KeyEvent.KEYCODE_SEMICOLON -> ';'.code
            KeyEvent.KEYCODE_APOSTROPHE -> '\''.code
            KeyEvent.KEYCODE_LEFT_BRACKET -> '['.code
            KeyEvent.KEYCODE_RIGHT_BRACKET -> ']'.code
            KeyEvent.KEYCODE_BACKSLASH -> '\\'.code
            KeyEvent.KEYCODE_MINUS -> '-'.code
            KeyEvent.KEYCODE_EQUALS -> '='.code
            KeyEvent.KEYCODE_GRAVE -> '`'.code
            else -> 0
        }
    }

    /** Any other key goes by its place on the keyboard. */
    fun keysym(e: KeyEvent): Int = symbol(e.keyCode).let { if (it != 0 || e.scanCode == 0) it else Native.keysymFromEvdev(e.scanCode) }
}
