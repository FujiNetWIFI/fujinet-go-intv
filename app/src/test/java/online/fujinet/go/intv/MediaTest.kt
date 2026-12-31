package online.fujinet.go.intv

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MediaTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun raw(fill: Int, size: Int = 4096) = ByteArray(size) { fill.toByte() }
    private fun rom(fill: Int) = raw(fill).also { byteArrayOf(0xA8.toByte(), 2, 0xFD.toByte()).copyInto(it) }
    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray = java.io.ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> for ((n, b) in files) { z.putNextEntry(ZipEntry(n)); z.write(b) } }
    }.toByteArray()
    private fun carts(vararg files: Pair<String, ByteArray>) = Media.sort(files.toList()).carts

    @Test fun aPlainFile() {
        for (name in listOf("game.rom", "Game.BIN", "game.int", "game.itv")) carts(name to raw(1)).single().let {
            assertEquals(name.lowercase(), it.name.lowercase())
            assertArrayEquals(raw(1), it.image)
        }
        assertEquals("a .rom is known without its name", "game.rom", carts("game" to rom(1)).single().name)
    }

    @Test fun aBinFindsItsMap() {
        val two = carts("a.bin" to raw(1), "b.bin" to raw(2), "B.CFG" to raw(3, 40))
        assertEquals(null, two[0].map)
        assertArrayEquals(raw(3, 40), two[1].map)
        val zipped = carts("Game (1982).zip" to zip("x/readme.txt" to raw(9, 300), "x/g.int" to raw(2), "x/other.cfg" to raw(4, 30))).single()
        assertEquals("Game (1982).int", zipped.name)
        assertArrayEquals(raw(4, 30), zipped.map)
    }

    @Test fun aZipOfManyKeepsTheirNames() =
        assertEquals(listOf("a.rom", "b.bin"), carts("all.zip" to zip("a.rom" to raw(1), "b.bin" to raw(2))).map { it.name })

    @Test fun whatIsNotOne() {
        val haul = Media.sort(listOf("letter.txt" to raw(1), "empty.bin" to ByteArray(0), "only.cfg" to raw(1, 40), "bad.zip" to raw(1)))
        assertEquals(0, haul.carts.size)
        assertFalse(haul.roms)
        assertFalse(Media.isSystemRom(raw(0, 0x2000)))
    }

    @Test fun keptOnceAndNeverOverAnother() {
        val folder = tmp.newFolder("carts")
        val a = Media.keep(folder, Media.Cart("game.bin", raw(1), raw(5, 20)))
        assertEquals("game.bin", a.name)
        assertArrayEquals(raw(5, 20), File(folder, "game.cfg").readBytes())
        assertEquals(a, Media.keep(folder, Media.Cart("game.bin", raw(1), raw(5, 20))))
        assertEquals(a, Media.keep(folder, Media.Cart("game.bin", raw(1), null)))
        assertEquals("game 2.bin", Media.keep(folder, Media.Cart("game.bin", raw(2), null)).name)
        assertEquals("game 3.bin", Media.keep(folder, Media.Cart("game.bin", raw(1), raw(6, 20))).name)
        assertArrayEquals(raw(1), a.readBytes())
    }

    @Test fun namesAreSafe() {
        assertEquals("passwd", Media.safeName("../../etc/passwd"))
        assertEquals("a_b", Media.safeName("a:b"))
        assertEquals("file", Media.safeName(".."))
    }
}
