package online.fujinet.go.intv.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine

/** The Intellivision II's hand controllers and the ECS's keyboard, drawn as the
 *  desktop app's Controllers window has them, from photographs of both. */
class ControllerArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val picture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = bold
        textAlign = Paint.Align.CENTER
    }

    private fun c(rgb: Int) = 0xFF000000.toInt() or rgb
    private fun solid(rgb: Int): Paint { fill.shader = null; fill.color = c(rgb); return fill }
    private fun glass(argb: Long): Paint { fill.shader = null; fill.color = argb.toInt(); return fill }
    private fun stroke(rgb: Int, w: Float): Paint { line.color = c(rgb); line.strokeWidth = w; return line }
    private fun Canvas.round(b: Box, r: Float, p: Paint) = drawRoundRect(b.x, b.y, b.right, b.bottom, r, r, p)

    // A scene's parts are few and stay put: what they are drawn with is made once.
    private val shaders = HashMap<Any, Shader>()
    fun forget() { shaders.clear(); outlines.clear() }
    private fun shade(key: Any, make: () -> Shader): Paint {
        fill.color = Color.BLACK
        fill.shader = shaders.getOrPut(key, make)
        return fill
    }
    private fun shaded(b: Box, top: Int, bottom: Int) =
        shade(b to top) { LinearGradient(0f, b.y, 0f, b.bottom, c(top), c(bottom), Shader.TileMode.CLAMP) }

    private fun Canvas.label(s: String, b: Box, size: Float, rgb: Int) {
        if (s.isEmpty()) return
        text.color = c(rgb)
        text.textSize = 100f
        text.textSize = min(size, 100f * b.w / text.measureText(s))
        drawText(s, b.cx, b.cy + text.textSize * 0.36f, text)
    }

    // ---- what the parts lie on ----

    fun body(canvas: Canvas, b: Body, dp: Float) = with(canvas) {
        val x = b.box
        when (b.art) {
            Art.CASE -> {
                round(x, 10 * dp, shaded(x, 0x34373A, 0x1C1E20))
                round(x.inset(dp / 2), 10 * dp, stroke(0x0A0B0D, dp))
            }
            Art.HANDSET -> {
                val r = 9 * dp
                round(x, r, shade(b) {
                    LinearGradient(0f, x.y, 0f, x.bottom, intArrayOf(c(BEVEL), c(HANDSET), c(HANDSET), c(SHADE)), floatArrayOf(0f, 0.04f, 0.92f, 1f), Shader.TileMode.CLAMP)
                })
                round(x.inset(dp / 2), r, stroke(0x8A8676, dp))
                if (b.side >= 0 && x.h > 230 * dp) label(Machine.PLAYERS[b.side].uppercase(), Box(x.x + 10 * dp, x.y + 6 * dp, x.w - 20 * dp, 12 * dp), 10 * dp, TAB_LEGEND)
            }
            Art.CONSOLE -> {
                round(x, 6 * dp, shaded(x, 0xD8D4C5, CONSOLE))
                val band = Box(x.x + 6 * dp, x.cy - x.h * 0.27f, x.w - 12 * dp, x.h * 0.54f)
                round(band, 3 * dp, solid(BAND))
                text.letterSpacing = 0.12f
                text.typeface = italic
                label("INTELLIVISION", band.inset(5 * dp), min(band.h * 0.55f, 18 * dp), LEGEND)
                text.typeface = bold
                text.letterSpacing = 0f
            }
        }
    }
    private val italic = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)

    // ---- the keypad and its card ----

    private val outlines = HashMap<Box, Path>()
    /** The card's outline: its lower corners are cut much rounder than its upper. */
    private fun outline(b: Box): Path = outlines.getOrPut(b) {
        val s = b.w / Card.W
        val top = 2.26f * s
        val low = 9f * s
        Path().apply { addRoundRect(RectF(b.x, b.y, b.right, b.bottom), floatArrayOf(top, top, top, top, low, low, low, low), Path.Direction.CW) }
    }

    fun keypad(canvas: Canvas, p: Part, held: Int, card: Cards.Picture?, dp: Float) = with(canvas) {
        val b = p.box
        val s = Card.scale(b, p.card)
        val r = 0.4f * 5.2f * s
        if (p.card && card != null) {
            val shape = outline(b)
            val n = save()
            clipPath(shape)
            drawBitmap(card.bitmap, card.crop, RectF(b.x, b.y, b.right, b.bottom), picture)
            restoreToCount(n)
            line.color = 0x59000000
            line.strokeWidth = dp
            drawPath(shape, line)
            for (i in 0 until 12) if (held shr Machine.KEYPAD[i] and 1 != 0) {
                val k = Card.key(b, true, i)
                round(k, r, glass(0x737BC653))
                round(k, r, stroke(HELD, 3 * dp))
            }
            return
        }
        val plate = Card.plate(b, p.card)
        round(plate, r, solid(KEYPAD))
        round(plate, r, stroke(0x3A3734, dp))
        for (i in 0 until 12) {
            val key = Machine.KEYPAD[i]
            val on = held shr key and 1 != 0
            val k = Card.key(b, p.card, i)
            round(k, r, solid(if (on) HELD else KEYFACE))
            round(k, r, stroke(if (on) 0xFFFFFF else KEYRED, maxOf(0.14f * 5.2f * s, dp)))
            val name = Machine.legend(key)
            label(name, k.inset(1.2f * s), k.h * if (name.length == 1) 0.56f else 0.34f, if (on) 0 else LEGEND)
        }
    }

    // ---- the disc ----

    private val wedge = Path()

    fun disc(canvas: Canvas, b: Box, held: Int, dp: Float) = with(canvas) {
        val r = b.w / 2
        val s = r / 19f
        drawCircle(b.cx, b.cy, r, shade(b) { RadialGradient(b.cx - r * 0.3f, b.cy - r * 0.3f, r * 1.5f, c(0xF0EBD3), c(0xBEB9A6), Shader.TileMode.CLAMP) })
        drawCircle(b.cx, b.cy, r - dp / 2, stroke(SHADE, dp))
        val d = 16.5f * s
        drawCircle(b.cx, b.cy, d, shade(b to "disc") { RadialGradient(b.cx - d * 0.25f, b.cy - d * 0.25f, d * 1.3f, c(0x34362F), c(0x121311), Shader.TileMode.CLAMP) })
        for (i in 0 until 5) drawCircle(b.cx, b.cy, d * (0.3f + 0.14f * i), stroke(DISC_RING, dp))
        for (i in 0 until 16) {
            val a = (i + 0.5f) * PI.toFloat() / 8
            drawLine(b.cx + cos(a) * d * 0.22f, b.cy - sin(a) * d * 0.22f, b.cx + cos(a) * d * 0.97f, b.cy - sin(a) * d * 0.97f, stroke(DISC_RING, dp))
        }
        if (held >= 0) {
            val from = -held * 22.5f - 11.25f
            wedge.rewind()
            wedge.arcTo(b.cx - d, b.cy - d, b.cx + d, b.cy + d, from, 22.5f, true)
            val i = d * 0.22f
            wedge.arcTo(b.cx - i, b.cy - i, b.cx + i, b.cy + i, from + 22.5f, -22.5f, false)
            wedge.close()
            drawPath(wedge, glass(0xBF7BC653))
        }
    }

    // ---- buttons ----

    /** One of a handset's three. */
    fun action(canvas: Canvas, p: Part, on: Boolean, dp: Float) = with(canvas) {
        val b = p.box
        val r = min(8 * dp, b.w * 0.25f)
        round(b, r, solid(if (on) HELD else TAB))
        round(b.inset(dp / 2), r, stroke(if (on) 0xFFFFFF else TAB_EDGE, (if (on) 2f else 1.2f) * dp))
        label(p.label, b.inset(4 * dp), min(14 * dp, b.h * 0.4f), if (on) 0x111111 else INK)
    }

    /** The console's RESET, or one of the app's own. */
    fun button(canvas: Canvas, p: Part, on: Boolean, dp: Float) = with(canvas) {
        val b = p.box
        round(b, 6 * dp, solid(if (on) HELD else 0x24272A))
        round(b.inset(dp / 2), 6 * dp, stroke(if (on) 0xFFFFFF else 0x0A0B0D, dp))
        val ink = if (on) 0x111111 else LEGEND
        val inner = Box(b.x + 4 * dp, b.y, b.w - 8 * dp, b.h)
        if (p.legend.isEmpty()) label(p.label, inner, min(12 * dp, b.h * 0.4f), ink)
        else {
            label(p.label, inner.top(b.h * 0.6f), min(12 * dp, b.h * 0.34f), ink)
            label(p.legend, inner.below(b.h * 0.56f).top(b.h * 0.32f), min(9.5f * dp, b.h * 0.26f), if (on) 0x111111 else 0xA7A498)
        }
    }

    // ---- the ECS's keyboard ----

    fun keyboard(canvas: Canvas, keys: KeyCaps, area: Box, panel: Box, held: Controls, dp: Float, chosen: Int = -1) = with(canvas) {
        round(panel, 8 * dp, shaded(panel, 0xDDD8C4, 0xBDB7A1))
        round(area.inset(-2 * dp), 5 * dp, solid(ECS_PLATE))
        keys.caps.forEachIndexed { i, cap ->
            val b = keys.place(area, cap).let { it.copy(x = it.x + 0.5f * dp, w = it.w - dp) }
            val on = held.typed(cap.key)
            val r = min(b.w, b.h) * 0.14f
            val deep = min(3 * dp, b.h * 0.08f)
            val top = b.copy(y = b.y + if (on) deep * 0.6f else 0f, h = b.h - deep)
            round(b.below(deep), r, solid(if (cap.white) 0xA9A797 else 0x050607))
            round(top, r, if (on) solid(HELD) else if (cap.white) solid(ECS_RTN) else shaded(top, 0x2C2F36, ECS_KEY))
            legend(cap, top, if (on || cap.white) 0x111111 else LEGEND, dp)
            if (i == chosen) round(b.inset(-1.5f * dp), r + dp, stroke(KEYRED, 3.5f * dp))
        }
    }

    private fun Canvas.legend(cap: Cap, b: Box, ink: Int, dp: Float) {
        val inner = b.inset(min(3 * dp, b.w * 0.06f))
        val unit = min(b.h, 54 * dp)
        when {
            cap.label == "SPACE" -> Unit
            cap.white -> {
                label("↵", inner.top(inner.h * 0.5f), unit * 0.4f, ink)
                label("RTN", inner.below(inner.h * 0.5f), unit * 0.28f, ink)
            }
            cap.shifted.isNotEmpty() -> {
                label(cap.shifted, inner.top(inner.h * 0.4f), unit * 0.3f, ink)
                label(cap.label, inner.below(inner.h * 0.38f), unit * 0.42f, ink)
            }
            cap.label.codePointCount(0, cap.label.length) == 1 -> label(cap.label, inner, unit * 0.46f, ink)
            else -> label(cap.label, inner, unit * 0.3f, ink)
        }
    }

    /** The one that a remote is on. */
    fun chosen(canvas: Canvas, b: Box, dp: Float) {
        canvas.round(b.inset(-2 * dp), 7 * dp, stroke(0x111111, 6 * dp))
        canvas.round(b.inset(-2 * dp), 7 * dp, stroke(0xFFFFFF, 3 * dp))
    }

    /** The key or button a control has, over it. */
    fun tag(canvas: Canvas, x: Float, y: Float, s: String, dp: Float, widest: Float) {
        text.textSize = 10 * dp
        val w = min(text.measureText(s) + 8 * dp, widest)
        val b = Box(x - w / 2, y - 7.5f * dp, w, 15 * dp)
        canvas.round(b, 5 * dp, glass(0xD0000000))
        canvas.label(s, Box(b.x + 3 * dp, b.y, b.w - 6 * dp, b.h), 10 * dp, 0xFFFFFF)
    }

    private companion object {
        const val HANDSET = 0xCFCBB8
        const val BEVEL = 0xE4E1D2
        const val SHADE = 0xA39F8E
        const val KEYPAD = 0x1A1816
        const val KEYFACE = 0x141312
        const val KEYRED = 0xE04A32
        const val LEGEND = 0xF2F0EA
        const val DISC_RING = 0x33352F
        const val TAB = 0xBDB9A6
        const val TAB_EDGE = 0x8F8B7A
        const val TAB_LEGEND = 0x5C584A
        const val INK = 0x35332B
        const val CONSOLE = 0xC9C5B5
        const val BAND = 0x0A0B0D
        const val ECS_PLATE = 0xC4BEA8
        const val ECS_KEY = 0x1B1D22
        const val ECS_RTN = 0xECEAE2
        const val HELD = 0x7BC653
    }
}
