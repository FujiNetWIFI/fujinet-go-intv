package online.fujinet.go.intv

import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.concurrent.thread
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native
import online.fujinet.go.intv.ui.AppScreen
import online.fujinet.go.intv.ui.Screen
import online.fujinet.go.intv.ui.Ui

class MainActivity : ComponentActivity() {
    private lateinit var ui: Ui
    private lateinit var root: View
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private var wifi: WifiManager.WifiLock? = null
    private val keysDown = HashSet<Int>()

    private fun picker(want: Media.For) = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) Session.run { Media.open(applicationContext, uris, want) }
    }
    // several at once: a .bin has its .cfg beside it, and the ROMs are two files or three
    private val openFile = picker(Media.For.ANY)
    private val romFiles = picker(Media.For.ROMS)
    private val sdFile = picker(Media.For.SD)
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) SessionService.start(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == ACTION_SHUTDOWN) return shutdown()
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_MUSIC
        val tv = (getSystemService(UI_MODE_SERVICE) as UiModeManager).currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        ui = Ui(
            tv = tv,
            // some TVs and boxes say that they have a touchscreen
            touch = packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
                !packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
            openCartridge = { pick(Media.For.ANY) { openFile.launch(ANY) } },
            importRoms = { pick(Media.For.ROMS) { romFiles.launch(ANY) } },
            importToSd = { pick(Media.For.SD) { sdFile.launch(ANY) } },
            shutdown = ::shutdown,
        )
        SessionService.start(this)
        root = KeyRoot(this).also { root ->
            root.addView(ComposeView(this).apply { setContent { AppScreen(ui) } })
            setContentView(root)
            root.requestFocus()
        }
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        thread { Media.dropFolder(applicationContext) }      // it must be there to be copied to
        if (savedInstanceState == null) openIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_SHUTDOWN) shutdown() else { openIntent(intent); debugIntent(intent) }
    }

    override fun onStart() {
        super.onStart()
        if (!::ui.isInitialized) return
        Native.setVisible(true)
        focusAudio(true)
        val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        else @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
        wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
            ?.createWifiLock(mode, "fngointv")?.apply { setReferenceCounted(false); acquire() }
        debugIntent(intent)
    }

    override fun onStop() {
        if (::ui.isInitialized) {
            wifi?.release()
            letGo()
            Native.setVisible(false)
            Native.flush()
            focusAudio(false)
        }
        super.onStop()
    }

    private fun shutdown() {
        finishAndRemoveTask()
        SessionService.shutdown(this)
    }

    // ---- sound ---------------------------------------------------------------

    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { change ->
                Native.setGain(when (change) {
                    AudioManager.AUDIOFOCUS_GAIN -> 1f
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> 0.25f
                    else -> 0f
                })
            }.build()
    }

    // The machine keeps running behind another screen, for the network's sake;
    // it is quiet there unless asked not to be.
    private fun focusAudio(visible: Boolean) {
        if (visible) { audio.requestAudioFocus(focus); Native.setGain(1f) }
        else if (!Prefs.soundBehind.on) { audio.abandonAudioFocusRequest(focus); Native.setGain(0f) }
    }

    // ---- files ---------------------------------------------------------------

    /** A file from another app, by "open with" or "share". */
    private fun openIntent(intent: Intent) {
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
            else -> null
        } ?: return
        if (uri.scheme != "content") return
        ui.closeAll()
        Session.run { Media.open(applicationContext, listOf(uri)) }
    }

    /** What was put in the app's folder first, then the file picker. */
    private fun pick(want: Media.For, launch: () -> Unit) = Session.run {
        if (Media.importLeft(applicationContext, want)) return@run
        runOnUiThread {
            // Android TV answers for a file picker with a stub that has none
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .resolveActivity(packageManager)
            try {
                if (picker == null || picker.packageName.endsWith(".frameworkpackagestubs")) throw ActivityNotFoundException()
                launch()
            } catch (_: ActivityNotFoundException) {
                Session.say("This device has no file picker. See Help: On a TV")
            }
        }
    }

    // ---- keys and pads ---------------------------------------------------------

    private fun letGo() {
        keysDown.clear()
        remote = 0
        typed.clear()
        Hands.letGo()
        Native.padsRelease()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!::ui.isInitialized) return
        if (!hasFocus) letGo() else systemBars()
    }

    fun systemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val phone = resources.configuration.smallestScreenWidthDp < 600
        if (Prefs.fullscreen.on || ui.tv || (landscape && phone)) c.hide(WindowInsetsCompat.Type.systemBars())
        else c.show(WindowInsetsCompat.Type.systemBars())
    }

    /**
     * Holds the focus while a game plays, and so sees each key before Android
     * does: after a touch it would keep the first arrow or D-pad press for
     * itself, to leave touch mode.
     */
    private class KeyRoot(private val activity: MainActivity) : FrameLayout(activity) {
        init {
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false
        }

        override fun dispatchKeyEventPreIme(event: KeyEvent) =
            (activity.ui.gaming && activity.onGameKey(event)) || super.dispatchKeyEventPreIme(event)
    }

    /** Back to the game: the keys are its own again. */
    fun focusGame() = root.requestFocus()

    @android.annotation.SuppressLint("RestrictedApi")     // it is Activity's own, hidden by androidx
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        (::ui.isInitialized && onGameKey(event)) || super.dispatchKeyEvent(event)

    private fun onGameKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        // Releases always get through: what was held when a screen opened must not stick.
        if (!ui.gaming && !ui.capturing && down) return false

        val pad = Pads.isPad(event.device)
        // The menu's button: a remote's or a pad's Back, or a pad's Guide.
        if (ui.gaming && (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_MENU ||
                (pad && event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE))
        ) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) ui.open(Screen.MENU)
            return true
        }
        if (pad && Pads.onKey(event)) return true
        // A TV passes on some of its remote's keys pressed and let go at once, which
        // a game, looking now and then, could miss.
        if (!down && !late && ui.gaming && event.eventTime - event.downTime < SHORTEST_MS) {
            root.postDelayed({ late = true; try { onGameKey(event) } finally { late = false } }, SHORTEST_MS)
            return true
        }
        if (ui.capturing) return Keys.isKeyboard(event) && ui.captureKey(event)
        if (ui.gaming && remoteKey(event, down)) return true
        return Keys.isKeyboard(event) && onKeyboard(event, down)
    }

    private var late = false
    private var remote = 0

    /** What a TV remote has besides its arrows, which press player 1's disc: OK is
     *  the top button, the tape keys the lower two, its digits are the keypad's,
     *  and red and green are clear and enter. Play brings up the whole keypad. */
    private fun remoteKey(event: KeyEvent, down: Boolean): Boolean {
        val code = event.keyCode
        val key = when (code) {
            KeyEvent.KEYCODE_DPAD_CENTER -> Machine.TOP
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_PROG_YELLOW -> Machine.LOWER_LEFT
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_PROG_BLUE -> Machine.LOWER_RIGHT
            KeyEvent.KEYCODE_PROG_RED -> Machine.CLEAR
            KeyEvent.KEYCODE_PROG_GREEN -> Machine.ENTER
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { if (!down) ui.open(Screen.REMOTE); return true }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ->
                if (event.device?.let { !it.isVirtual && it.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC } == true) code - KeyEvent.KEYCODE_0 else return false
            else -> return false
        }
        if (event.repeatCount == 0) {
            remote = if (down) remote or (1 shl key) else remote and (1 shl key).inv()
            Hands.hold(Hands.From.REMOTE, 0, remote)
        }
        return true
    }

    private fun onKeyboard(event: KeyEvent, down: Boolean): Boolean {
        if (down && event.repeatCount == 0) when {
            event.keyCode == KeyEvent.KEYCODE_F9 -> { Prefs.controls.toggle(); return true }
            event.keyCode == KeyEvent.KEYCODE_F10 -> { Prefs.typeOnEcs.toggle(); Session.say(if (Prefs.typeOnEcs.on) "The keyboard types on the ECS" else "The keyboard works the controllers"); return true }
            event.keyCode == KeyEvent.KEYCODE_F11 -> { Prefs.fullscreen.on = !Prefs.fullscreen.on; systemBars(); return true }
            event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_O -> { ui.openCartridge(); return true }
            event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_R -> { Session.resetToConfig(); return true }
            event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_COMMA -> { ui.open(Screen.SETTINGS); return true }
            event.isCtrlPressed && event.isShiftPressed && event.keyCode == KeyEvent.KEYCODE_H -> { ui.open(Screen.HELP); return true }
        }
        val sym = Keys.keysym(event)
        if (sym == 0) return false
        // the key's own number, for its release may come with another character
        val host = if (event.scanCode != 0) event.scanCode else 0x1000 + event.keyCode
        if (event.repeatCount > 0) return sym in keysDown || host in typed
        if (down) {
            if (Prefs.typeOnEcs.on && now.look().ecs && Native.ecsType(host, sym, event.unicodeChar, true)) { typed[host] = sym; return true }
            keysDown += sym
        } else {
            typed.remove(host)?.let { return Native.ecsType(host, it, 0, false) }
            if (!keysDown.remove(sym)) return false
        }
        return Native.key(sym, down)
    }
    private val typed = HashMap<Int, Int>()
    private val now = Controls()

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        if (::ui.isInitialized && (ui.gaming || ui.capturing) && Pads.onMotion(event)) true
        else super.dispatchGenericMotionEvent(event)

    // For tests on a device, in debug builds only; cart is under filesDir:
    //   am start ... --es cart x.rom | --ez config true | --es set key=value | --es screen MENU
    private fun debugIntent(intent: Intent) {
        if (!BuildConfig.DEBUG) return
        val set = intent.getStringExtra("set")
        val config = intent.getBooleanExtra("config", false)
        val cart = intent.getStringExtra("cart")
        listOf("set", "config", "cart").forEach(intent::removeExtra)
        intent.getStringExtra("screen")?.let { ui.open(Screen.valueOf(it)) }
        intent.removeExtra("screen")
        if (set != null || config || cart != null) lifecycleScope.launch {
            Session.state.first { it == Session.State.RUNNING || it == Session.State.NO_ROMS }
            set?.split(';')?.forEach { one ->
                val (k, v) = one.split('=', limit = 2)
                if (v.toIntOrNull() != null) Native.setInt(k, v.toInt()) else Native.setStr(k, v)
            }
            if (set != null) Session.restart()
            if (config) Session.resetToConfig()
            if (cart != null) Session.run { Media.openFile(applicationContext, File(filesDir, cart)) }
        }
    }

    companion object {
        /** The least a key is held: more than three of the console's frames. */
        const val SHORTEST_MS = 60L
        private val ANY = arrayOf("*/*")
        const val ACTION_SHUTDOWN = "online.fujinet.go.intv.SHUTDOWN"
    }
}
