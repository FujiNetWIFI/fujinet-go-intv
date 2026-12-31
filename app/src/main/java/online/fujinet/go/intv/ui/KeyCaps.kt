package online.fujinet.go.intv.ui

import kotlin.math.hypot
import kotlin.math.max

/** One cap of the ECS's keyboard; [key] is the machine's number for it, which the two SHIFTs share. */
data class Cap(val label: String, val shifted: String, val box: Box, val key: Int, val flags: Int) {
    val latch get() = flags and LATCH != 0
    val white get() = flags and WHITE != 0

    companion object { const val LATCH = 1; const val WHITE = 2 }
}

/** The ECS's keyboard, in the desktop's units: a key is 2 wide and 0.3 from the next. */
class KeyCaps(val caps: List<Cap>) {
    val width = caps.maxOf { it.box.right }
    val height = caps.maxOf { it.box.bottom }

    /** The cap nearest to a point, in units, and so none between two; -1 beside them all. */
    fun hit(x: Float, y: Float): Int {
        var best = -1
        var bestD = 1.2f
        caps.forEachIndexed { i, cap ->
            val b = cap.box
            val d = hypot(max(0f, max(b.x - x, x - b.right)), max(0f, max(b.y - y, y - b.bottom)))
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    /** Where [cap] is when the keys fill [area]. */
    fun place(area: Box, cap: Cap): Box {
        val sx = area.w / width
        val sy = area.h / height
        return Box(area.x + cap.box.x * sx, area.y + cap.box.y * sy, cap.box.w * sx, cap.box.h * sy)
    }
    fun at(area: Box, x: Float, y: Float) = hit((x - area.x) * width / area.w, (y - area.y) * height / area.h)

    /** The cap that an arrow goes to from [from]: the nearest that way, and straight before aslant. */
    fun beside(from: Int, dx: Int, dy: Int): Int {
        val f = caps[from].box
        return caps.indices.filter { i ->
            val b = caps[i].box
            i != from && if (dx != 0) dx * (b.cx - f.cx) > 0 && b.y < f.bottom - 0.2f && f.y < b.bottom - 0.2f else dy * (b.cy - f.cy) > 0.5f
        }.minByOrNull { i ->
            val b = caps[i].box
            if (dx != 0) dx * (b.cx - f.cx) else dy * (b.cy - f.cy) * 100 + max(0f, max(b.x - f.cx, f.cx - b.right)) * 10 + kotlin.math.abs(b.cx - f.cx)
        } ?: from
    }

    companion object {
        /** What [online.fujinet.go.intv.core.Native.keyboard] says, less the case round the keys. */
        fun parse(text: String): KeyCaps {
            val caps = text.lines().drop(1).map { line ->
                val f = line.split('\t')
                Cap(f[0], f[1], Box(f[2].toFloat(), f[3].toFloat(), f[4].toFloat(), f[5].toFloat()), f[6].toInt(), f[7].toInt())
            }
            val left = caps.minOf { it.box.x }
            val top = caps.minOf { it.box.y }
            return KeyCaps(caps.map { it.copy(box = it.box.copy(x = it.box.x - left, y = it.box.y - top)) })
        }
    }
}

/**
 * Fingers on the caps. SHIFT and CTL are held with the next key, or tapped they
 * wait for it; a second tap lets them go. A quick tap is held long enough for
 * the machine to see it. Main thread.
 */
class KeyHands(private val keys: KeyCaps, private val press: (Int, Boolean) -> Unit, private val after: (Long, () -> Unit) -> Unit) {
    private class Modifier { var latched = false; var used = false; var letGo = false }
    private val modifiers = HashMap<Int, Modifier>()    // by key, while it is on
    private val since = HashMap<Int, Long>()            // the caps that are down
    private val fingers = HashMap<Int, Int>()           // how many hold a key
    private var turn = 0

    fun down(cap: Int, time: Long) {
        if (since.put(cap, time) != null) return
        val c = keys.caps[cap]
        if (c.latch) {
            val m = modifiers[c.key]
            if (m == null) { modifiers[c.key] = Modifier(); press(c.key, true) }
            else if (m.latched) m.letGo = true
        } else {
            modifiers.values.forEach { it.used = true }
            fingers[c.key] = (fingers[c.key] ?: 0) + 1
            press(c.key, true)
        }
    }

    fun up(cap: Int, time: Long) {
        val from = since.remove(cap) ?: return
        val c = keys.caps[cap]
        if (c.latch) {
            val m = modifiers[c.key] ?: return
            if (keys.caps.indices.any { it in since && keys.caps[it].key == c.key }) return      // the other SHIFT
            if (m.letGo || m.used && !m.latched) { modifiers.remove(c.key); press(c.key, false) } else m.latched = true
            return
        }
        val now = turn
        val short = SHORTEST_MS - (time - from)
        if (short > 0) after(short) { if (turn == now) release(c.key) } else release(c.key)
    }

    private fun release(key: Int) {
        val left = (fingers[key] ?: 1) - 1
        if (left > 0) { fingers[key] = left; return }
        fingers.remove(key)
        press(key, false)
        if (fingers.isEmpty()) modifiers.filterValues { it.latched && it.used }.keys.toList().forEach { modifiers.remove(it); press(it, false) }
    }

    fun letGo() {
        turn++
        (fingers.keys + modifiers.keys).toList().forEach { press(it, false) }
        since.clear(); fingers.clear(); modifiers.clear()
    }

    companion object { const val SHORTEST_MS = 60L }
}
