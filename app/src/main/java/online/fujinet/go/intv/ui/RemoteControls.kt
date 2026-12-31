package online.fujinet.go.intv.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import online.fujinet.go.intv.Hands
import online.fujinet.go.intv.MainActivity
import online.fujinet.go.intv.Prefs
import online.fujinet.go.intv.Session
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

/** Its part of the screen. */
const val REMOTE_CONTROLS = 0.3f

/** What a remote has no key for, beside the picture: player 1's keypad, its
 *  three buttons and RESET. The arrows go from one to the next, OK holds one,
 *  Back puts them away. */
@Composable
fun RemoteControls(ui: Ui) = AndroidView({ RemoteControlsView(it, ui) }, Modifier.fillMaxSize())

/** The ECS's keyboard under the picture: the arrows go from key to key. */
@Composable
fun RemoteKeyboard(ui: Ui) = AndroidView({ RemoteKeyboardView(it, ui) }, Modifier.fillMaxSize())

/** Four rows of the keypad, a row of the buttons, and RESET. */
const val REMOTE_SPOTS = 16
private val UNDER = listOf(Machine.LOWER_LEFT, Machine.TOP, Machine.LOWER_RIGHT)

fun spotBeside(at: Int, code: Int): Int = when (code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> if (at % 3 > 0) at - 1 else at
    KeyEvent.KEYCODE_DPAD_RIGHT -> if (at % 3 < 2 && at < 15) at + 1 else at
    KeyEvent.KEYCODE_DPAD_UP -> if (at == 15) 13 else if (at >= 3) at - 3 else at
    KeyEvent.KEYCODE_DPAD_DOWN -> if (at >= 12) 15 else at + 3
    else -> at
}

@SuppressLint("ViewConstructor")
private abstract class Chooser(context: Context, private val ui: Ui) : View(context) {
    protected val art = ControllerArt()
    protected val dp = resources.displayMetrics.density
    protected val now = Controls()

    init { isFocusable = true; isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false }

    abstract fun go(code: Int)
    abstract fun press(time: Long)
    abstract fun release(event: KeyEvent?)

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post { requestFocus() } }
    override fun onDetachedFromWindow() { release(null); super.onDetachedFromWindow() }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = art.forget()

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> go(code)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> if (event.repeatCount == 0) press(event.eventTime)
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (event.repeatCount == 0) ui.closeAll()
            else -> return super.onKeyDown(code, event)
        }
        invalidate()
        return true
    }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean = when (code) {
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> { release(event); invalidate(); true }
        else -> super.onKeyUp(code, event)
    }

    override fun onDraw(canvas: Canvas) {
        now.look()
        postInvalidateDelayed(50)                           // the console sees a press with its next frame
    }
}

@SuppressLint("ViewConstructor")
private class RemoteControlsView(context: Context, ui: Ui) : Chooser(context, ui) {
    private val cards = Cards(context)
    private val card = Prefs.showCards.on && Native.cardImage(0) >= 0
    private var at = 0
    private var held = -1
    init { contentDescription = "Keypad" }

    override fun go(code: Int) { at = spotBeside(at, code) }
    override fun press(time: Long) = hold(at)
    override fun release(event: KeyEvent?) {
        val spot = held
        if (event == null || event.eventTime - event.downTime >= MainActivity.SHORTEST_MS) hold(-1)
        else postDelayed({ if (held == spot) hold(-1) }, MainActivity.SHORTEST_MS)
    }

    private fun hold(spot: Int) {
        if (spot == 15 && held != 15) Session.reset()
        held = spot
        val key = when (spot) { in 0..11 -> Machine.KEYPAD[spot]; in 12..14 -> UNDER[spot - 12]; else -> -1 }
        Hands.hold(Hands.From.REMOTE, 0, if (key >= 0) 1 shl key else 0)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val wide = width * REMOTE_CONTROLS
        val all = Box(width - wide, 0f, wide, height.toFloat()).inset(8 * dp)
        val row = 40 * dp
        val pad = Layout.fit(Box(all.x + 8 * dp, all.y + 8 * dp, all.w - 16 * dp, all.h - 2 * row - 28 * dp), if (card) Card.RATIO else Card.PLATE_RATIO)
        art.body(canvas, Body(Art.HANDSET, all), dp)
        art.keypad(canvas, Part(Kind.KEYPAD, pad, pad, card = card), now.keys(0), if (card) cards.of(0) else null, dp)
        if (at < 12) art.chosen(canvas, Card.key(pad, card, at), dp)
        for (i in 0 until 4) {
            val b = if (i < 3) Box(all.x + 8 * dp + i * (all.w - 16 * dp) / 3, all.bottom - 2 * row - 12 * dp, (all.w - 16 * dp) / 3, row).inset(2 * dp)
                else Box(all.x + 8 * dp, all.bottom - row - 6 * dp, all.w - 16 * dp, row).inset(2 * dp)
            if (i < 3) art.action(canvas, Part(Kind.ACTION, b, b, 0, UNDER[i], Machine.legend(UNDER[i])), now.keys(0) shr UNDER[i] and 1 != 0, dp)
            else art.button(canvas, Part(Kind.RESET, b, b, label = "RESET"), held == 15, dp)
            if (at == 12 + i) art.chosen(canvas, b, dp)
        }
    }
}

@SuppressLint("ViewConstructor")
private class RemoteKeyboardView(context: Context, ui: Ui) : Chooser(context, ui) {
    private val keys = KeyCaps.parse(Native.keyboard())
    private val hands = KeyHands(keys, Native::ecsPress) { ms, then -> postDelayed(then, ms) }
    private var board = Part(Kind.KEYBOARD, Box(0f, 0f, 1f, 1f), Box(0f, 0f, 1f, 1f))
    /** RTN, which is what most programs ask for. */
    private var at = keys.caps.indexOfFirst { it.white }.coerceAtLeast(0)
    private var down = -1
    init { contentDescription = "ECS keyboard" }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        board = Layout.withKeyboard(w.toFloat(), h.toFloat(), dp).parts[0]
    }
    override fun go(code: Int) {
        at = when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> keys.beside(at, -1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> keys.beside(at, 1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> keys.beside(at, 0, -1)
            else -> keys.beside(at, 0, 1)
        }
    }
    override fun press(time: Long) { letUp(time); down = at; hands.down(at, time) }
    override fun release(event: KeyEvent?) {
        if (event == null) { hands.letGo(); down = -1 } else letUp(event.eventTime)
    }
    private fun letUp(time: Long) { if (down >= 0) hands.up(down, time); down = -1 }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        art.keyboard(canvas, keys, board.box, board.reach, now, dp, at)
    }
}
