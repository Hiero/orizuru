package hiero.orizuru

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class BarItemsTest {
    private val items = listOf("clock", "app:a/.A", "line", "app:b/.B", "line", "drawer")

    @Test fun readsWhatItWrites() = assertEquals(items, BarItems.parse(BarItems.format(items)))

    @Test fun dropsUnknownItems() = assertEquals(listOf("ram"), BarItems.parse("ram\nweather\n\napp:"))

    @Test fun firstAppsGoInTheMiddle() = assertEquals(listOf("clock", "battery", "ram", "line", "app:a/b", "app:c/d", "line", "notices", "torch", "drawer"), BarItems.start(listOf("a/b", "c/d")))

    @Test fun startingListIsValid() = assertEquals(BarPrefs.START, BarItems.parse(BarItems.format(BarPrefs.START)))

    @Test fun newAppsFollowTheLastApp() =
        assertEquals(listOf("clock", "line", "app:b/.B", "app:c/.C", "line", "drawer"), BarItems.mergeApps(items, listOf("a/.A", "b/.B", "c/.C"), setOf("b/.B", "c/.C")))

    @Test fun appsThatAreGoneStay() = assertEquals(items, BarItems.mergeApps(items, listOf("b/.B"), setOf("b/.B")))

    @Test fun firstAppGoesToTheTop() = assertEquals(listOf("app:a/.A", "drawer"), BarItems.mergeApps(listOf("drawer"), listOf("a/.A"), setOf("a/.A")))

    @Test fun onlyTheAppsScroll() {
        assertEquals(Triple(listOf("clock"), listOf("app:a/.A", "line", "app:b/.B"), listOf("line", "drawer")), BarItems.split(items))
        assertEquals(Triple(listOf("clock", "drawer"), emptyList<String>(), emptyList<String>()), BarItems.split(listOf("clock", "drawer")))
    }

    @Test fun moves() {
        assertEquals(listOf("b", "c", "a"), BarItems.move(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("c", "a", "b"), BarItems.move(listOf("a", "b", "c"), 2, 0))
    }

    @Test fun sizes() {
        assertEquals("0K", Parse.size(0, Locale.ENGLISH))
        assertEquals("850K", Parse.size(850_000, Locale.ENGLISH))
        assertEquals("1.0M", Parse.size(999_900, Locale.ENGLISH))
        assertEquals("1.2M", Parse.size(1_200_000, Locale.ENGLISH))
        assertEquals("34M", Parse.size(34_000_000, Locale.ENGLISH))
        assertEquals("120G", Parse.size(120_000_000_000, Locale.ENGLISH))
        assertEquals("1,2M", Parse.size(1_200_000, Locale.forLanguageTag("pt-BR")))
    }

    @Test fun textStaysReadable() {
        assertEquals(Ink.WHITE, Ink.on(0xFF16213A.toInt()))
        assertEquals(Ink.BLACK, Ink.on(0xFFF3EEE6.toInt()))
    }
}
