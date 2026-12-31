package online.fujinet.go.intv.ui

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import online.fujinet.go.intv.Hands
import online.fujinet.go.intv.Keys
import online.fujinet.go.intv.core.Native

enum class Screen { MENU, CARTRIDGES, SETTINGS, MAPPING, ROMS, CARDS, REMOTE, KEYBOARD, WEB, LOG, HELP, ABOUT }

/** What is on the screen over the game. */
class Ui(
    val tv: Boolean,
    val touch: Boolean,
    val openCartridge: () -> Unit,
    val importRoms: () -> Unit,
    val importToSd: () -> Unit,
    val shutdown: () -> Unit,
) {
    private val stack = mutableStateListOf<Screen>()
    val screen: Screen? get() = stack.lastOrNull()
    /** Keys and pads belong to the game. */
    val gaming get() = stack.isEmpty()

    /** The Help topic to open at. */
    var helpTopic by mutableStateOf("")

    fun open(s: Screen, topic: String = "") {
        if (gaming) { Hands.letGo(); Native.padsRelease() }
        if (s == Screen.HELP) helpTopic = topic
        stack.remove(s)
        stack += s
    }

    fun close() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex); stopMapping() }
    fun closeAll() { stack.clear(); stopMapping() }

    // ---- Map: a control waits for a key or a button ----
    var target by mutableIntStateOf(-1)
        private set
    var mapNote by mutableStateOf("")
    val capturing get() = target >= 0

    fun capture(t: Int) {
        target = t
        mapNote = "Press a key or a gamepad button for ${Native.targetName(t)}"
        Native.captureBegin()
    }

    fun stopMapping() {
        if (target >= 0) Native.captureCancel()
        target = -1
    }

    fun captureKey(e: KeyEvent): Boolean {
        val sym = Keys.keysym(e)
        if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount > 0) return true
        if (e.keyCode == KeyEvent.KEYCODE_BACK || sym == Keys.ESCAPE) { mapNote = ""; stopMapping(); return true }
        if (sym == 0) return false
        if (Native.keyReserved(sym)) { mapNote = "F9 to F12 belong to the app: they cannot be mapped"; return true }
        val t = target
        val stolen = Native.bindKey(t, sym)
        if (Native.bindingKey(t) != sym) { mapNote = "That key cannot be mapped"; return true }
        bound(t, Native.keysymName(sym), stolen)
        return true
    }

    fun pollCapture() {
        if (target < 0) return
        val button = Native.capturePoll()
        if (button == -2) return
        val t = target
        bound(t, Native.padButtonName(button), Native.bindButton(t, button))
    }

    private fun bound(t: Int, what: String, stolen: String) {
        mapNote = "${Native.targetName(t)} is now $what" + if (stolen.isEmpty()) "" else " (taken from $stolen)"
        stopMapping()
    }
}
