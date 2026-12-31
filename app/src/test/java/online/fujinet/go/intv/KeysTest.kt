package online.fujinet.go.intv

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

/** The numbers are intvsession.h's. */
class KeysTest {
    @Test fun symbols() {
        for ((code, want) in listOf(KeyEvent.KEYCODE_DPAD_UP to 0x1000, KeyEvent.KEYCODE_NUMPAD_0 to 0x1004, KeyEvent.KEYCODE_NUMPAD_9 to 0x100D,
            KeyEvent.KEYCODE_NUMPAD_ENTER to 0x100F, KeyEvent.KEYCODE_ALT_RIGHT to 0x1015, KeyEvent.KEYCODE_ESCAPE to 0x1016,
            KeyEvent.KEYCODE_DEL to 0x1018, KeyEvent.KEYCODE_Z to 'z'.code, KeyEvent.KEYCODE_COMMA to ','.code, KeyEvent.KEYCODE_F5 to 0))
            assertEquals(want, Keys.symbol(code))
    }
}
