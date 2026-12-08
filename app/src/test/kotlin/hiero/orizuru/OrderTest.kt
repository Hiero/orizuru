package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderTest {
    @Test fun mostUsedFirst() = assertEquals(listOf("b", "a"), Order.mostUsed(mapOf("a" to 400_000L, "b" to 900_000L, "c" to 1_000L, "x" to 9_000_000L), setOf("a", "b", "c")))

    private val list = listOf("a", "b", "c", "d")

    @Test fun movesBothWays() {
        assertEquals(listOf("b", "c", "a", "d"), Order.move(list, "a", "c"))
        assertEquals(listOf("a", "d", "b", "c"), Order.move(list, "d", "b"))
        assertEquals(listOf("b", "c", "d", "a"), Order.move(list, "a", "d"))
    }

    @Test fun ignoresUnknownOnes() {
        assertEquals(list, Order.move(list, "x", "a"))
        assertEquals(list, Order.move(list, "a", "x"))
        assertEquals(list, Order.move(list, "a", "a"))
    }

    @Test fun pickingKeepsTheOrderAndMissingApps() {
        // "gone" is not installed now, so it could not be unticked.
        assertEquals(listOf("c", "gone", "a", "b"), Order.merge(listOf("c", "gone", "d", "a"), listOf("a", "b", "c", "d"), setOf("a", "b", "c")))
    }

    @Test fun searchPrefersTheStartOfNames() {
        assertEquals(0, Order.rank("Firefox", "fire"))
        assertEquals(1, Order.rank("Google Play", "play"))
        assertEquals(2, Order.rank("WhatsApp", "app"))
        assertNull(Order.rank("Clock", "x"))
        assertEquals(0, Order.rank("Relógio", "relo"))
        assertEquals(0, Order.rank("Relógio", "relogio"))
        assertEquals(1, Order.rank("Minha Câmera", "câm"))
    }
}
