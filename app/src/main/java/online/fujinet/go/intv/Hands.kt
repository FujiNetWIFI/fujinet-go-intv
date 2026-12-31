package online.fujinet.go.intv

import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

/** The controllers as the screen and a remote hold them: the machine gets the
 *  union, so neither lets go of the other's. Main thread. */
object Hands {
    enum class From { SCREEN, REMOTE }
    private class Side {
        val keys = IntArray(From.entries.size)
        val disc = IntArray(From.entries.size) { -1 }
        var sentKeys = 0
        var sentDisc = -1
    }
    private val sides = List(Machine.SIDES) { Side() }

    /** [keys]: a bit for each; [disc]: a position, or -1. */
    fun hold(from: From, side: Int, keys: Int, disc: Int = -1) {
        val s = sides[side]
        s.keys[from.ordinal] = keys
        s.disc[from.ordinal] = disc
        val all = s.keys.fold(0) { a, b -> a or b }
        val way = s.disc.firstOrNull { it >= 0 } ?: -1
        if (all == s.sentKeys && way == s.sentDisc) return
        s.sentKeys = all
        s.sentDisc = way
        Native.touch(side, all, way)
    }

    fun letGo() {
        for (s in sides) { s.keys.fill(0); s.disc.fill(-1); s.sentKeys = 0; s.sentDisc = -1 }
        Native.releaseAll()
    }
}
