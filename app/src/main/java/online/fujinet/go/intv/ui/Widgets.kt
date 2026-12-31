package online.fujinet.go.intv.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Accent = Color(0xFF7BC653)
val Dim = Color(0xFFA8A6A0)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Accent, onPrimary = Color(0xFF0E1F07), secondary = Accent, onSecondary = Color(0xFF0E1F07),
        secondaryContainer = Color(0xFF1E4912), onSecondaryContainer = Color(0xFFD6F2C6),
        background = Color.Black, surface = Color(0xFF161618), onSurface = Color(0xFFE6E6EA),
        surfaceVariant = Color(0xFF2A2A2D), onSurfaceVariant = Dim, surfaceContainerHigh = Color(0xFF1F1F21),
        surfaceContainerHighest = Color(0xFF2E2E32), outline = Color(0xFF6A6A72),
    ),
    content = content,
)

/** Text longer than the screen: a remote's arrows scroll it, and leave it at its ends. */
@Composable
fun Modifier.arrowsScroll(list: LazyListState, first: Boolean = false): Modifier {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    if (first) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    return focusRequester(focus).onFocusChanged { focused = it.isFocused }
        .border(BorderStroke(2.dp, if (focused) Accent else Color.Transparent), RoundedCornerShape(10.dp))
        .onKeyEvent {
            val way = when (it.key) { Key.DirectionDown -> 1; Key.DirectionUp -> -1; else -> 0 }
            if (way == 0 || !(if (way > 0) list.canScrollForward else list.canScrollBackward)) return@onKeyEvent false
            if (it.type == KeyEventType.KeyDown) scope.launch { list.animateScrollBy(way * list.layoutInfo.viewportSize.height * 0.5f) }
            true
        }
        .focusable()
}

/** One line of a menu or a settings page. */
@Composable
fun Item(
    title: String,
    note: String = "",
    icon: ImageVector? = null,
    enabled: Boolean = true,
    checked: Boolean? = null,
    first: Boolean = false,
    end: @Composable (() -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    if (first) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Color(0xFF1C3314) else Color.Transparent)
            .border(BorderStroke(2.dp, if (focused) Accent else Color.Transparent), shape)
            .then(
                if (checked != null) Modifier.toggleable(checked, enabled = enabled, role = Role.Switch) { onClick() }
                else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val alpha = if (enabled) 1f else 0.4f
        if (icon != null) {
            Icon(icon, null, Modifier.size(24.dp), tint = Accent.copy(alpha = alpha))
            Spacer(Modifier.size(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha), style = MaterialTheme.typography.bodyLarge)
            if (note.isNotEmpty()) Text(note, color = Dim.copy(alpha = alpha), style = MaterialTheme.typography.bodySmall)
        }
        if (checked != null) Switch(checked, null, Modifier.padding(start = 12.dp), enabled = enabled)
        end?.invoke()
    }
}

@Composable
fun Heading(text: String) = Text(
    text, Modifier.padding(start = 14.dp, top = 18.dp, bottom = 4.dp),
    color = Accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
)

/** A setting with a few named values: a line that opens the list of them. */
@Composable
fun Choice(title: String, options: List<String>, selected: Int, note: String = "", enabled: Boolean = true, first: Boolean = false, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Item(title, note, enabled = enabled, first = first, end = {
        Text(options.getOrElse(selected) { "" }, Modifier.padding(start = 12.dp), color = Accent)
    }) { open = true }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, name ->
                    Item(name, first = i == selected, end = { RadioButton(i == selected, null) }) { open = false; onPick(i) }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("Cancel") } },
    )
}

/** A page over the game, at the side of a wide screen and all of a narrow one. */
@Composable
fun Page(ui: Ui, title: String, help: String = "", wide: Boolean = false, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { ui.closeAll() } },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Surface(
            Modifier.fillMaxHeight().widthIn(max = if (wide) 900.dp else 460.dp).fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures { } },
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ ui.close() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    Text(title, Modifier.weight(1f).padding(horizontal = 6.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    if (help.isNotEmpty()) IconButton({ ui.open(Screen.HELP, help) }) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help for this page")
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(bottom = 12.dp),
                    content = content,
                )
            }
        }
    }
}
