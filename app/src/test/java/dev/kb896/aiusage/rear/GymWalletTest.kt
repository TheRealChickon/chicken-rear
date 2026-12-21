package dev.kb896.aiusage.rear

import org.junit.Assert.*
import org.junit.Test

class GymWalletTest {
    @Test fun physicalPair() {
        val p = PowerPair()
        fun press(time: String, value: Int) = p.consume("[   $time] 0001 0074 0000000$value")
        assertFalse(press("123.000000", 1))
        assertFalse(press("123.020000", 2))
        assertFalse(press("123.070000", 0))
        assertTrue(press("123.220000", 1))
        assertFalse(press("123.280000", 0))
        assertFalse(press("123.320000", 1))
        assertFalse(press("123.390000", 0))
        assertFalse(press("124.010000", 1))
        assertFalse(press("124.090000", 1))
    }

    @Test fun singlePressAndSlowPairDoNotStartWallet() {
        val p = PowerPair()
        assertFalse(p.consume("[ 10.000000] 0001 0074 00000001"))
        assertFalse(p.consume("[ 10.040000] 0001 0074 00000000"))
        assertFalse(p.consume("[ 10.325000] 0001 0074 00000001"))
        assertFalse(p.consume("[ 10.355000] 0001 0074 00000000"))
        assertTrue(p.consume("[ 10.535000] 0001 0074 00000001"))
    }

    @Test fun repeatedPairsAndStaleEvents() {
        val p = PowerPair()
        repeat(4) { i ->
            assertFalse(p.consume("[ $i.010000] 0001 0074 00000001"))
            assertFalse(p.consume("[ $i.080000] 0001 0074 00000000"))
            assertTrue(p.consume("[ $i.190000] 0001 0074 00000001"))
            assertFalse(p.consume("[ $i.260000] 0001 0074 00000000"))
        }
        assertTrue(WalletWindow.fresh(10))
        assertFalse(WalletWindow.fresh(610))
        val w = WalletWindow()
        assertTrue(w.keep(10, WalletWindow.PICKER, true))
        assertFalse(w.keep(20, "com.miui.tsmclient/.Other", true))
    }

    @Test fun restore() {
        val w = WalletWindow()
        val picker = "com.miui.tsmclient/.ui.quick.DoubleClickActivity"
        assertTrue(w.keep(100, null, false))
        assertTrue(w.keep(320, picker, true))
        assertTrue(w.keep(510, null, true))
        assertTrue(w.keep(600, picker, true))
        assertFalse(w.keep(750, "other", true))
        assertFalse(w.keep(915, "other", true))
        assertFalse(w.keep(1080, picker, false))
        assertFalse(w.keep(120000, picker, true))
        assertFalse(WalletWindow().keep(1800, "other", true))
    }
}
