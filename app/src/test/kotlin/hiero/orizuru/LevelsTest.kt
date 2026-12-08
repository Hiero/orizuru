package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelsTest {
    private val l = Levels()

    @Test fun risingNumbers() {
        assertNull(l.color(Level.CPU, 59))
        assertEquals(Levels.YELLOW, l.color(Level.CPU, 60))
        assertEquals(Levels.YELLOW, l.color(Level.CPU, 84))
        assertEquals(Levels.RED, l.color(Level.CPU, 85))
    }

    @Test fun theBatteryIsWorseWhenLow() {
        assertNull(l.color(Level.CHARGE, 31))
        assertEquals(Levels.YELLOW, l.color(Level.CHARGE, 30))
        assertEquals(Levels.RED, l.color(Level.CHARGE, 15))
        assertEquals(Levels.RED, l.color(Level.CHARGE, 0))
    }

    @Test fun offMeansNoColor() = assertNull(l.copy(on = false).color(Level.CPU, 100))

    @Test fun limitsNeverChangePlaces() {
        assertEquals(95 to 95, l.with(Level.CPU, false, 95).limits(Level.CPU))
        assertEquals(40 to 40, l.with(Level.CPU, true, 40).limits(Level.CPU))
        assertEquals(70 to 85, l.with(Level.CPU, false, 70).limits(Level.CPU))
        assertEquals(10 to 10, l.with(Level.CHARGE, false, 10).limits(Level.CHARGE))
        assertEquals(50 to 50, l.with(Level.CHARGE, true, 50).limits(Level.CHARGE))
        assertEquals(30 to 20, l.with(Level.CHARGE, true, 20).limits(Level.CHARGE))
    }

    @Test fun readsWhatItWrites() {
        val x = l.copy(on = false, colors = 0xFF112233.toInt() to 0xFF445566.toInt()).with(Level.GPU, false, 33).with(Level.CHARGE, true, 5)
        val y = Levels.parse(x.json().toString())
        assertEquals(x.on to x.colors, y.on to y.colors)
        Level.entries.forEach { assertEquals(x.limits(it), y.limits(it)) }
    }

    @Test fun badTextGivesTheDefaults() {
        assertEquals(Levels(), Levels.parse(null))
        assertEquals(Levels(), Levels.parse("x"))
        assertEquals(Levels.YELLOW to Levels.RED, Levels.parse("{\"first\":\"blue\"}").colors)
    }

    @Test fun colorsStayReadable() {
        for (surface in listOf(0xFF000000, 0xFF5A1220, 0xFF3A2358, 0xFFF3EEE6).map { it.toInt() }) for (c in listOf(Levels.YELLOW, Levels.RED))
            assertTrue(Ink.contrast(Ink.readable(c, surface), surface) >= 4)
        assertEquals(Levels.YELLOW, Ink.readable(Levels.YELLOW, 0xFF000000.toInt()))
    }
}
