package online.fujinet.go.intv.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import online.fujinet.go.intv.Media
import online.fujinet.go.intv.Session
import online.fujinet.go.intv.core.Native

/** What there is of the console's ROMs. The first page of a new install. */
@Composable
fun RomsPage(ui: Ui) = Page(ui, "ROMs", help = "roms") {
    val changes by Session.changes.collectAsState()
    val state by Session.state.collectAsState()
    val context = LocalContext.current
    if (state == Session.State.NO_ROMS) Text(
        "Mattel's ROMs are not part of this app. Import your own to start: the Executive ROM (8K) and the Graphics ROM (2K). " +
            "The ECS's (24K) is only for ECS programs.",
        Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    Item("Import ROMs…", "One file or many, any names, or a .zip. Each is known by what is in it", Icons.Default.FileOpen, first = true) { ui.closeAll(); ui.importRoms() }
    if (ui.tv) Text("With no file picker, copy the files to ${Media.dropFolder(context)?.path} first, then choose Import ROMs. See Help: On a TV.",
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = Dim)
    Heading("On this device")
    for (i in 0 until Native.romCount()) {
        val there = remember(changes) { Native.romAvailable(i) }
        Item(Native.romTitle(i), if (there) "Imported" else if (i < 2) "Needed" else "Not imported: only ECS programs need it", enabled = false,
            end = { if (there) Icon(Icons.Default.CheckCircle, null, tint = Accent) })
    }
}
