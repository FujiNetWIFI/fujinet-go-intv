package online.fujinet.go.intv.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import online.fujinet.go.intv.Hands
import online.fujinet.go.intv.Session
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

/**
 * The touch controls. A plain View, not Compose: touches come here unbuffered,
 * straight from the event to the machine, and any number of fingers each hold
 * their own part.
 *
 * It also shows what every other source holds (a gamepad, a keyboard), as the
 * desktop's Controllers window does.
 */
@SuppressLint("ViewConstructor")
class ControlsView(context: Context) : View(context), Choreographer.FrameCallback {
    private val art = ControllerArt()
    private val cards = Cards(context)
    private val dp = resources.displayMetrics.density

    var scene = Scene(Box(0f, 0f, 0f, 0f))
        set(value) { if (field != value) { releaseAll(); art.forget(); field = value; invalidate() } }
    var haptics = true
    var showBindings = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var showCards = true
        set(value) { if (field != value) { field = value; invalidate() } }
    var onHand: () -> Unit = {}
    var onKeyboard: () -> Unit = {}

    /** [key] is a keypad key or a cap by its place, [disc] the disc's position; -1 for none. */
    private class Hold(val part: Part) { var key = -1; var disc = -1 }
    private val holds = HashMap<Int, Hold>()

    private var now = Controls()
    private var next = Controls()

    private val caps by lazy { KeyCaps.parse(Native.keyboard()) }
    private val typing by lazy { KeyHands(caps, Native::ecsPress) { ms, then -> postDelayed(then, ms) } }

    init { contentDescription = "Controllers" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); Choreographer.getInstance().postFrameCallback(this) }
    override fun onDetachedFromWindow() {
        releaseAll()
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        Choreographer.getInstance().postFrameCallback(this)
        if (scene.parts.isEmpty()) return
        next.look()
        if (!next.v.contentEquals(now.v)) {
            now = next.also { next = now }
            invalidate()
        }
    }

    // ---- touch ---------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { lift(); requestUnbufferedDispatch(e) }
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i), e.eventTime)
            }
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until e.pointerCount) holds[e.getPointerId(i)]?.let { move(it, e.getX(i), e.getY(i)) }
            // where a finger lifts is not a movement: it rolls as it goes
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                holds.remove(e.getPointerId(e.actionIndex))?.let { up(it, e.eventTime, true) }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun down(id: Int, x: Float, y: Float, time: Long) {
        val p = scene.parts.getOrNull(scene.hit(x, y)) ?: return
        // a second finger on the same disc changes nothing
        if (p.kind == Kind.DISC && holds.values.any { it.part === p }) return
        val h = Hold(p)
        holds[id] = h
        when (p.kind) {
            Kind.DISC, Kind.KEYPAD -> move(h, x, y)
            Kind.ACTION -> { h.key = p.key; send(p.side); buzz() }
            Kind.KEYBOARD -> {
                h.key = caps.at(p.box, x, y)
                if (h.key >= 0) { typing.down(h.key, time); buzz() }
            }
            Kind.RESET, Kind.HAND, Kind.KEYS -> buzz()
        }
        invalidate()
    }

    /** A finger stays with the part it came down on, and slides over the whole of it. */
    private fun move(h: Hold, x: Float, y: Float) {
        val b = h.part.box
        val more = when (h.part.kind) {
            Kind.DISC -> {
                val at = discAt(x - b.cx, y - b.cy, b.w / 2, h.disc)
                if (at == h.disc) return
                (h.disc < 0).also { h.disc = at }
            }
            Kind.KEYPAD -> {
                val at = Card.at(x, y, b, h.part.card, h.key.takeIf { it >= 0 }?.let(Machine.KEYPAD::indexOf) ?: -1)
                val key = if (at < 0) -1 else Machine.KEYPAD[at]
                if (key == h.key) return
                h.key = key
                key >= 0
            }
            else -> return
        }
        send(h.part.side)
        if (more) buzz()
    }

    private fun up(h: Hold, time: Long, lifted: Boolean) {
        when (h.part.kind) {
            Kind.DISC, Kind.KEYPAD, Kind.ACTION -> send(h.part.side)
            Kind.KEYBOARD -> if (h.key >= 0) typing.up(h.key, time)
            Kind.RESET -> if (lifted) Session.reset()
            Kind.HAND -> if (lifted) onHand()
            Kind.KEYS -> if (lifted) onKeyboard()
        }
        invalidate()
    }

    /** Every finger's part of a controller at once. */
    private fun send(side: Int) {
        var keys = 0
        var disc = -1
        for (h in holds.values) if (h.part.side == side) when (h.part.kind) {
            Kind.DISC -> disc = h.disc
            Kind.KEYPAD, Kind.ACTION -> if (h.key >= 0) keys = keys or (1 shl h.key)
            else -> Unit
        }
        Hands.hold(Hands.From.SCREEN, side, keys, disc)
    }

    /** Every finger is off; a SHIFT that waits for its key goes on waiting. */
    private fun lift() {
        val all = holds.values.toList()
        holds.clear()
        all.forEach { up(it, android.os.SystemClock.uptimeMillis(), false) }
    }

    fun releaseAll() {
        lift()
        if (scene.parts.any { it.kind == Kind.KEYBOARD }) typing.letGo()
    }

    private fun buzz() {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // ---- drawing ----------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        for (b in scene.bodies) art.body(canvas, b, dp)
        for (p in scene.parts) when (p.kind) {
            Kind.DISC -> art.disc(canvas, p.box, now.disc(p.side), dp)
            Kind.KEYPAD -> art.keypad(canvas, p, now.keys(p.side), if (p.card && showCards) cards.of(p.side) else null, dp)
            Kind.ACTION -> art.action(canvas, p, now.keys(p.side) shr p.key and 1 != 0, dp)
            Kind.KEYBOARD -> art.keyboard(canvas, caps, p.box, p.reach, now, dp)
            Kind.RESET, Kind.HAND, Kind.KEYS -> art.button(canvas, p, holds.values.any { it.part === p }, dp)
        }
        if (showBindings) scene.parts.forEach { tags(canvas, it) }
    }

    private fun tags(canvas: Canvas, p: Part) {
        fun tag(target: Int, x: Float, y: Float, widest: Float) {
            val key = Native.bindingKey(target)
            val button = Native.bindingButton(target)
            val names = listOfNotNull(
                if (key != 0) Native.keysymName(key).replace("Keypad ", "KP ") else null,
                if (button >= 0) Native.padButtonName(button) else null)
            if (names.isNotEmpty()) art.tag(canvas, x, y, names.joinToString(" / "), dp, widest)
        }
        val b = p.box
        when (p.kind) {
            Kind.DISC -> for (way in 0 until Machine.WAYS step 2) {
                val a = Math.toRadians(way * 22.5)
                tag(Machine.discTarget(p.side, way), b.cx + (Math.cos(a) * b.w * 0.36f).toFloat(), b.cy - (Math.sin(a) * b.w * 0.36f).toFloat(), b.w * 0.28f)
            }
            Kind.KEYPAD -> Machine.KEYPAD.forEachIndexed { i, key -> Card.key(b, p.card, i).let { tag(Machine.keyTarget(p.side, key), it.cx, it.bottom, it.w * 1.2f) } }
            Kind.ACTION -> tag(Machine.keyTarget(p.side, p.key), b.cx, b.bottom - 4 * dp, b.w)
            Kind.RESET -> tag(Machine.RESET_GAME_TARGET, b.cx, b.y + 4 * dp, b.w)
            else -> Unit
        }
    }
}
