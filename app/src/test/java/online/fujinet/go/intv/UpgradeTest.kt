package online.fujinet.go.intv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What version 1 left behind. */
class UpgradeTest {
    @Test fun settingsGoOver() {
        val old = mapOf("ecs" to 2, "ivoice" to 1, "video_standard" to 1, "haptics" to false, "interfaceHaptics" to true,
            "cart_path" to "/there/game.rom", "cart_name" to "game.rom")
        assertEquals(mapOf("ecs" to 2, "ivoice" to 1, "video_standard" to 1, "touch_haptics" to 0, "cart" to "/there/game.rom"),
            RuntimeInstaller.migrated(old) { it.startsWith("/there") })
    }

    @Test fun whatIsWrongOrMissingStaysOut() {
        assertEquals(emptyMap<String, Any>(), RuntimeInstaller.migrated(emptyMap<String, Any>()) { true })
        assertEquals(emptyMap<String, Any>(), RuntimeInstaller.migrated(mapOf("ecs" to 7, "ivoice" to "x", "cart_path" to "/gone")) { false })
    }

    @Test fun aGoodConfigIsLeftAlone() = assertNull(RuntimeInstaller.repaired("[General]\nx=1\n\n[BOIP]\nenabled=1\n"))

    @Test fun aCutConfigGetsItsLinkBackAndKeepsItsHosts() {
        val fixed = RuntimeInstaller.repaired("[General]\n\n[Host1]\ntype=TNFS\nname=my.host\n")!!
        assertTrue("name=my.host" in fixed)
        assertTrue(fixed.endsWith("\n\n[BOIP]\nenabled=1\nhost=127.0.0.1\nport=65503\n"))
        assertNull(RuntimeInstaller.repaired(fixed))
    }

    @Test fun anEmptyConfigGoes() { for (s in listOf("", "\u0000\u0000", "\n")) assertEquals("", RuntimeInstaller.repaired(s)) }
}
