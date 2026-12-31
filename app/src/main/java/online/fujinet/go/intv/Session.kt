package online.fujinet.go.intv

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import online.fujinet.go.intv.core.Native

/**
 * The one machine this process runs. It outlives every activity: the service
 * keeps the process, and the machine and FujiNet go on behind another screen.
 *
 * What can take time (starting, stopping, loading, importing) runs in order on
 * a worker thread of its own, and reports through [state] and [messages].
 */
object Session {
    /** NO_ROMS: nothing is wrong, but the console cannot start yet. */
    enum class State { STOPPED, STARTING, RUNNING, NO_ROMS, FAILED }

    private const val TAG = "intv"
    private lateinit var app: Context
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "intv-session") }
    private val scope = CoroutineScope(SupervisorJob() + worker.asCoroutineDispatcher())

    private val _state = MutableStateFlow(State.STOPPED)
    val state = _state.asStateFlow()

    /** Lines for the user: a pad connected, a cartridge would not load. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()
    fun say(text: String) { if (text.isNotEmpty()) _messages.tryEmit(text) }

    /** Bumped when a setting that the UI shows has changed underneath it. */
    private val _changes = MutableStateFlow(0)
    val changes = _changes.asStateFlow()
    fun changed() { _changes.value++ }

    /** The game that was opened before the console had its ROMs. */
    @Volatile private var waiting: File? = null

    @Volatile var ready = false
        private set

    fun init(context: Context) {
        app = context.applicationContext
        // adb shell setprop log.tag.intvperf VERBOSE, then start the app: a
        // line of frame, latency and sound figures every five seconds.
        if (Log.isLoggable("intvperf", Log.VERBOSE)) kotlin.concurrent.thread(name = "intv-perf", isDaemon = true) {
            while (true) {
                Thread.sleep(5000)
                if (Native.isRunning()) Log.v("intvperf", Native.report())
            }
        }
    }

    fun start() = run { startNow() }

    @WorkerThread
    private fun startNow() {
        if (Native.isRunning()) { _state.value = State.RUNNING; return }
        _state.value = State.STARTING
        val installer = RuntimeInstaller(app)
        val root = installer.install()
        check(Native.create(root.path, root.path)) { "the session could not be made" }
        installer.migrateSettings()
        ready = true
        Pads.start(app)
        go(Native::start)
    }

    /** Starts the console with what the settings say, if it has its ROMs. The
     *  cartridge that will not start gives way to CONFIG. */
    @WorkerThread
    private fun go(start: () -> Boolean) {
        if (!Native.hasSystemRoms()) {
            Native.stop()
            _state.value = State.NO_ROMS
            changed()
            return
        }
        if (!start()) {
            val error = Native.lastError()
            check(cartPath.isNotEmpty() && Native.insert("")) { error }
            say(error)
        }
        _state.value = State.RUNNING
        changed()
    }

    fun stop() = run {
        Native.stop()
        _state.value = State.STOPPED
    }

    /** Settings changed that only a new start applies. */
    fun restart() = run { restartNow() }

    @WorkerThread
    fun restartNow() {
        _state.value = State.STARTING
        go(Native::restart)
    }

    /** The ROMs have come: plays what was opened before them. */
    @WorkerThread
    fun romsCame() {
        val cart = waiting
        waiting = null
        if (cart != null) Native.setStr("cart", cart.path)
        restartNow()
    }

    /** Plays a cartridge that is where it will stay; "" goes back to CONFIG. */
    @WorkerThread
    fun insertNow(path: String) {
        if (!Native.hasSystemRoms()) {
            waiting = File(path).takeIf { path.isNotEmpty() }
            _state.value = State.NO_ROMS
            changed()
            return
        }
        if (Native.insert(path)) _state.value = State.RUNNING
        else {
            // the console is off now: CONFIG again, and why
            val error = Native.lastError()
            check(Native.insert("")) { Native.lastError() }
            _state.value = State.RUNNING
            say(error)
        }
        changed()
    }

    fun resetToConfig() = run { insertNow("") }
    /** The cartridge opened from a file, or "". */
    val cartPath: String get() = if (ready) Native.getStr("cart", "") else ""

    fun reset() = Native.reset()

    /** Anything that may block, in order with the rest. */
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "session", e)
                if (!Native.isRunning()) _state.value = State.FAILED
                say(e.message ?: e.toString())
            }
        }
    }
}
