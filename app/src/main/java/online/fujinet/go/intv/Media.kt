package online.fujinet.go.intv

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.WorkerThread
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream
import online.fujinet.go.intv.core.Native

/** Files the user picks: copied in, then used from there. */
object Media {
    private const val MAX = 16 * 1024 * 1024
    private const val MAX_FILES = 200
    private const val MIN_CART = 16
    private val EXTENSIONS = listOf("rom", "bin", "int", "itv")

    /** The console's ROMs by CRC-32, as the native side knows them (roms.c). */
    private val SYSTEM = setOf(0xcbce86f7, 0xea552a22, 0x683a4158, 0xea790a06, 0x5f9d05e5, 0x46bb1f48, 0xc2ebcd90)

    /** A game, and the .cfg that says where a .bin's parts go. */
    class Cart(val name: String, val image: ByteArray, val map: ByteArray?)
    class Haul(val roms: Boolean, val carts: List<Cart>)

    // ---- what a picked file is ----

    fun sort(files: List<Pair<String, ByteArray>>): Haul {
        var roms = false
        val carts = ArrayList<Cart>()
        val loose = files.filterNot { isZip(it.second) }
        for (group in listOf(null to loose) + files.filter { isZip(it.second) }.map { it.first to unzip(it.second) }) {
            val (zip, all) = group
            roms = roms || all.any { isSystemRom(it.second) }
            val games = all.filter { isCart(it.first, it.second) }
            val maps = all.filter { extension(it.first) == "cfg" }
            for ((name, image) in games) {
                val map = maps.firstOrNull { stem(it.first).equals(stem(name), ignoreCase = true) } ?: maps.singleOrNull()?.takeIf { games.size == 1 }
                // a zip of one game is named for it more often than what is in it
                val title = if (zip != null && games.size == 1) stem(zip) else stem(name)
                carts += Cart(safeName(title) + "." + (extension(name).takeIf { it in EXTENSIONS } ?: "rom"), image, map?.second)
            }
        }
        return Haul(roms, carts)
    }

    private fun base(name: String) = name.substringAfterLast('/').substringAfterLast('\\')
    private fun stem(name: String) = base(name).substringBeforeLast('.')
    private fun extension(name: String) = base(name).substringAfterLast('.', "").lowercase()

    fun isSystemRom(image: ByteArray) = image.size in listOf(0x800, 0x2000, 0x6000) && CRC32().apply { update(image) }.value in SYSTEM

    private fun isCart(name: String, image: ByteArray) =
        image.size >= MIN_CART && !isSystemRom(image) && (extension(name) in EXTENSIONS || hasRomHeader(image))

    /** A .rom begins with its kind, and how many parts it has, twice: plain and inverted. */
    private fun hasRomHeader(image: ByteArray): Boolean {
        val kind = image[0].toInt() and 0xFF
        val parts = image[1].toInt() and 0xFF
        return image.size >= 53 && kind in listOf(0xA8, 0x41, 0x61) && parts != 0 && parts xor (image[2].toInt() and 0xFF) == 0xFF
    }

    private fun isZip(image: ByteArray) = image.size > 4 && image[0] == 'P'.code.toByte() && image[1] == 'K'.code.toByte() && image[2].toInt() == 3

    private fun unzip(zip: ByteArray): List<Pair<String, ByteArray>> = buildList {
        ZipInputStream(zip.inputStream()).use { entries ->
            var total = 0L
            while (size < MAX_FILES) {
                val entry = entries.nextEntry ?: break
                if (entry.isDirectory) continue
                val image = entries.readAtMost(MAX) ?: continue
                total += image.size
                check(total <= 4L * MAX) { "The zip is too large" }
                add(entry.name to image)
            }
        }
    }

    private fun InputStream.readAtMost(max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buffer, 0, n)
        }
    }

    private fun read(context: Context, uri: Uri): Pair<String, ByteArray> {
        val input = context.contentResolver.openInputStream(uri) ?: error("The file could not be read")
        return name(context, uri) to (input.use { it.readAtMost(MAX) } ?: error("The file is too large"))
    }

    // ---- taking it in ----

    enum class For { ANY, ROMS, SD }

    private fun cartFolder(context: Context) = File(context.filesDir, "intv/carts").apply { mkdirs() }

    /** Games opened before, newest first. */
    fun carts(context: Context): List<File> =
        cartFolder(context).listFiles()?.filter { it.isFile && extension(it.name) in EXTENSIONS }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun remove(cart: File) { cart.delete(); mapOf(cart).delete() }
    private fun mapOf(cart: File) = File(cart.parentFile, cart.nameWithoutExtension + ".cfg")

    @WorkerThread
    fun open(context: Context, uris: List<Uri>, want: For = For.ANY) = take(context, uris.map { read(context, it) }, want)

    @WorkerThread
    fun openFile(context: Context, file: File) = take(context, listOf(file.name to file.readBytes()), For.ANY)

    @WorkerThread
    fun take(context: Context, files: List<Pair<String, ByteArray>>, want: For, saved: () -> Unit = {}) {
        val haul = sort(files)
        val carts = if (want == For.ROMS) emptyList() else haul.carts
        val roms = haul.roms && want != For.SD
        if (!roms && carts.isEmpty()) error(when (want) {
            For.ROMS -> "None of the Intellivision's ROMs is in ${files.firstOrNull()?.first ?: "it"}"
            For.SD -> "Not an Intellivision game: ${EXTENSIONS.joinToString(" ") { ".$it" }} or a .zip"
            For.ANY -> "Neither an Intellivision game nor one of the console's ROMs"
        })
        val came = roms && importRoms(context, files)
        val kept = if (want == For.SD) { toSd(context, carts); emptyList() } else carts.map { keep(cartFolder(context), it) }
        saved()
        when {
            kept.size == 1 -> play(kept[0])
            kept.isNotEmpty() -> { Session.say("${kept.size} games are under Cartridges"); if (came) Session.romsCame() }
            came -> Session.romsCame()
        }
        Session.changed()
    }

    /** True when there is something new for the console to start with. */
    private fun importRoms(context: Context, files: List<Pair<String, ByteArray>>): Boolean = inFolder(context, files) { folder ->
        val said = Native.romImport(folder.path)
        val missing = (0 until Native.romCount()).filter { !Native.romAvailable(it) && it < 2 }.map(Native::romTitle)
        Session.say(said.drop(1) + if (missing.isEmpty()) "" else "\nStill needed: ${missing.joinToString()}")
        said.startsWith("+") && missing.isEmpty()
    }

    /** Copies them to FujiNet's SD card, each with its map. */
    private fun toSd(context: Context, carts: List<Cart>) {
        for (cart in carts) inFolder(context, listOf(cart.name to cart.image) + listOfNotNull(cart.map?.let { stem(cart.name) + ".cfg" to it })) { folder ->
            val said = Native.importToSd(File(folder, cart.name).path)
            check(said.startsWith("+")) { said.drop(1) }
        }
        Session.say(if (carts.size == 1) "${carts[0].name} is on the SD host: boot it from CONFIG" else "${carts.size} games are on the SD host, for CONFIG to boot")
    }

    private inline fun <T> inFolder(context: Context, files: List<Pair<String, ByteArray>>, use: (File) -> T): T {
        val folder = File(context.cacheDir, "taken").apply { deleteRecursively(); mkdirs() }
        try {
            for ((name, image) in files) File(folder, safeName(name)).writeBytes(image)
            return use(folder)
        } finally { folder.deleteRecursively() }
    }

    /** Where files may be put from outside, for a device without a file picker. */
    fun dropFolder(context: Context): File? = context.getExternalFilesDir(null)

    /** Takes in what is in the drop folder, and empties it of that. */
    @WorkerThread
    fun importLeft(context: Context, want: For): Boolean {
        val files = dropFolder(context)?.listFiles()?.filter { it.isFile && it.length() in 1..MAX }.orEmpty()
        val read = files.map { it to (it.name to it.readBytes()) }
        val useful = read.filter { (_, f) ->
            extension(f.first) == "cfg" || sort(listOf(f)).let { (want != For.SD && it.roms) || (want != For.ROMS && it.carts.isNotEmpty()) }
        }
        if (useful.all { extension(it.second.first) == "cfg" }) return false
        take(context, useful.map { it.second }, want) { useful.forEach { it.first.delete() } }     // the app has its own copy now
        return true
    }

    @WorkerThread
    fun play(cart: File) {
        cart.setLastModified(System.currentTimeMillis())
        Session.insertNow(cart.path)
    }

    /** Keeps it under its name, or "name 2" when that is another game. */
    fun keep(folder: File, cart: Cart): File {
        val stem = stem(cart.name)
        val ext = extension(cart.name)
        fun same(file: File, bytes: ByteArray?) = if (bytes == null) !file.exists() else file.length() == bytes.size.toLong() && file.readBytes().contentEquals(bytes)
        var file = File(folder, cart.name)
        var n = 2
        while (file.exists() && !(same(file, cart.image) && (cart.map == null || !mapOf(file).exists() || same(mapOf(file), cart.map))))
            file = File(folder, "$stem ${n++}.$ext")
        if (!file.exists()) file.writeBytes(cart.image)
        cart.map?.let { mapOf(file).writeBytes(it) }
        return file
    }

    // The provider names the file: keep only what a name may hold.
    private fun name(context: Context, uri: Uri): String {
        val given = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "file"
        return safeName(given)
    }

    fun safeName(given: String): String =
        given.substringAfterLast('/').replace(Regex("""[\\:*?"<>|\u0000-\u001f]"""), "_").trimStart('.').ifBlank { "file" }.takeLast(120)
}
