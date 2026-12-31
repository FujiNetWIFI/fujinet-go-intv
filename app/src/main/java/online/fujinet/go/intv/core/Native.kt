package online.fujinet.go.intv.core

import android.view.Surface

/**
 * The native side: jzIntv with the FujiNet cartridge, the desktop's session
 * layer, the display and the audio device (app/src/main/cpp/jni_bridge.cpp, and
 * intvsession.h for what each call means). [create] comes first.
 */
object Native {
    init { System.loadLibrary("intv") }

    // lifecycle (on the session's worker thread)
    external fun create(configDir: String, dataDir: String): Boolean
    external fun start(): Boolean
    external fun restart(): Boolean
    external fun stop()
    external fun isRunning(): Boolean
    external fun lastError(): String
    /** Plays the cartridge file at [path] in a power cycle; "" is CONFIG. */
    external fun insert(path: String): Boolean
    /** The console's RESET: starts the game over. */
    external fun reset()
    /** Onto FujiNet's SD card; "+" and where, or "-" and why not. */
    external fun importToSd(path: String): String

    // the console's ROMs, which the user has
    external fun romCount(): Int
    external fun romTitle(i: Int): String
    external fun romAvailable(i: Int): Boolean
    external fun hasSystemRoms(): Boolean
    external fun hasEcsRom(): Boolean
    /** By size and CRC-32, and a zip by what is in it. A line for the user, "+"
     *  before it when something was imported. */
    external fun romImport(path: String): String

    // picture and sound
    external fun setSurface(surface: Surface?)
    external fun setSurfaceSize(w: Int, h: Int)
    external fun setSmooth(smooth: Boolean)
    external fun setVisible(on: Boolean)
    external fun report(): String
    external fun frameCount(): Long
    external fun screenshot(): IntArray?
    external fun setVolume(percent: Int)
    /** Over the volume, and not saved: 0 while the app is out of sight. */
    external fun setGain(gain: Float)

    // settings
    external fun getInt(key: String, def: Int): Int
    external fun setInt(key: String, value: Int)
    external fun getStr(key: String, def: String): String
    external fun setStr(key: String, value: String)
    external fun flush()

    // input
    /** Everything the screen and a remote hold of a controller; see [online.fujinet.go.intv.Hands]. */
    external fun touch(side: Int, keys: Int, disc: Int)
    external fun releaseAll()
    /** See jni_bridge.cpp and [Controls]. */
    external fun controls(out: IntArray)
    external fun key(keysym: Int, down: Boolean): Boolean
    external fun keysymFromEvdev(code: Int): Int
    external fun keysymName(keysym: Int): String
    external fun keyReserved(keysym: Int): Boolean

    // the ECS's keyboard
    external fun ecsType(host: Int, keysym: Int, ch: Int, down: Boolean): Boolean
    external fun ecsPress(key: Int, down: Boolean)
    external fun ecsRelease()
    /** Its caps; see [online.fujinet.go.intv.ui.KeyCaps]. */
    external fun keyboard(): String

    // bindings
    external fun targetCount(): Int
    external fun targetName(target: Int): String?
    external fun bindingKey(target: Int): Int
    external fun bindingButton(target: Int): Int
    external fun bindKey(target: Int, keysym: Int): String
    external fun bindButton(target: Int, button: Int): String
    external fun bindingClear(target: Int)
    external fun bindingsReset()
    external fun padButtonName(button: Int): String

    // gamepads
    external fun padAdded(device: Int, name: String, descriptor: String, mapped: Boolean)
    external fun padRemoved(device: Int)
    external fun padButton(device: Int, button: Int, down: Boolean)
    external fun padAxes(device: Int, axes: FloatArray)
    external fun padsRelease()
    external fun padCount(): Int
    external fun padName(i: Int): String
    external fun padAssign(i: Int, side: Int)
    external fun padAssignment(i: Int): Int
    external fun padSide(i: Int): Int
    external fun padEvent(): String
    external fun captureBegin()
    external fun captureCancel()
    external fun capturePoll(): Int

    /** [Machine.RESET_GAME] and [Machine.RESET_CONFIG], when a key asked for them. */
    external fun takeSysaction(): Int

    // the keypad's overlay cards
    external fun cardCount(): Int
    external fun cardTitle(card: Int): String
    external fun cardAuto(): Int
    external fun cardChoice(): Int
    external fun cardChoose(choice: Int)
    external fun cardImage(side: Int): Int
    external fun cardFile(image: Int): String?
    external fun gameName(): String

    // FujiNet
    external fun fujinetRunning(): Boolean
    external fun fujinetExternal(): Boolean
    external fun fujinetEndpoint(): String
    external fun webUiUrl(): String
    external fun fujinetLog(): String
    external fun fujinetRestart(): Boolean
    external fun fujinetEnded(): Boolean
    external fun validHostPort(text: String): Boolean
}
