package online.fujinet.go.intv.ui

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import online.fujinet.go.intv.core.Machine

/*
 * Where the picture and the touch controls go, for any screen: plain numbers in,
 * plain numbers out, in pixels. An Intellivision II hand controller is a keypad
 * over a disc, with two buttons on each side, made for two hands. On a phone the
 * same parts lie beside each other: one thumb has the disc, the other the keypad
 * and the three buttons under it. A tablet on its side has both controllers
 * whole, one at each side of the picture.
 */

data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right get() = x + w
    val bottom get() = y + h
    val cx get() = x + w / 2
    val cy get() = y + h / 2
    fun contains(px: Float, py: Float) = px >= x && px < right && py >= y && py < bottom
    fun inset(d: Float) = Box(x + d, y + d, w - 2 * d, h - 2 * d)
    fun top(height: Float) = copy(h = height)
    fun below(height: Float) = Box(x, y + height, w, h - height)
    fun left(width: Float) = copy(w = width)
    fun after(width: Float) = Box(x + width, y, w - width, h)
    /** How far a point is from it; 0 inside. */
    fun distance(px: Float, py: Float) = hypot(max(0f, max(x - px, px - right)), max(0f, max(y - py, py - bottom)))
}

enum class Art { CASE, HANDSET, CONSOLE }
/** [side] is the controller whose name a handset has, or -1. */
data class Body(val art: Art, val box: Box, val side: Int = -1)

enum class Kind { DISC, KEYPAD, ACTION, KEYBOARD, RESET, HAND, KEYS }

/** Something to touch: drawn in [box], and hit within [reach]. */
data class Part(
    val kind: Kind,
    val box: Box,
    val reach: Box,
    val side: Int = 0,
    /** An [Kind.ACTION]'s: [Machine.TOP], [Machine.LOWER_LEFT] or [Machine.LOWER_RIGHT]. */
    val key: Int = -1,
    val label: String = "",
    val legend: String = "",
    /** A [Kind.KEYPAD] with room for its card: [box] is the card's. */
    val card: Boolean = false,
)

data class Scene(val picture: Box, val bodies: List<Body> = emptyList(), val parts: List<Part> = emptyList()) {
    /** The part under a finger. Where reaches overlap the nearest wins. */
    fun hit(x: Float, y: Float): Int {
        var best = -1
        var bestD = Float.MAX_VALUE
        parts.forEachIndexed { i, p ->
            if (p.reach.contains(x, y)) {
                val d = p.box.distance(x, y)
                if (d < bestD) { bestD = d; best = i }
            }
        }
        return best
    }
}

// ---- the disc ----

/** The position a finger at ([dx], [dy]) from the disc's centre presses: 16
 *  sectors, counter-clockwise from the right, and nothing near the middle. The
 *  one that is [held] gives way a little late, so a thumb on a line does not flicker. */
fun discAt(dx: Float, dy: Float, radius: Float, held: Int = -1): Int {
    if (hypot(dx, dy) < radius * if (held >= 0) 0.18f else 0.22f) return -1
    val deg = Math.toDegrees(atan2(-dy.toDouble(), dx.toDouble()))
    if (held >= 0 && Math.abs(Math.IEEEremainder(deg - held * 22.5, 360.0)) < 13.5) return held
    return Math.floorMod(Math.round(deg / 22.5).toInt(), Machine.WAYS)
}

// ---- the keypad ----

/** The overlay card and its key squares, in millimetres (the desktop's controls.c). */
object Card {
    const val W = 55.6f
    const val H = 90.4f
    const val KEY = 11.4f
    val COLUMNS = floatArrayOf(7.60f, 21.50f, 35.40f)
    val ROWS = floatArrayOf(26.25f, 41.23f, 56.21f, 71.18f)
    /** The black plate round the keys, which is all there is without a card. */
    private const val EDGE = 3f
    val PLATE = Box(COLUMNS[0] - EDGE, ROWS[0] - EDGE, COLUMNS[2] - COLUMNS[0] + KEY + 2 * EDGE, ROWS[3] - ROWS[0] + KEY + 2 * EDGE)
    const val RATIO = W / H
    /** From one key to the next, across. */
    const val PITCH = 13.9f
    val PLATE_RATIO = PLATE.w / PLATE.h

    /** Pixels to a millimetre when [b] has the card, or only the plate. */
    fun scale(b: Box, card: Boolean) = b.w / if (card) W else PLATE.w
    /** Key [i] of [Machine.KEYPAD]. */
    fun key(b: Box, card: Boolean, i: Int): Box {
        val s = scale(b, card)
        val x = if (card) 0f else PLATE.x
        val y = if (card) 0f else PLATE.y
        return Box(b.x + (COLUMNS[i % 3] - x) * s, b.y + (ROWS[i / 3] - y) * s, KEY * s, KEY * s)
    }
    fun plate(b: Box, card: Boolean): Box = if (!card) b else scale(b, true).let { s -> Box(b.x + PLATE.x * s, b.y + PLATE.y * s, PLATE.w * s, PLATE.h * s) }

    /** The key that a finger is on or nearest to, as a place in [Machine.KEYPAD];
     *  -1 far from them all. The one it [held] gives way late. */
    fun at(x: Float, y: Float, b: Box, card: Boolean, held: Int = -1): Int {
        val s = scale(b, card)
        var best = -1
        var bestD = 9 * s
        for (i in 0 until 12) {
            val d = key(b, card, i).distance(x, y) - if (i == held) 1.2f * s else 0f
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }
}

data class LayoutOptions(
    val controls: Boolean = true,
    /** A controller by its number, or [Layout.BOTH] where there is room. */
    val hand: Int = Layout.BOTH,
    val swapSides: Boolean = false,                     // the disc under the right thumb
    /** The game has cards for the keypads. */
    val card: Boolean = false,
    /** There is an ECS: its keyboard has a button. */
    val ecs: Boolean = false,
    val keyboard: Boolean = false,
)

object Layout {
    private const val TABLET_DP = 600
    const val BOTH = Machine.SIDES
    /** The ECS keyboard's width over its height. */
    const val KEYS_RATIO = 2.4f

    /** The largest box in [area] with [ratio]. */
    fun fit(area: Box, ratio: Float): Box {
        val w = min(area.w, area.h * ratio)
        val h = w / ratio
        return Box(area.x + (area.w - w) / 2, area.y + (area.h - h) / 2, w, h)
    }

    /** Two controllers fit side by side. */
    fun roomy(w: Float, h: Float, dp: Float) = min(w, h) >= TABLET_DP * dp

    /** The controllers that [o] puts on a screen of this size, from left to right. */
    fun shown(o: LayoutOptions, roomy: Boolean) = when {
        o.hand < BOTH && (o.hand < 2 || o.ecs) -> listOf(o.hand)
        roomy -> listOf(0, 1)
        else -> listOf(0)
    }

    /** The next choice of the button that changes the controller. */
    fun next(o: LayoutOptions, roomy: Boolean): Int {
        val all = (if (o.ecs) listOf(0, 1, 2, 3) else listOf(0, 1)) + if (roomy) listOf(BOTH) else emptyList()
        val at = shown(o, roomy).let { if (it.size == 2) BOTH else it[0] }
        return all[(all.indexOf(at) + 1) % all.size]
    }

    fun compute(w: Float, h: Float, dp: Float, o: LayoutOptions): Scene {
        val all = Box(0f, 0f, w, h)
        if (!o.controls) return Scene(all)
        return Builder(dp, o, roomy(w, h, dp)).run {
            // a screen that is nearly square, such as a fold's cover, has no room at its sides
            if (h >= w || (w < h * 1.3f && w < TABLET_DP * dp)) portrait(all) else landscape(all)
        }
    }

    /** The ECS keyboard under the picture, for a remote. */
    fun withKeyboard(w: Float, h: Float, dp: Float): Scene {
        val low = min(h * 0.45f, w / KEYS_RATIO)
        val keys = Box(0f, h - low, w, low)
        return Scene(Box(0f, 0f, w, h - low), parts = listOf(Part(Kind.KEYBOARD, fitKeys(keys.inset(4 * dp)), keys)))
    }

    /** The keyboard in [area]: its caps may be a little wider or taller than the real ones. */
    private fun fitKeys(area: Box): Box {
        val w = min(area.w, area.h * KEYS_RATIO * 1.6f)
        val h = min(area.h, w / KEYS_RATIO * 1.35f)
        return Box(area.cx - w / 2, area.cy - h / 2, w, h)
    }

    private class Builder(val dp: Float, val o: LayoutOptions, val tablet: Boolean) {
        val bodies = ArrayList<Body>()
        val parts = ArrayList<Part>()
        val shown = shown(o, tablet)
        val both = shown.size == 2
        val keyboard = o.ecs && o.keyboard
        val ratio = if (o.card) Card.RATIO else Card.PLATE_RATIO

        fun portrait(all: Box): Scene {
            // the controls want this much, and a low window gives the picture the rest
            val row = 46 * dp
            val board = if (keyboard) min(all.w / KEYS_RATIO * 1.2f, 330 * dp) else 0f
            val want = if (keyboard) board + row + 12 * dp else 340 * dp
            val picture = Box(0f, 0f, all.w, min(all.w / Machine.RATIO, max(110 * dp, all.h - want)))
            val case = all.below(picture.h + 2 * dp)
            bodies += Body(Art.CASE, case)
            var room = case.inset(4 * dp)
            val hands = !keyboard || room.h - board - row >= 330 * dp
            if (both || !hands || keyboard) {
                tools(room.top(row))
                room = room.below(row + 4 * dp)
            }
            if (keyboard) {
                val high = min(room.h, fitKeys(room).h + 8 * dp)
                val b = if (hands) room.top(board) else room.below(room.h - high)
                if (b.y - room.y > 34 * dp) bodies += Body(Art.CONSOLE, room.top(min(b.y - room.y - 6 * dp, 52 * dp)))
                parts += Part(Kind.KEYBOARD, fitKeys(b.inset(2 * dp)), b)
                room = room.below(b.h + 4 * dp)
            }
            if (!hands) return Scene(picture, bodies, parts)
            val high = min(room.h, if (both) min(room.w * 0.72f, 560 * dp) else 500 * dp)
            // what is left over shows the console, and the thumbs stay low
            val spare = room.h - high
            if (spare > 34 * dp) bodies += Body(Art.CONSOLE, room.top(min(spare - 6 * dp, 52 * dp)))
            val low = max(0f, (spare - 58 * dp) / 2)
            beside(Box(room.x, room.bottom - high - low, room.w, high), tools = !both && !keyboard)
            return Scene(picture, bodies, parts)
        }

        /** The controllers side by side, each with its disc beside its keypad. */
        private fun beside(area: Box, tools: Boolean) {
            val w = if (both) area.w / 2 - 2 * dp else area.w
            shown.forEachIndexed { i, side ->
                val b = Box(area.x + i * (area.w - w), area.y, w, area.h)
                bodies += Body(Art.HANDSET, b, side)
                val inner = b.inset(8 * dp).below(name(b))
                val pad = min(inner.w * 0.53f, max((inner.h - buttons(inner)) * ratio, 3 * 46 * dp))
                val stick = inner.w - pad - 8 * dp
                val (l, r) = if (o.swapSides) inner.left(pad) to inner.after(inner.w - stick) else inner.after(inner.w - pad) to inner.left(stick)
                keypad(l, side)
                var rest = r
                if (tools) { tools(rest.top(46 * dp)); rest = rest.below(50 * dp) }
                disc(rest, side)
            }
        }

        /** The height of a handset's name, where there is room for one. */
        private fun name(b: Box) = if (b.h > 230 * dp) 13 * dp else 0f
        /** And of the three buttons under a keypad. */
        private fun buttons(b: Box) = min(66 * dp, b.h * 0.2f)

        fun landscape(all: Box): Scene {
            val menu = 44 * dp                              // the menu button, top right
            if (keyboard) {
                val low = min(all.h * if (tablet) 0.42f else 0.5f, all.w / KEYS_RATIO * 0.9f)
                val keys = all.below(all.h - low)
                val upper = all.top(all.h - low - 2 * dp)
                bodies += Body(Art.CASE, keys)
                parts += Part(Kind.KEYBOARD, fitKeys(keys.inset(4 * dp)), keys)
                val picture = fit(upper, Machine.RATIO)
                val side = Box(0f, 0f, max(picture.x, 70 * dp), upper.h).inset(4 * dp)
                val n = if (o.ecs) 3 else 2
                column(side.top(min(side.h, n * 52 * dp)))
                return Scene(fit(Box(side.right + 4 * dp, 0f, all.w - 2 * (side.right + 4 * dp), upper.h), Machine.RATIO), bodies, parts)
            }
            if (both) {
                val margin = max((all.w - all.h * Machine.RATIO) / 2, all.w * 0.26f)
                val foot = 54 * dp
                shown.forEachIndexed { i, side ->
                    whole(Box(if (i == 0) 0f else all.w - margin, menu, margin, all.h - menu).inset(4 * dp), side)
                }
                val middle = Box(margin, 0f, all.w - 2 * margin, all.h)
                val w = min(middle.w - 8 * dp, 330 * dp)
                val tools = Box(middle.cx - w / 2, middle.bottom - foot, w, foot - 4 * dp)
                bodies += Body(Art.CASE, tools)
                tools(tools.inset(2 * dp))
                return Scene(fit(middle.top(middle.h - foot), Machine.RATIO), bodies, parts)
            }
            val wide = max(min(all.w * 0.24f, (if (tablet) 300 else 215) * dp), 158 * dp)
            val margin = max((all.w - all.h * Machine.RATIO) / 2, wide)
            val picture = fit(Box(margin, 0f, all.w - 2 * margin, all.h), Machine.RATIO)
            val left = Box(0f, 0f, margin - 2 * dp, all.h)
            val right = Box(all.w - margin + 2 * dp, menu, margin - 2 * dp, all.h - menu)
            val (disc, pad) = if (o.swapSides) right to left else left to right
            bodies += Body(Art.HANDSET, disc, shown[0])
            bodies += Body(Art.HANDSET, pad)
            val d = disc.inset(6 * dp).below(name(disc))
            val row = min(46 * dp, d.h * 0.15f)
            tools(d.top(row))
            // the thumbs are level
            val room = d.below(row + 4 * dp)
            val low = min(room.h, min(room.w, 260 * dp) + 60 * dp)
            disc(room.below(room.h - low), shown[0])
            keypad(pad.inset(6 * dp), shown[0])
            return Scene(picture, bodies, parts)
        }

        private fun disc(area: Box, side: Int) {
            val r = min(min(area.w, area.h) / 2, 135 * dp)
            parts += Part(Kind.DISC, Box(area.cx - r, area.cy - r, 2 * r, 2 * r), area, side)
        }

        /** A keypad with the three buttons under it, as low in [area] as it goes. */
        private fun keypad(area: Box, side: Int) {
            val row = buttons(area)
            val gap = 4 * dp
            fun wide(ratio: Float) = min(area.w, min((area.h - row - gap) * ratio, 330 * dp))
            // a card in so little room would have keys too small for a thumb
            val card = o.card && wide(Card.RATIO) / Card.W * Card.PITCH >= 33 * dp
            val ratio = if (card) Card.RATIO else Card.PLATE_RATIO
            val w = wide(ratio)
            val h = w / ratio
            val y = area.y + max(0f, (area.h - row - gap - h) * 0.6f)
            parts += Part(Kind.KEYPAD, Box(area.cx - w / 2, y, w, h), area.top(y + h + gap / 2 - area.y), side, card = card)
            val wide = min(area.w, max(w, 3 * 60 * dp))
            val under = Box(area.cx - wide / 2, y + h + gap / 2, wide, min(row * 1.3f, area.bottom - y - h - gap / 2))
            listOf(Machine.LOWER_LEFT, Machine.TOP, Machine.LOWER_RIGHT).forEachIndexed { i, key ->
                val b = Box(under.x + i * wide / 3, under.y, wide / 3, under.h)
                parts += Part(Kind.ACTION, b.inset(2.5f * dp), b, side, key, Machine.legend(key))
            }
        }

        /** A whole handset: 66 by 140 mm, with its buttons at its sides. */
        private fun whole(area: Box, side: Int) {
            val tab = 44 * dp
            val s = min((area.w - 2 * tab) / 66f, area.h / 140f)
            val b = Box(area.cx - 33 * s, area.cy - 70 * s, 66 * s, 140 * s)
            bodies += Body(Art.HANDSET, b)
            val card = Box(b.x + 5.2f * s, b.y + 2.5f * s, Card.W * s, Card.H * s)
            parts += Part(Kind.KEYPAD, card, Box(b.x, b.y, b.w, card.h + 2.5f * s), side, card = true)
            val r = 19 * s
            val ring = Box(b.cx - r, card.bottom + 1.5f * s, 2 * r, 2 * r)
            parts += Part(Kind.DISC, ring, b.below(card.bottom + 0.5f * s - b.y), side)
            for ((i, key) in listOf(Machine.TOP, Machine.TOP, Machine.LOWER_LEFT, Machine.LOWER_RIGHT).withIndex()) {
                val y = card.y + (Card.ROWS[1 + i / 2] + Card.KEY / 2) * s
                val at = Box(if (i % 2 == 0) b.x - tab else b.right, y - 7.5f * s, tab, 15 * s)
                parts += Part(Kind.ACTION, at.inset(2 * dp), at, side, key, if (key == Machine.TOP) "T" else if (key == Machine.LOWER_LEFT) "L" else "R")
            }
        }

        /** The console's RESET, and the app's own. */
        private fun toolKinds() = listOfNotNull(Kind.RESET, Kind.HAND, Kind.KEYS.takeIf { o.ecs })
        private fun tools(box: Box) = toolKinds().let { all -> all.forEachIndexed { i, k -> tool(k, Box(box.x + i * box.w / all.size, box.y, box.w / all.size, box.h)) } }
        private fun column(box: Box) = toolKinds().let { all -> all.forEachIndexed { i, k -> tool(k, Box(box.x, box.y + i * box.h / all.size, box.w, box.h / all.size)) } }
        private fun tool(kind: Kind, r: Box) {
            parts += when (kind) {
                Kind.HAND -> Part(kind, r.inset(2 * dp), r, label = if (both) "BOTH" else listOf("LEFT", "RIGHT", "ECS L", "ECS R")[shown[0]], legend = "HAND")
                Kind.KEYS -> Part(kind, r.inset(2 * dp), r, label = if (keyboard) "ON" else "OFF", legend = "KEYS")
                else -> Part(kind, r.inset(2 * dp), r, label = "RESET")
            }
        }
    }
}
