package online.fujinet.go.intv

import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.cos
import kotlin.math.sin
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native
import online.fujinet.go.intv.ui.Card
import online.fujinet.go.intv.ui.ControlsView
import online.fujinet.go.intv.ui.KeyCaps
import online.fujinet.go.intv.ui.Kind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fingers and keys, all the way to the machine. */
@RunWith(AndroidJUnit4::class)
class MachineTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: ControlsView
    // a TV has no touch controls, whatever it says about its screen
    private val touch = !inst.targetContext.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    @Before fun start() {
        inst.runOnMainSync { if (Session.ready) { Prefs.controls.on = true; Touch.keep(0, Touch()) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("running") { Session.state.value == Session.State.RUNNING }
        Session.resetToConfig()
        waitFor("CONFIG") { state().run { running && crc == 0 } }
        layout(Touch())
        SystemClock.sleep(500)
        if (touch) waitFor("a controls view") {
            var found: ControlsView? = null
            scenario.onActivity { found = find(it.window.decorView) }
            found?.let { view = it }
            found != null && found!!.scene.parts.isNotEmpty()
        }
    }

    @After fun end() {
        layout(Touch())
        scenario.close()
    }

    private fun layout(t: Touch) {
        inst.runOnMainSync { Prefs.controls.on = true; Touch.keep(0, t) }
        if (::view.isInitialized) waitFor("$t") {
            val sides = view.scene.parts.filter { it.kind == Kind.DISC }.map { it.side }
            if (t.hand == Touch.BOTH) sides.size > 1 || sides == listOf(0) else sides == listOf(t.hand)
        }
    }

    private fun find(v: View): ControlsView? = when (v) {
        is ControlsView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    private fun waitFor(what: String, ok: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 20_000
        while (!ok()) { assertTrue("no $what", SystemClock.uptimeMillis() < end); SystemClock.sleep(20) }
    }

    private fun state() = Controls().look()

    private fun part(kind: Kind, side: Int = 0) = view.scene.parts.first { it.kind == kind && it.side == side }
    private fun keys(side: Int = 0) = state().keys(side)
    private fun disc(side: Int = 0) = state().disc(side)

    // ---- fingers ----
    private val fingers = sortedMapOf<Int, Pair<Float, Float>>()
    private var downAt = 0L

    private fun send(action: Int) {
        val ids = fingers.keys.toList()
        val at = IntArray(2)
        inst.runOnMainSync { view.getLocationOnScreen(at) }
        val props = ids.map { PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
        val coords = ids.map { i -> PointerCoords().apply { x = fingers[i]!!.first + at[0]; y = fingers[i]!!.second + at[1]; pressure = 1f; size = 1f } }.toTypedArray()
        val e = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0,
            android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
        inst.sendPointerSync(e)
        e.recycle()
    }
    private fun index(id: Int) = fingers.keys.indexOf(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
    private fun down(id: Int, x: Float, y: Float) {
        if (fingers.isEmpty()) downAt = SystemClock.uptimeMillis()
        fingers[id] = x to y
        send(if (fingers.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or index(id))
    }
    private fun move(id: Int, x: Float, y: Float) { fingers[id] = x to y; send(MotionEvent.ACTION_MOVE) }
    private fun up(id: Int) {
        send(if (fingers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or index(id))
        fingers.remove(id)
    }

    private fun action(key: Int, side: Int = 0) = view.scene.parts.first { it.kind == Kind.ACTION && it.key == key && it.side == side }.box
    private fun key(key: Int, side: Int = 0) = part(Kind.KEYPAD, side).let { Card.key(it.box, it.card, Machine.KEYPAD.indexOf(key)) }
    private fun onDisc(deg: Double, side: Int = 0): Pair<Float, Float> {
        val b = part(Kind.DISC, side).box
        return Math.toRadians(deg).let { b.cx + (cos(it) * b.w * 0.35f).toFloat() to b.cy - (sin(it) * b.h * 0.35f).toFloat() }
    }

    @Test fun roundTheDiscWithTheRestHeld() {
        assumeTrue(touch)
        for (side in 0..1) {
            layout(Touch(side))
            for (other in listOf(-1, Machine.TOP, Machine.LOWER_LEFT, Machine.LOWER_RIGHT, 5)) {
                val want = if (other < 0) 0 else 1 shl other
                if (other >= 0) (if (other < 10) key(other, side) else action(other, side)).let { down(1, it.cx, it.cy) }
                assertEquals(want, keys(side))
                onDisc(0.0, side).let { (x, y) -> down(0, x, y) }
                val seen = arrayListOf(disc(side))
                for (deg in 0..360 step 3) {
                    onDisc(deg.toDouble(), side).let { (x, y) -> move(0, x, y) }
                    if (disc(side) != seen.last()) seen += disc(side)
                    assertEquals(want, keys(side))
                }
                assertEquals("all sixteen, and nothing between them", (0..15).toList() + 0, seen)
                assertEquals("the other controller", -1, disc(1 - side))
                part(Kind.DISC, side).box.let { move(0, it.cx, it.cy) }
                assertEquals("the middle", -1, disc(side))
                up(0)
                if (other >= 0) up(1)
                assertEquals(0, keys(side))
            }
        }
    }

    @Test fun everyKeyOfTheKeypad() {
        assumeTrue(touch)
        for (k in Machine.KEYPAD) {
            key(k).let { down(0, it.cx, it.cy) }
            assertEquals(1 shl k, keys())
            up(0)
            assertEquals(0, keys())
        }
        key(1).let { down(0, it.cx, it.cy) }
        key(9).let { down(1, it.cx, it.cy) }
        assertEquals("two at once", 1 shl 1 or (1 shl 9), keys())
        up(0)
        assertEquals(1 shl 9, keys())
        up(1)
        part(Kind.RESET).box.let { down(0, it.cx, it.cy); up(0) }
        waitFor("a picture after RESET") { lit() > 200 }
    }

    /** SHIFT waits for its key, and four keys go down together. */
    @Test fun theEcsKeyboard() {
        assumeTrue(touch && Native.hasEcsRom())
        try {
            inst.runOnMainSync { Prefs.keyboard.on = true }
            Native.setInt("ecs", Machine.ON)
            Session.restart()
            waitFor("the keyboard") { view.scene.parts.any { it.kind == Kind.KEYBOARD } }
            SystemClock.sleep(1500)
            val caps = KeyCaps.parse(Native.keyboard())
            fun cap(name: String) = caps.caps.first { it.label == name }
            fun at(name: String) = caps.place(part(Kind.KEYBOARD).box, cap(name))
            for (c in caps.caps) if (!c.latch) {
                caps.place(part(Kind.KEYBOARD).box, c).let { down(0, it.cx, it.cy) }
                assertTrue(c.label, state().typed(c.key))
                SystemClock.sleep(70)
                up(0)
                waitFor("${c.label} let go") { !state().typed(c.key) }
            }
            at("SHIFT").let { down(0, it.cx, it.cy); up(0) }
            assertTrue("SHIFT waits", state().typed(cap("SHIFT").key))
            for ((i, name) in listOf("Q", "W", "E", "R").withIndex()) at(name).let { down(i, it.cx, it.cy) }
            for (name in listOf("Q", "W", "E", "R", "SHIFT")) assertTrue(name, state().typed(cap(name).key))
            SystemClock.sleep(70)
            for (i in 0..3) up(i)
            waitFor("all let go") { state().run { !typed(cap("SHIFT").key) && !typed(cap("Q").key) } }
        } finally {
            fingers.clear()
            inst.runOnMainSync { Prefs.keyboard.on = false }
            Native.setInt("ecs", Machine.AUTO)
            Session.restart()
            waitFor("the restart") { !state().ecs && state().running }
        }
    }

    /** How many of the picture's pixels are not its commonest colour. */
    private fun lit() = Native.screenshot()?.let { px -> px.size - px.toList().groupingBy { it }.eachCount().values.max() } ?: 0

    @Test fun aKeyboard() {
        fun key(action: Int, code: Int) = inst.sendKeySync(KeyEvent(action, code))
        for ((code, side, want) in listOf(Triple(KeyEvent.KEYCODE_DPAD_LEFT, 0, 8), Triple(KeyEvent.KEYCODE_O, 0, 2), Triple(KeyEvent.KEYCODE_E, 1, 4))) {
            key(KeyEvent.ACTION_DOWN, code)
            waitFor("$want") { disc(side) == want && disc(1 - side) == -1 }
            key(KeyEvent.ACTION_UP, code)
            waitFor("nothing held") { disc(side) == -1 }
        }
        for ((code, side, want) in listOf(Triple(KeyEvent.KEYCODE_SHIFT_RIGHT, 0, Machine.TOP), Triple(KeyEvent.KEYCODE_ALT_RIGHT, 0, Machine.LOWER_LEFT),
            Triple(KeyEvent.KEYCODE_CTRL_LEFT, 1, Machine.LOWER_RIGHT), Triple(KeyEvent.KEYCODE_NUMPAD_7, 0, 1), Triple(KeyEvent.KEYCODE_NUMPAD_ENTER, 0, Machine.ENTER),
            Triple(KeyEvent.KEYCODE_4, 1, 4), Triple(KeyEvent.KEYCODE_MINUS, 1, Machine.CLEAR))) {
            key(KeyEvent.ACTION_DOWN, code)
            waitFor("key $want") { keys(side) == 1 shl want && keys(1 - side) == 0 }
            key(KeyEvent.ACTION_UP, code)
            waitFor("nothing held") { keys(side) == 0 }
        }
    }

    @Test fun aRemote() {
        fun key(action: Int, code: Int) = inst.sendKeySync(KeyEvent(action, code))
        for ((code, want) in listOf(KeyEvent.KEYCODE_DPAD_CENTER to Machine.TOP, KeyEvent.KEYCODE_MEDIA_REWIND to Machine.LOWER_LEFT,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD to Machine.LOWER_RIGHT, KeyEvent.KEYCODE_PROG_RED to Machine.CLEAR, KeyEvent.KEYCODE_PROG_GREEN to Machine.ENTER)) {
            key(KeyEvent.ACTION_DOWN, code)
            waitFor("$want") { keys() == 1 shl want }
            key(KeyEvent.ACTION_UP, code)
            waitFor("nothing held") { keys() == 0 }
        }
    }

    /** Both televisions: their own pace, and CONFIG on the screen. */
    @Test fun thePictureAndItsPace() {
        try {
            for ((tv, want) in listOf(1 to 50.0, 0 to 59.92)) {
                Native.setInt("video_standard", tv)
                Session.restart()
                SystemClock.sleep(500)
                waitFor("television $tv") { Session.state.value == Session.State.RUNNING && state().running && lit() > 200 }
                SystemClock.sleep(1000)
                val from = Native.frameCount()
                val t = SystemClock.elapsedRealtimeNanos()
                SystemClock.sleep(4000)
                val hz = (Native.frameCount() - from) * 1e9 / (SystemClock.elapsedRealtimeNanos() - t)
                // a screen's own 60 or 50 Hz takes the place of the wall clock
                assertTrue("television $tv: $hz frames a second", hz in want - 1.2..want + 1.2)
                assertEquals(Machine.WIDTH * Machine.HEIGHT, Native.screenshot()!!.size)
            }
        } finally { Native.setInt("video_standard", 0) }
    }

    @Test fun theLayoutIsKeptForEachGame() {
        inst.runOnMainSync {
            Touch.keep(0x1234, Touch(1, true))
            assertEquals(Touch(1, true), Touch.of(0x1234))
            assertEquals(Touch(), Touch.of(0x4321))
            Native.setStr("touch_%08x".format(0x1234), "")
            assertEquals(Touch(), Touch.of(0x1234))
        }
    }

    @Test fun leavingLetsGo() {
        assumeTrue(touch)
        onDisc(90.0).let { (x, y) -> down(0, x, y) }
        assertEquals(4, disc())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        waitFor("the disc let go") { disc() == -1 }
        assertTrue("the machine goes on", Native.isRunning())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        fingers.clear()
    }
}
