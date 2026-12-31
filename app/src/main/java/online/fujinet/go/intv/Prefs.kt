package online.fujinet.go.intv

import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

/** Settings of this app's own, kept in the session's store beside the desktop's. */
class Flag(private val key: String, private val def: Boolean) {
    var on: Boolean
        get() = Native.getInt(key, if (def) 1 else 0) != 0
        set(v) { Native.setInt(key, if (v) 1 else 0); Session.changed() }
    fun toggle() { on = !on }
}

/** Which controllers are on the screen, and whether the disc is under the right thumb. */
data class Touch(val hand: Int = BOTH, val swap: Boolean = false) {
    companion object {
        /** Both players' where there is room, and else player 1's. */
        const val BOTH = Machine.SIDES

        fun parse(kept: String): Touch = kept.split(' ').let { f ->
            Touch(f[0].toIntOrNull()?.takeIf { it in 0..BOTH } ?: BOTH, f.getOrNull(1) == "swap")
        }

        /** Kept for each game; CONFIG is 0. */
        fun of(crc: Int): Touch = parse(Native.getStr(key(crc), ""))
        fun keep(crc: Int, t: Touch) {
            Native.setStr(key(crc), t.text)
            Session.changed()
        }
        private fun key(crc: Int) = "touch_%08x".format(crc)
    }
    val text get() = "$hand ${if (swap) "swap" else "-"}"
}

object Prefs {
    val controls = Flag("touch_controls", true)
    /** The ECS's keyboard is on the screen, while there is an ECS. */
    val keyboard = Flag("touch_keyboard", false)
    val haptics = Flag("touch_haptics", true)
    val fullscreen = Flag("fullscreen", false)
    val showBindings = Flag("controllers_show_bindings", false)
    val showCards = Flag("controllers_show_overlay", true)
    /** A hardware keyboard types on the ECS's, and works no controller. */
    val typeOnEcs = Flag("keyboard_mode", false)
    val soundBehind = Flag("sound_behind", false)
}
