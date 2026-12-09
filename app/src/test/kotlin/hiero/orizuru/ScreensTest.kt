package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreensTest {
    private val cover = Size(968, 2376)
    private val inner = Size(1856, 2160)

    @Test fun aNormalPhoneHasOneScreen() {
        val known = Screens.add(Screens.add(emptyList(), Size(1440, 3120)), Size(1080, 2340)) // another resolution
        assertEquals(listOf(Screen(R.string.screen, Size(1080, 2340))), Screens.roles(known, true))
    }

    @Test fun aFoldableIsKnownWhenBothWereSeen() {
        val known = listOf(inner, cover, inner, cover).fold(emptyList<Size>(), Screens::add)
        assertEquals(setOf(inner, cover), known.toSet())
        assertEquals(listOf(cover to 16, inner to 4), Screens.roles(known, true).map { it.size to it.mode })
        assertTrue(Screens.roles(known, true).none { it.follows })
    }

    @Test fun aSmallOuterDisplayDoesNotCount() {
        assertTrue(Screens.usable(cover, inner) && Screens.usable(inner, cover))
        assertFalse(Screens.usable(Size(1080, 2640), Size(720, 748)))
    }

    @Test fun onlySamsungHasOneWallpaperPerScreen() = Screens.roles(listOf(inner, cover), false).let { (c, i) ->
        assertTrue(c.follows && c.mode == 0)
        assertFalse(i.follows || i.mode != 0)
    }

    @Test fun theMiddleOfThreeIsIgnored() =
        assertEquals(listOf(Size(1000, 2400), Size(3000, 2400)), Screens.roles(listOf(Size(2000, 2400), Size(3000, 2400), Size(1000, 2400)), true).map { it.size })

    @Test fun aFollowingScreenShowsTheMiddleOfTheMainOne() {
        val p = Size(3840, 2160)
        val f = Framing(1.2f, 0.4f, 0.5f).within(p, inner)
        val g = f.followed(p, inner, cover)
        // The cover is as tall as the inner screen's whole height and shows a part of its width.
        val seen = cover.w / g.scale(p, cover)
        val all = inner.w / f.scale(p, inner)
        assertEquals(f.x, g.x, 0f)
        assertEquals(inner.h / f.scale(p, inner), cover.h / g.scale(p, cover), 1f)
        assertTrue(seen < all)
    }
}
