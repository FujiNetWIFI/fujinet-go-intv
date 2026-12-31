package online.fujinet.go.intv.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import online.fujinet.go.intv.BuildConfig
import online.fujinet.go.intv.MainActivity
import online.fujinet.go.intv.Media
import online.fujinet.go.intv.Prefs
import online.fujinet.go.intv.Session
import online.fujinet.go.intv.Touch
import online.fujinet.go.intv.core.Controls
import online.fujinet.go.intv.core.Machine
import online.fujinet.go.intv.core.Native

@Composable
fun Screens(ui: Ui) {
    val activity = LocalContext.current as MainActivity
    BackHandler { if (ui.gaming) ui.open(Screen.MENU) else ui.close() }
    LaunchedEffect(ui.gaming) { if (ui.gaming) activity.focusGame() }
    when (ui.screen) {
        Screen.MENU -> MenuPage(ui)
        Screen.CARTRIDGES -> CartridgesPage(ui)
        Screen.SETTINGS -> SettingsPage(ui)
        Screen.MAPPING -> MappingPage(ui)
        Screen.ROMS -> RomsPage(ui)
        Screen.CARDS -> CardsPage(ui)
        Screen.KEYBOARD -> RemoteKeyboard(ui)
        Screen.REMOTE -> RemoteControls(ui)
        Screen.WEB -> WebPage(ui)
        Screen.LOG -> LogPage(ui)
        Screen.HELP -> HelpPage(ui)
        Screen.ABOUT -> AboutPage(ui)
        null -> Unit
    }
}

@Composable
private fun MenuPage(ui: Ui) = Page(ui, "FujiNet Go Intv", help = "the-screen") {
    val changes by Session.changes.collectAsState()
    val external = Native.fujinetExternal()

    Item("Cartridges", "Open one of your own, or one you opened before", Icons.Default.FolderOpen, first = true) { ui.open(Screen.CARTRIDGES) }
    if (remember(changes) { Session.cartPath }.isNotEmpty())
        Item("Eject cartridge", "Back to CONFIG", Icons.Default.Eject) { Session.resetToConfig(); ui.closeAll() }
    Item("Import cartridge to SD", "Copy it to FujiNet's SD folder, for CONFIG to boot", Icons.Default.SdCard) { ui.closeAll(); ui.importToSd() }
    Item("Reset to CONFIG", "The way out of a game", Icons.Default.RestartAlt) { Session.resetToConfig(); ui.closeAll() }
    Item("Reset the game", "The console's RESET button: starts it over", Icons.Default.RestartAlt) { Session.reset(); ui.closeAll() }

    Heading("Controls")
    Item("Controllers and keys", "Gamepads, players, key mapping", Icons.Default.Gamepad) { ui.open(Screen.MAPPING) }
    if (ui.touch) {
        Item("Touch controls", checked = remember(changes) { Prefs.controls.on }) { Prefs.controls.toggle() }
        val crc = remember { Controls().look().crc }
        val touch = remember(changes) { Touch.of(crc) }
        val ecs = remember(changes) { Controls().look().ecs }
        val hands = listOf(0, 1) + if (ecs) listOf(2, 3) else emptyList()
        Choice("Controller on the screen", listOf("As many as fit") + hands.map { Machine.PLAYERS[it] }, hands.indexOf(touch.hand) + 1, "Kept for each game") {
            Touch.keep(crc, touch.copy(hand = if (it == 0) Touch.BOTH else hands[it - 1]))
        }
        Choice("The disc is under", listOf("The left thumb", "The right thumb"), if (touch.swap) 1 else 0, "Kept for each game") { Touch.keep(crc, touch.copy(swap = it == 1)) }
        if (ecs) Item("ECS keyboard", "On the screen, under the picture", checked = remember(changes) { Prefs.keyboard.on }) { Prefs.keyboard.toggle() }
    } else {
        Item("Keypad", "The controller's keys and buttons, for the arrows and OK", Icons.Default.Dialpad) { ui.closeAll(); ui.open(Screen.REMOTE) }
        if (remember(changes) { Controls().look().ecs }) Item("ECS keyboard", "For the arrows and OK", Icons.Default.Keyboard) { ui.closeAll(); ui.open(Screen.KEYBOARD) }
    }
    if (remember(changes) { Controls().look().game }) Item("Overlay card", remember(changes) { cardNow() }, Icons.Default.Style) { ui.open(Screen.CARDS) }

    Heading("FujiNet")
    Item("Configuration", if (external) "It is external: use its own web page" else "FujiNet's web page: hosts and files", Icons.Default.Public,
        enabled = !external && Native.fujinetRunning()) { ui.open(Screen.WEB) }
    Item("Restart FujiNet", "The console stays on", Icons.Default.RestartAlt, enabled = !external) {
        Session.run { Native.fujinetRestart() }
        ui.closeAll()
    }
    Item("Console log", icon = Icons.AutoMirrored.Filled.Article, enabled = !external) { ui.open(Screen.LOG) }

    Heading("App")
    Item("Settings", icon = Icons.Default.Settings) { ui.open(Screen.SETTINGS) }
    Item("Help", icon = Icons.AutoMirrored.Filled.HelpOutline) { ui.open(Screen.HELP) }
    Item("About", icon = Icons.Default.Info) { ui.open(Screen.ABOUT) }
    Item("Shut down", "Stops the console and FujiNet", Icons.Default.PowerSettingsNew) { ui.shutdown() }
}

@Composable
private fun CardsPage(ui: Ui) = Page(ui, "Overlay card", help = "overlay-cards", scroll = false) {
    val list = rememberLazyListState()
    val chosen = remember { Native.cardChoice() }
    val auto = remember { Native.cardAuto() }
    fun choose(card: Int) { Native.cardChoose(card); Session.changed(); ui.close() }
    LazyColumn(Modifier.fillMaxSize(), list) {
        item { Item("Automatic", if (auto >= 0) Native.cardTitle(auto) else "This game was not recognized", first = true, end = { Chosen(chosen == Machine.CARD_AUTO) }) { choose(Machine.CARD_AUTO) } }
        item { Item("None", "The plain keypad", end = { Chosen(chosen == Machine.CARD_NONE) }) { choose(Machine.CARD_NONE) } }
        items(Native.cardCount()) { i -> Item(Native.cardTitle(i), end = { Chosen(chosen == i) }) { choose(i) } }
    }
}

@Composable
private fun Chosen(yes: Boolean) { if (yes) Icon(Icons.Default.CheckCircle, "Chosen", tint = Accent) }

private fun cardNow(): String = when (val choice = Native.cardChoice()) {
    Machine.CARD_AUTO -> Native.cardAuto().let { if (it >= 0) "Automatic: ${Native.cardTitle(it)}" else "None: this game was not recognized" }
    Machine.CARD_NONE -> "None"
    else -> Native.cardTitle(choice)
}

@Composable
private fun CartridgesPage(ui: Ui) = Page(ui, "Cartridges", help = "cartridges") {
    var version by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val carts = remember(version) { Media.carts(context) }
    Item("Open a file…", ".rom, .bin, .int, .itv or a .zip; a .bin with its .cfg", Icons.Default.FolderOpen, first = true) {
        ui.closeAll(); ui.openCartridge()
    }
    Heading("Opened before")
    if (carts.isEmpty()) Text("None yet.", Modifier.padding(horizontal = 14.dp), color = Dim)
    val current = Session.cartPath
    for (cart in carts) Item(cart.nameWithoutExtension, if (cart.path == current) "Playing" else "", end = {
        if (cart.path != current) IconButton({ Media.remove(cart); version++ }) { Icon(Icons.Default.Delete, "Remove ${cart.name}", tint = Dim) }
    }) { Session.run { Media.play(cart) }; ui.closeAll() }
}

@Composable
private fun SettingsPage(ui: Ui) = Page(ui, "Settings", help = "settings") {
    val changes by Session.changes.collectAsState()
    val activity = LocalContext.current as MainActivity
    fun number(key: String, def: Int) = Native.getInt(key, def)
    fun apply(key: String, value: Int) { Native.setInt(key, value); Session.restart() }
    Heading("Console")
    Item("ROMs", remember(changes) { if (Native.hasSystemRoms()) if (Native.hasEcsRom()) "Imported, the ECS's too" else "Imported, but not the ECS's" else "Needed" }, first = true) { ui.open(Screen.ROMS) }
    Choice("Television", listOf("NTSC, 60 Hz", "PAL, 50 Hz"), remember(changes) { number("video_standard", 0) }, "Restarts the console") { apply("video_standard", it) }
    Choice("ECS", Machine.FITTED, remember(changes) { number("ecs", 0) }, "The Entertainment Computer System. Automatic fits it for the games that ask") {
        if (it == Machine.ON && !Native.hasEcsRom()) Session.say("The ECS needs its ROM: Settings, ROMs") else apply("ecs", it)
    }
    Choice("Intellivoice", Machine.FITTED, remember(changes) { number("ivoice", 0) }, "Automatic fits it for the games that ask") { apply("ivoice", it) }

    Heading("Picture")
    val smooth = remember(changes) { number("smooth", 0) != 0 }
    Item("Smooth scaling", "Blends the pixels when the picture is stretched", checked = smooth) { Native.setSmooth(!smooth); Session.changed() }
    if (!ui.tv) Item("Full screen", "Hides the status and navigation bars", checked = Prefs.fullscreen.on) {
        Prefs.fullscreen.on = !Prefs.fullscreen.on
        activity.systemBars()
    }

    Heading("Sound")
    var volume by remember { mutableFloatStateOf(number("volume", 100).toFloat()) }
    Item("Volume", "${volume.toInt()}%", end = {
        Slider(volume, { volume = it; Native.setVolume(it.toInt()) }, Modifier.weightless(), valueRange = 0f..100f)
    })
    Item("Sound behind other apps", "The console runs on there either way", checked = Prefs.soundBehind.on) { Prefs.soundBehind.on = !Prefs.soundBehind.on }

    Heading("Controllers")
    Item("Overlay cards", "Over the keypad, for a game that is recognized", checked = remember(changes) { Prefs.showCards.on }) { Prefs.showCards.toggle() }
    if (ui.touch) {
        Item("Vibrate", checked = Prefs.haptics.on) { Prefs.haptics.on = !Prefs.haptics.on }
    }

    Heading("FujiNet")
    val external = remember(changes) { number("fujinet_external", 0) != 0 }
    var ask by remember { mutableStateOf(false) }
    Item("External FujiNet", if (external) Native.getStr("fujinet_external_addr", "").ifEmpty { "127.0.0.1:65503" }
        else "Use another FujiNet's bus-over-IP listener instead", checked = external) {
        if (external) apply("fujinet_external", 0) else ask = true
    }
    if (ask) {
        var text by remember { mutableStateOf(Native.getStr("fujinet_external_addr", "")) }
        val valid = Native.validHostPort(text.trim())
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text("External FujiNet") },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true, isError = !valid, label = { Text("Address:port") },
                    placeholder = { Text("192.168.1.20:65503") },
                    supportingText = { if (!valid) Text("Not an address:port") })
            },
            confirmButton = {
                TextButton({
                    ask = false
                    Native.setStr("fujinet_external_addr", text.trim())
                    apply("fujinet_external", 1)
                }, enabled = valid) { Text("Use it") }
            },
            dismissButton = { TextButton({ ask = false }) { Text("Cancel") } },
        )
    }
}

private fun Modifier.weightless() = this.padding(start = 12.dp).fillMaxWidth(0.6f)

@Composable
private fun MappingPage(ui: Ui) = Page(ui, "Controllers and keys", help = "controllers-and-keys") {
    val changes by Session.changes.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(if (ui.capturing) 40 else 500); ui.pollCapture(); version++ } }

    Heading("Gamepads")
    val enabled = remember(changes) { Native.getInt("enable_gamepad", 1) != 0 }
    Item("Use gamepads", "Restarts the console", checked = enabled, first = true) {
        Native.setInt("enable_gamepad", if (enabled) 0 else 1)
        Session.restart()
    }
    val pads = remember(version) { Native.padCount() }
    if (pads == 0) Text("None connected. A USB or Bluetooth gamepad is picked up as it appears.", Modifier.padding(horizontal = 14.dp), color = Dim)
    for (i in 0 until pads) Choice(remember(version) { Native.padName(i) }, listOf("Automatic") + Machine.PLAYERS,
        remember(version) { Native.padAssignment(i) } + 1,
        remember(version) { Native.padSide(i) }.let { if (it >= 0) Machine.PLAYERS[it] else "Plays nothing" }) {
        Native.padAssign(i, it - 1); version++
    }
    Heading("Keyboard")
    Item("Type on the ECS", "While there is an ECS, a keyboard types on its keys and works no controller. F10 changes it", checked = remember(changes) { Prefs.typeOnEcs.on }) { Prefs.typeOnEcs.toggle() }

    Heading("Map")
    Text(ui.mapNote.ifEmpty { "Pick a control, then press the key or gamepad button it should have." },
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = if (ui.capturing) Accent else Dim)
    if (ui.touch) Item("Show bindings on the controls", checked = Prefs.showBindings.on) { Prefs.showBindings.on = !Prefs.showBindings.on }
    var sure by remember { mutableStateOf(false) }
    Item("Defaults", "Every key and button as it was, and gamepads pick their players") { sure = true }
    if (sure) AlertDialog(
        onDismissRequest = { sure = false },
        title = { Text("Reset the controls?") },
        text = { Text("Every key and gamepad button goes back to its default, and every gamepad picks its player by itself.") },
        confirmButton = {
            TextButton({
                sure = false
                Native.bindingsReset()
                for (i in 0 until Native.padCount()) Native.padAssign(i, -1)
                ui.mapNote = "Every control is back to its default."
                version++
            }) { Text("Reset") }
        },
        dismissButton = { TextButton({ sure = false }) { Text("Cancel") } },
    )
    val ecs = remember(changes) { Controls().look().ecs }
    for (target in listOf(Machine.RESET_GAME_TARGET, Machine.RESET_CONFIG_TARGET) + (0 until Machine.keyTarget(if (ecs) 4 else 2, 0))) {
        val key = remember(version, target) { Native.bindingKey(target) }
        val button = remember(version, target) { Native.bindingButton(target) }
        val what = listOfNotNull(if (key != 0) Native.keysymName(key) else null, if (button >= 0) Native.padButtonName(button) else null)
        Item(Native.targetName(target).orEmpty(), if (ui.target == target) "Press a key or a button…" else what.joinToString(" · ").ifEmpty { "Nothing" },
            end = {
                if (what.isNotEmpty() && ui.target != target) IconButton({ Native.bindingClear(target); version++ }) {
                    Icon(Icons.Default.Delete, "Clear ${Native.targetName(target)}", tint = Dim)
                }
            }) { ui.stopMapping(); ui.capture(target) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPage(ui: Ui) = Page(ui, "FujiNet", help = "fujinet", wide = true, scroll = false) {
    AndroidView({ context ->
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            // FujiNet's own pages stay here; a link out goes to the browser.
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (request.url.host == "127.0.0.1") return false
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                    return true
                }
                // for the arrows of a remote; the view cannot have it before it is on the screen
                override fun onPageFinished(view: WebView, url: String) { view.requestFocus() }
            }
            // The page edits a host with prompt(), which is refused without one.
            webChromeClient = WebChromeClient()
            loadUrl(Native.webUiUrl())
        }
    }, Modifier.fillMaxSize(), onRelease = { it.destroy() })
}

@Composable
private fun LogPage(ui: Ui) = Page(ui, "FujiNet console log", help = "the-console-log", wide = true, scroll = false) {
    val context = LocalContext.current
    val lines by produceState(emptyList<String>()) {
        while (true) { value = withContext(Dispatchers.IO) { Native.fujinetLog().lines() }; delay(1000) }
    }
    val list = rememberLazyListState()
    val atEnd = !list.canScrollForward
    LaunchedEffect(lines.size) { if (atEnd && lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        TextButton({
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("FujiNet log", lines.takeLast(2000).joinToString("\n")))
        }) { Text("Copy") }
    }
    LazyColumn(Modifier.fillMaxSize().background(Color.Black).arrowsScroll(list, first = true).padding(6.dp), list) {
        items(lines) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFFC8C4BC)) }
    }
}

@Composable
private fun AboutPage(ui: Ui) = Page(ui, "About") {
    val context = LocalContext.current
    fun browse(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    Text("FujiNet Go Intv ${BuildConfig.VERSION_NAME}\n\nA Mattel Intellivision with a built-in FujiNet. The console comes from jzIntv, by Joseph Zbiciak.\n\n" +
        "Core ${BuildConfig.CORE_VERSION} · FujiNet ${BuildConfig.FUJINET_COMMIT}\n\n" +
        "Copyright © 2026 Thomas Cherryhomes — GPL-3.0-or-later", Modifier.padding(14.dp))
    Item("fujinet.online", first = true) { browse("https://fujinet.online/") }
    Item("Source code") { browse("https://github.com/FujiNetWIFI/fujinet-go-intv") }
    Item("Licences and credits") { ui.open(Screen.HELP, "about-and-licences") }
}
