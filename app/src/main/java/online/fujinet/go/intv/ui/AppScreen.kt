package online.fujinet.go.intv.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import online.fujinet.go.intv.MainActivity
import online.fujinet.go.intv.Prefs
import online.fujinet.go.intv.Session
import online.fujinet.go.intv.Touch
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

/** What the running machine tells the screen, looked at a few times a second. */
private data class Status(
    val line: String = "Starting…",
    val linked: Boolean = false,
    val pads: Int = 0,
    val crc: Int = 0,
    val ecs: Boolean = false,
    val cards: Int = 0,
)

private fun look(c: Controls): Status {
    c.look()
    val (line, on) = when {
        !c.running -> when (Session.state.value) {
            Session.State.STARTING -> "Starting…"
            Session.State.NO_ROMS -> "Needs its ROMs"
            else -> "Stopped"
        } to false
        c.game -> Native.gameName().substringBeforeLast('.').ifEmpty { "A game from FujiNet" } to (c.link == 1)
        c.link == 1 -> "FujiNet connected" to true
        else -> "FujiNet is not connected" to false
    }
    return Status(line, on, Native.padCount(), c.crc, c.ecs, c.cards)
}

@Composable
fun AppScreen(ui: Ui) = AppTheme {
    val state by Session.state.collectAsState()
    val changes by Session.changes.collectAsState()
    var status by remember { mutableStateOf(Status()) }
    var message by remember { mutableStateOf("") }
    val activity = LocalContext.current as MainActivity

    LaunchedEffect(Unit) {
        var pads = 0
        val controls = Controls()
        while (true) {
            if (Session.ready) {
                val now = look(controls)
                if (now.pads != pads) {
                    pads = now.pads
                    Session.say(Native.padEvent())
                }
                status = now
                if (Native.fujinetEnded()) {
                    Session.say("FujiNet restarted itself")
                    Session.run { Native.fujinetRestart() }
                }
                val asked = Native.takeSysaction()
                if (asked and Machine.RESET_CONFIG != 0) Session.resetToConfig() else if (asked and Machine.RESET_GAME != 0) Session.reset()
            }
            delay(200)
        }
    }
    LaunchedEffect(Unit) { Session.messages.collect { message = it } }
    LaunchedEffect(state) { if (state == Session.State.NO_ROMS) ui.open(Screen.ROMS) else if (ui.screen == Screen.ROMS) ui.closeAll() }
    LaunchedEffect(message) { if (message.isNotEmpty()) { delay(4000); message = "" } }
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(changes, orientation) { activity.systemBars() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxSize().then(if (ui.tv) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))) {
            val portrait = maxHeight >= maxWidth
            val bars = !ui.tv && portrait
            Column(Modifier.fillMaxSize()) {
                if (bars) Toolbar(ui, status)
                Game(ui, status, changes, Modifier.weight(1f).fillMaxWidth())
            }
            if (!bars && ui.touch) IconButton({ ui.open(Screen.MENU) }, Modifier.align(Alignment.TopEnd)) {
                Icon(Icons.Default.Menu, "Menu", tint = Color(0xCCFFFFFF))
            }
        }
        if (state == Session.State.FAILED) Text("The Intellivision could not start. ${Native.lastError()}",
            Modifier.align(Alignment.Center).padding(24.dp), color = Color.White)
        if (state == Session.State.NO_ROMS && ui.gaming) Text("The console needs its ROMs: Menu, ROMs.", Modifier.align(Alignment.Center).padding(24.dp), color = Color.White)
        Screens(ui)
        if (message.isNotEmpty()) Text(
            message,
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 60.dp, vertical = 52.dp)
                .background(Color(0xE6242428), RoundedCornerShape(12.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
            color = Color.White,
        )
    }
}

@Composable
private fun Toolbar(ui: Ui, status: Status) {
    @Composable fun Button(icon: ImageVector, name: String, on: Boolean = false, click: () -> Unit) =
        IconButton(click, Modifier.size(44.dp)) { Icon(icon, name, tint = if (on) Accent else Color(0xFFD6D6DC)) }
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(Icons.Default.Menu, "Menu") { ui.open(Screen.MENU) }
        Box(Modifier.padding(horizontal = 6.dp).size(9.dp).background(if (status.linked) Accent else Color.Gray, CircleShape))
        Text(status.line, Modifier.weight(1f), color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.End) {
            if (ui.touch) Button(Icons.Default.Gamepad, "Touch controls", Session.ready && Prefs.controls.on) { Prefs.controls.on = !Prefs.controls.on }
            Button(Icons.Default.FolderOpen, "Cartridges") { ui.open(Screen.CARTRIDGES) }
            Button(Icons.Default.Public, "FujiNet configuration") {
                if (Native.webUiUrl().isEmpty()) Session.say("FujiNet is not running here") else ui.open(Screen.WEB)
            }
            Button(Icons.Default.RestartAlt, "Reset to CONFIG") { Session.resetToConfig() }
        }
    }
}

/** The picture and the touch controls, in one coordinate system. */
@Composable
private fun Game(ui: Ui, status: Status, changes: Int, modifier: Modifier) = BoxWithConstraints(modifier) {
    val density = LocalDensity.current
    val dp = density.density
    val w = constraints.maxWidth.toFloat()
    val h = constraints.maxHeight.toFloat()
    val roomy = Layout.roomy(w, h, dp)
    val options = remember(status.crc, status.ecs, status.cards, changes, Session.ready) {
        if (!Session.ready) LayoutOptions(controls = ui.touch) else Touch.of(status.crc).let { t ->
            LayoutOptions(
                controls = ui.touch && Prefs.controls.on,
                hand = t.hand,
                swapSides = t.swap,
                card = Prefs.showCards.on && Native.cardImage(0) >= 0,
                ecs = status.ecs,
                keyboard = Prefs.keyboard.on,
            )
        }
    }
    val over = ui.screen
    val scene = remember(w, h, options, over == Screen.REMOTE, over == Screen.KEYBOARD) {
        when (over) {
            Screen.REMOTE -> Scene(Box(0f, 0f, w * (1 - REMOTE_CONTROLS), h))
            Screen.KEYBOARD -> Scene(Layout.withKeyboard(w, h, dp).picture)
            else -> Layout.compute(w, h, dp, options)
        }
    }
    val p = scene.picture
    // A SurfaceView: its own layer, straight to the display.
    AndroidView(
        { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) = Native.setSurface(holder.surface)
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Native.setSurfaceSize(width, height)
                    override fun surfaceDestroyed(holder: SurfaceHolder) = Native.setSurface(null)
                })
            }
        },
        Modifier.offset { IntOffset(p.x.toInt(), p.y.toInt()) }
            .size(with(density) { p.w.toDp() }, with(density) { p.h.toDp() }),
    )
    if (ui.touch) AndroidView(
        { context ->
            ControlsView(context)
        },
        Modifier.fillMaxSize(),
        update = {
            it.scene = scene
            it.onHand = { Touch.keep(status.crc, Touch.of(status.crc).copy(hand = Layout.next(options, roomy))) }
            it.onKeyboard = { Prefs.keyboard.toggle() }
            if (Session.ready) {
                it.haptics = Prefs.haptics.on
                it.showCards = Prefs.showCards.on
                it.showBindings = Prefs.showBindings.on
            }
        },
    )
}
