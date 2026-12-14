package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementTest {
    private val density = 2.25f // 360 dpi, on both screens of the Fold6
    private fun cover(l: BarLayout = BarLayout()) = Placement(968, 2376, density, l)
    private fun inner(l: BarLayout = BarLayout()) = Placement(1856, 2160, density, l)

    @Test fun handleKeepsItsDistanceFromBottomAndSide() {
        for (side in Side.entries) {
            val l = BarLayout(side = side)
            val a = cover(l).handle()
            val b = inner(l).handle()
            assertEquals(a.width to a.height, b.width to b.height)
            assertEquals(2376 - a.y - a.height, 2160 - b.y - b.height)
            if (side == Side.LEFT) { assertEquals(0, a.x); assertEquals(0, b.x) }
            else { assertEquals(968, a.x + a.width); assertEquals(1856, b.x + b.width) }
        }
    }

    @Test fun barKeepsItsDistanceFromBottomAndSide() {
        val a = cover().bar(700, 95, 0)
        val b = inner().bar(700, 95, 0)
        assertEquals(a.width to a.height, b.width to b.height)
        assertEquals(2376 - a.y - a.height, 2160 - b.y - b.height)
        assertEquals(968 - a.x - a.width, 1856 - b.x - b.width)
    }

    @Test fun favoritesAreTheSameOnBothScreens() {
        for (side in Side.entries) for (count in 1..Favorites.MOST) {
            val l = BarLayout(side = side)
            val a = cover(l).favorites(count, 0)
            val b = inner(l).favorites(count, 0)
            assertEquals(a.width to a.height, b.width to b.height)
            assertEquals(2376 - a.y - a.height, 2160 - b.y - b.height)
            if (side == Side.LEFT) assertEquals(a.x, b.x) else assertEquals(968 - a.x - a.width, 1856 - b.x - b.width)
            assertEquals(484f, a.x + a.width / 2f, 2f) // the middle of the cover screen
        }
        assertTrue(Placement(720, 1280, 2f, BarLayout()).favorites(5, 0).let { it.x >= 0 && it.x + it.width <= 720 })
    }

    @Test fun drawerIsTheSameOnBothScreens() {
        for (side in Side.entries) for (content in listOf(500, 9000)) {
            val l = BarLayout(side = side)
            val a = cover(l).drawer(content, 95, 0)
            val b = inner(l).drawer(content, 95, 0)
            assertEquals(a.width to a.height, b.width to b.height)
            assertEquals(2376 - a.y - a.height, 2160 - b.y - b.height)
            if (side == Side.LEFT) assertEquals(a.x, b.x) else assertEquals(968 - a.x - a.width, 1856 - b.x - b.width)
        }
    }

    @Test fun drawerStaysAboveTheKeyboard() {
        val b = inner().drawer(9000, 95, 900)
        assertTrue(b.y >= 95)
        assertTrue(b.y + b.height <= 2160 - 900)
    }

    @Test fun longBarStaysInsideTheScreen() {
        val b = inner().bar(9000, 95, 40)
        assertTrue(b.y >= 95)
        assertTrue(b.y + b.height <= 2160 - 40)
    }

    @Test fun scrollingPartOfTheBar() {
        val icon = 126
        assertEquals(4 * icon, cover().scrolling(4 * icon, 700, 250, 5, icon, 95, 0)) // all fit
        assertEquals(5 * icon, cover().scrolling(12 * icon, 700, 250, 5, icon, 95, 0)) // the user's limit
        assertEquals((850 * density).toInt() - 1500, cover().scrolling(12 * icon, 1200, 300, 5, icon, 95, 0)) // the screen's
        assertEquals(null, cover().scrolling(12 * icon, 1600, 300, 5, icon, 95, 0))
        assertEquals(cover().scrolling(12 * icon, 700, 250, 5, icon, 95, 0), inner().scrolling(12 * icon, 700, 250, 5, icon, 95, 0))
    }

    @Test fun shortScreenScrollsTheWholeBar() {
        // The cover screen in landscape: the readings alone are taller than the screen.
        val land = Placement(2376, 968, density, BarLayout())
        assertEquals(null, land.scrolling(12 * 126, 1000, 300, 5, 126, 70, 0))
        // Room for one icon or more still keeps the ends in place.
        assertEquals(968 - 70 - 2 * (8 * density).toInt() - 400 - 200, land.scrolling(12 * 126, 400, 200, 5, 126, 70, 0))
    }

    @Test fun handleStaysBelowTheStatusBarInLandscape() {
        val land = Placement(2376, 968, density, BarLayout())
        assertEquals(70, land.handle(70).y)
        assertEquals(cover().handle().y, cover().handle(70).y)
    }

    @Test fun menuNeverCoversItsIcon() {
        for ((p, w, h) in listOf(Triple(cover(), 968, 2376), Triple(inner(), 1856, 2160))) for (column in 0..3) for (row in 0..6) for (wide in listOf(300, 440, 700)) {
            val icon = Box(w - 33 - 900 + 31 + 209 * column, h - 1750 + 211 * row, 209, 211)
            val m = p.beside(icon, wide, 440, 95, 0)
            assertTrue(m.x >= 0 && m.x + m.width <= w && m.y >= 95 && m.y + m.height <= h)
            assertTrue("$icon $m", m.x >= icon.x + icon.width || m.x + m.width <= icon.x || m.y >= icon.y + icon.height || m.y + m.height <= icon.y)
        }
    }

    @Test fun handleIsNeverLongerThanAndroidProtects() {
        assertEquals((200 * density).toInt(), cover(BarLayout(handleLength = 500)).handle().height)
    }

    @Test fun handleStaysOnScreenWithAnAbsurdHeight() {
        assertEquals(0, inner(BarLayout(handleBottom = 5000)).handle().y)
    }
}
