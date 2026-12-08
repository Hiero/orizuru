package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingTest {
    private val cover = Size(968, 2376)
    private val inner = Size(1856, 2160)
    private val wide = Size(3840, 2160)

    /** 64 x 36 colors: black with a light block. */
    private fun sketch(xs: IntRange, ys: IntRange, edge: (Int) -> Int = { BLACK }) = Sketch(wide, 64, 36,
        IntArray(64 * 36) { if (it % 64 in xs && it / 64 in ys) WHITE else BLACK }, List(4) { IntArray(64, edge) })

    private fun Framing.left(s: Size) = x - s.w / (wide.w * scale(wide, s)) / 2
    private fun Framing.right(s: Size) = x + s.w / (wide.w * scale(wide, s)) / 2

    @Test fun findsASubjectAtTheSide() {
        for (s in listOf(cover, inner)) for (xs in listOf(4..11, 50..57)) {
            val f = sketch(xs, 10..25).frame(s)
            assertEquals(1f, f.zoom, 0.001f)
            assertTrue("$s $f", f.left(s) <= xs.first / 64f && f.right(s) >= (xs.last + 1) / 64f)
        }
    }

    @Test fun zoomsOutForAWideSubjectOnAPlainBackground() {
        val f = sketch(16..47, 4..31).frame(cover)
        assertTrue(f.zoom < 0.6f)
        assertTrue(f.left(cover) <= 0.27f && f.right(cover) >= 0.73f)
    }

    @Test fun fillsTheScreenWhenTheEdgesCantGoOn() =
        assertEquals(1f, sketch(16..47, 4..31) { if (it % 2 == 0) BLACK else WHITE }.frame(cover).zoom, 0.001f)

    @Test fun aSinglePlainColorIsCentered() = assertEquals(Framing(), sketch(IntRange.EMPTY, IntRange.EMPTY).frame(inner))

    @Test fun neverLeavesAGap() {
        for (p in listOf(wide, Size(1000, 3000), Size(500, 500))) for (s in listOf(cover, inner)) for (z in listOf(0.01f, 0.7f, 1f, 2f, 9f)) for (at in listOf(-1f, 0f, 0.5f, 2f)) {
            val f = Framing(z, at, at).within(p, s)
            val k = f.scale(p, s)
            assertTrue(f.zoom <= Framing.MAX)
            // Along each direction: either the picture covers the screen, or it is completely visible.
            for ((size, screen, c) in listOf(Triple(p.w * k, s.w, f.x), Triple(p.h * k, s.h, f.y))) {
                val from = screen / 2f - c * size
                val to = from + size
                assertTrue("$p $s $f", if (size >= screen) from <= 1 && to >= screen - 1 else from >= -1 && to <= screen + 1)
            }
            assertTrue(p.w * k >= s.w - 1 || p.h * k >= s.h - 1)
        }
    }

    private companion object { const val BLACK = 0xFF000000.toInt(); const val WHITE = -1 }
}
