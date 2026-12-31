package online.fujinet.go.intv

import online.fujinet.go.intv.ui.Box
import online.fujinet.go.intv.ui.Cap
import online.fujinet.go.intv.ui.KeyCaps
import online.fujinet.go.intv.ui.KeyHands
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyHandsTest {
    private val caps = KeyCaps(listOf(Cap("A", "", Box(0f, 0f, 2f, 2f), 1, 0), Cap("B", "", Box(2.3f, 0f, 2f, 2f), 2, 0),
        Cap("SHIFT", "", Box(0f, 2.3f, 2f, 2f), 9, Cap.LATCH), Cap("SHIFT", "", Box(6f, 2.3f, 2f, 2f), 9, Cap.LATCH)))
    private val said = ArrayList<String>()
    private val later = ArrayList<() -> Unit>()
    private val hands = KeyHands(caps, { key, down -> said += (if (down) "+" else "-") + key }) { _, then -> later += then }
    private fun tap(cap: Int, at: Long) { hands.down(cap, at); hands.up(cap, at + 100) }
    private fun check(vararg want: String) = assertEquals(want.toList(), said)

    @Test fun aTappedShiftWaitsForOneKey() { tap(2, 0); tap(0, 200); tap(1, 400); check("+9", "+1", "-1", "-9", "+2", "-2") }
    @Test fun aSecondTapLetsShiftGo() { tap(2, 0); tap(3, 200); check("+9", "-9") }
    @Test fun aHeldShiftHoldsForAll() { hands.down(2, 0); tap(0, 50); tap(1, 200); hands.up(2, 400); check("+9", "+1", "-1", "+2", "-2", "-9") }
    @Test fun twoKeysAtOnce() { hands.down(0, 0); hands.down(1, 10); hands.up(0, 200); hands.up(1, 300); check("+1", "+2", "-1", "-2") }
    @Test fun aQuickTapIsHeldLongEnough() {
        hands.down(0, 0); hands.up(0, 5); check("+1")
        later.single()(); check("+1", "-1")
    }
    @Test fun lettingGoForgetsTheLateOne() { hands.down(0, 0); hands.up(0, 5); hands.letGo(); later.single()(); check("+1", "-1") }

    @Test fun nearestCapAndNeighbours() {
        assertEquals(0, caps.hit(2.1f, 1f)); assertEquals(1, caps.hit(2.2f, 1f)); assertEquals(-1, caps.hit(20f, 20f))
        assertEquals(1, caps.beside(0, 1, 0)); assertEquals(2, caps.beside(0, 0, 1)); assertEquals(3, caps.beside(2, 1, 0)); assertEquals(0, caps.beside(0, -1, 0))
    }
}
