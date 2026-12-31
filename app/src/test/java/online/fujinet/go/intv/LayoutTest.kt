package online.fujinet.go.intv

import android.view.KeyEvent
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.ui.Box
import online.fujinet.go.intv.ui.Card
import online.fujinet.go.intv.ui.Kind
import online.fujinet.go.intv.ui.Layout
import online.fujinet.go.intv.ui.LayoutOptions
import online.fujinet.go.intv.ui.REMOTE_SPOTS
import online.fujinet.go.intv.ui.Scene
import online.fujinet.go.intv.ui.discAt
import online.fujinet.go.intv.ui.spotBeside
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTest {
    private data class Device(val name: String, val w: Float, val h: Float, val dp: Float)
    private val devices = listOf(
        Device("phone", 1080f, 2140f, 2.625f), Device("phone on its side", 2300f, 1080f, 2.625f),
        Device("razr on its side", 2400f, 1080f, 2.625f),
        Device("small phone", 720f, 1180f, 2f), Device("small phone on its side", 1280f, 670f, 2f),
        Device("cover screen", 1056f, 900f, 2.6f), Device("tablet", 1600f, 2400f, 2f),
        Device("tablet on its side", 2560f, 1500f, 2f), Device("split screen", 1080f, 1000f, 2.625f),
    )
    private fun roomy(d: Device) = Layout.roomy(d.w, d.h, d.dp)
    private val yesNo = listOf(false, true)
    private fun all(test: (String, Device, LayoutOptions, Scene) -> Unit) {
        for (d in devices) for (hand in 0..Layout.BOTH) for (swap in yesNo) for (card in yesNo) for (ecs in yesNo) for (keyboard in yesNo) {
            val o = LayoutOptions(true, hand, swap, card, ecs, keyboard)
            test("${d.name} $o", d, o, Layout.compute(d.w, d.h, d.dp, o))
        }
    }
    private fun Box.inside(o: Box) = x >= o.x - 1 && y >= o.y - 1 && right <= o.right + 1 && bottom <= o.bottom + 1
    private fun Box.meets(o: Box) = x < o.right - 1 && o.x < right - 1 && y < o.bottom - 1 && o.y < bottom - 1

    @Test fun everythingIsOnTheScreenAndApart() = all { name, d, _, s ->
        val screen = Box(0f, 0f, d.w, d.h)
        assertTrue(name, s.picture.inside(screen) && s.picture.w > 0)
        val menu = Box(d.w - 44 * d.dp, 0f, 44 * d.dp, 44 * d.dp)
        for (b in s.bodies) assertTrue("$name $b ${s.picture}", b.box.inside(screen) && !b.box.meets(s.picture))
        for (p in s.parts) {
            assertTrue("$name $p", p.box.inside(screen) && p.box.w > 0 && p.box.h > 0 && p.box.inside(p.reach))
            assertTrue("$name $p on the picture", !p.reach.meets(s.picture))
            if (d.w >= d.h * 1.3f) assertTrue("$name $p under the menu button", !p.reach.meets(menu))
        }
        for ((i, a) in s.parts.withIndex()) for (b in s.parts.drop(i + 1)) assertTrue("$name $a $b", !a.reach.meets(b.reach))
    }

    @Test fun everyControlIsThereAndAnswers() = all { name, d, o, s ->
        val sides = Layout.shown(o, roomy(d))
        val keyboard = s.parts.count { it.kind == Kind.KEYBOARD }
        assertEquals(name, if (o.ecs && o.keyboard) 1 else 0, keyboard)
        for (side in s.parts.filter { it.kind == Kind.DISC }.map { it.side }) {
            assertEquals(name, 1, s.parts.count { it.kind == Kind.KEYPAD && it.side == side })
            assertEquals(name, setOf(Machine.TOP, Machine.LOWER_LEFT, Machine.LOWER_RIGHT), s.parts.filter { it.kind == Kind.ACTION && it.side == side }.map { it.key }.toSet())
        }
        // beside the keyboard there may be no room for a controller
        if (keyboard == 0) assertEquals(name, sides, s.parts.filter { it.kind == Kind.DISC }.map { it.side }.sorted())
        for (kind in listOf(Kind.RESET, Kind.HAND)) assertEquals("$name $kind", 1, s.parts.count { it.kind == kind })
        assertEquals(name, if (o.ecs) 1 else 0, s.parts.count { it.kind == Kind.KEYS })
        s.parts.forEachIndexed { i, p -> assertEquals("$name ${p.label}", i, s.hit(p.box.cx, p.box.cy)) }
    }

    @Test fun fingersFit() = all { name, d, _, s ->
        for (p in s.parts) when (p.kind) {
            Kind.DISC -> assertTrue("$name $p ${p.box.w / d.dp}", p.box.w >= 96 * d.dp)
            Kind.KEYPAD -> Card.scale(p.box, p.card).let { mm ->
                assertTrue("$name $p ${13.9f * mm / d.dp}", 13.9f * mm >= 33 * d.dp)     // from one key to the next
            }
            Kind.KEYBOARD -> assertTrue("$name $p", p.box.w >= 300 * d.dp && p.box.h >= 110 * d.dp)
            else -> assertTrue("$name $p ${p.reach.w / d.dp} ${p.reach.h / d.dp}", p.reach.w >= 38 * d.dp && p.reach.h >= 30 * d.dp)
        }
    }

    @Test fun thePictureIsNotTiny() = all { name, d, _, s -> assertTrue("$name ${s.picture}", s.picture.h >= 100 * d.dp && s.picture.w >= 130 * d.dp) }

    @Test fun playerOneIsOnTheLeftAndTheSidesSwap() = all { name, d, o, s ->
        val discs = s.parts.filter { it.kind == Kind.DISC }.sortedBy { it.box.x }
        if (discs.size == 2) assertEquals(name, listOf(0, 1), discs.map { it.side })
        if (discs.size == 1) assertEquals(name, o.swapSides, s.parts.first { it.kind == Kind.KEYPAD }.box.x < discs[0].box.x)
    }

    @Test fun theHandButtonGoesRound() {
        for (ecs in yesNo) for (roomy in yesNo) {
            var o = LayoutOptions(ecs = ecs)
            val seen = ArrayList<List<Int>>()
            do { seen += Layout.shown(o, roomy); o = o.copy(hand = Layout.next(o, roomy)) } while (Layout.shown(o, roomy) != seen[0])
            assertEquals((if (ecs) 4 else 2) + if (roomy) 1 else 0, seen.toSet().size)
        }
    }

    @Test fun withoutControlsThePictureHasItAll() {
        val s = Layout.compute(1920f, 1080f, 2f, LayoutOptions(controls = false))
        assertEquals(Box(0f, 0f, 1920f, 1080f), s.picture)
        assertTrue(s.parts.isEmpty())
    }

    @Test fun theDiscHasSixteenWays() {
        for (way in 0 until 16) {
            val a = Math.toRadians(way * 22.5)
            assertEquals(way, discAt((70 * Math.cos(a)).toFloat(), (-70 * Math.sin(a)).toFloat(), 100f))
            assertEquals(way, discAt((300 * Math.cos(a)).toFloat(), (-300 * Math.sin(a)).toFloat(), 100f))
        }
        assertEquals(-1, discAt(5f, 5f, 100f))
    }

    @Test fun slidingRoundTheDiscGoesThroughAllAndNeverLetsGo() {
        var held = 0
        val seen = arrayListOf(0)
        for (deg in 0..360) {
            val a = Math.toRadians(deg.toDouble())
            held = discAt((Math.cos(a) * 70).toFloat(), (-Math.sin(a) * 70).toFloat(), 100f, held)
            if (seen.last() != held) seen += held
        }
        assertEquals((0..15).toList() + 0, seen)
    }

    @Test fun aThumbOnALineDoesNotFlicker() {
        var held = discAt(70f, 0f, 100f)
        for (i in 0..50) {
            val a = Math.toRadians(if (i % 2 == 0) 12.5 else 10.0)
            held = discAt((70 * Math.cos(a)).toFloat(), (-70 * Math.sin(a)).toFloat(), 100f, held)
            assertEquals(0, held)
        }
    }

    @Test fun theKeypadAnswersOnAndBetweenItsKeys() {
        for (card in yesNo) {
            val b = Box(100f, 50f, 300f, 300f / if (card) Card.RATIO else Card.PLATE_RATIO)
            for (i in 0 until 12) Card.key(b, card, i).let { k ->
                for ((x, y) in listOf(k.cx to k.cy, k.x + 1 to k.y + 1, k.right - 1 to k.bottom - 1)) assertEquals(i, Card.at(x, y, b, card))
            }
            val mid = Card.key(b, card, 0).let { it.right to it.cy }
            assertEquals(0, Card.at(mid.first + 3, mid.second, b, card, 0))
            for (x in 0..299) assertTrue(Card.at(b.x + x, Card.key(b, card, 4).cy, b, card) in 3..5)
        }
        assertEquals("the card's name is no key", -1, Card.at(150f, 5f, Box(0f, 0f, 300f, 300f / Card.RATIO), true))
    }

    @Test fun aRemoteReachesEveryControl() {
        val seen = hashSetOf(0)
        val left = ArrayDeque(seen)
        while (left.isNotEmpty()) {
            val at = left.removeFirst()
            for (code in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) spotBeside(at, code).let { if (seen.add(it)) left += it }
        }
        assertEquals((0 until REMOTE_SPOTS).toSet(), seen)
    }
}
