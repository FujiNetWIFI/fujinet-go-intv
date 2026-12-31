package online.fujinet.go.intv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import online.fujinet.go.intv.core.Native

/** The keypad overlay cards' pictures, under assets/overlays. Main thread: one
 *  is some 30 KB, and there are two at the most on the screen. */
class Cards(private val context: Context) {
    class Picture(val bitmap: Bitmap, val crop: Rect)
    private val loaded = HashMap<Int, Picture?>()

    fun of(side: Int): Picture? {
        val image = Native.cardImage(side)
        if (image < 0) return null
        if (loaded.size > 4) loaded.clear()
        return loaded.getOrPut(image) {
            val f = Native.cardFile(image)?.split('\t') ?: return@getOrPut null
            val at = f.drop(1).map(String::toInt)
            runCatching { context.assets.open("overlays/${f[0]}").use(BitmapFactory::decodeStream) }.getOrNull()
                ?.let { Picture(it, Rect(at[0], at[1], at[2] + 1, at[3] + 1)) }
        }
    }
}
