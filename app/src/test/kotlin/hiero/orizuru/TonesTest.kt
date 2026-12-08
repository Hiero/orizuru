package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TonesTest {
    private val seeds = listOf(0x1B3A6B, 0xF2908C, 0x00FF00, 0xFFFF00, 0x0000FF, 0x808080, 0x000000, 0xFFFFFF, 0x3B1E05).map { it or (0xFF shl 24) }
    private fun channels(c: Int) = listOf(16, 8, 0).map { c shr it and 255 }

    @Test fun textIsReadableForEveryWallpaper() = seeds.map(::Tones).forEach { t ->
        for (under in listOf(t.surface, t.raised, t.lifted)) {
            assertTrue(Ink.contrast(t.ink, under) >= 7)
            assertTrue(Ink.contrast(t.accent, under) >= 4.5)
            assertTrue(Ink.contrast(t.dim, under) >= 3.5)
        }
        assertTrue(Ink.contrast(t.ink, t.deep) >= 4.5)
        assertTrue(Ink.contrast(Ink.on(t.accent), t.accent) >= 4.5)
    }

    @Test fun blueStaysBlue() = Tones(seeds[0]).run {
        for (c in listOf(surface, raised, lifted, accent, deep)) channels(c).let { (r, _, b) -> assertTrue(b > r) }
    }

    @Test fun grayStaysGray() = Tones(seeds[5]).run { for (c in listOf(surface, accent)) channels(c).let { assertTrue(it.max() - it.min() <= 2) } }

    @Test fun thereAndBack() = seeds.forEach { c ->
        val (l, a, b) = Oklab.of(c)
        assertTrue(l in -0.001..1.001)
        // The same lightness as Android's tone 50 for a gray.
        if (c == seeds[5]) channels(Oklab.color(54, a, b)).forEach { assertTrue(abs(it - 0x80) <= 3) }
    }

    @Test fun picksTheMostColorfulOne() = assertEquals(seeds[4], Tones.pick(listOf(seeds[5], seeds[4], seeds[6])))
}
