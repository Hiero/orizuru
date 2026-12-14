package hiero.orizuru

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoriesTest {
    private val picked = listOf("a", "b", "c", "d")
    private val two = Categories().add("Games", Sign.GAME).add("  Work \n stuff ", null).put("c", 1).put("a", 1).put("d", 2)

    @Test fun withoutCategoriesEverythingIsShown() = assertEquals(picked, Categories().shown(0, picked))

    @Test fun anAppIsInOnePlace() {
        assertEquals(listOf("b"), two.shown(0, picked))
        assertEquals(listOf("a", "c"), two.shown(1, picked)) // in the drawer's order
        val moved = two.put("a", 2)
        assertEquals(listOf("c"), moved.shown(1, picked))
        assertEquals(listOf("a", "d"), moved.shown(2, picked))
        assertEquals(listOf("a", "b"), two.put("a", 0).shown(0, picked))
    }

    @Test fun asFiltersTheFirstShowsAll() = two.copy(filter = true).let {
        assertEquals(picked, it.shown(0, picked))
        assertEquals(listOf("a", "c"), it.shown(1, picked))
    }

    @Test fun deletingGivesTheAppsBack() = assertEquals(listOf("a", "b", "c"), two.remove(1).shown(0, picked))

    @Test fun changing() {
        assertEquals(listOf("", "Games", "Work stuff"), two.tags.map { it.name })
        assertEquals(listOf("Start", "Games", "Work stuff"), two.change(0, "Start", Sign.HOME).tags.map { it.name })
        assertEquals(setOf("a", "c"), two.change(1, "Play", null).own[0].apps)
        assertEquals(listOf("Work stuff", "Games"), two.move(1, 2).own.map { it.name })
        assertEquals(two, two.move(1, 0)) // the first one stays
        assertEquals(two, two.move(2, 3))
    }

    @Test fun forgetsAppsThatLeftTheDrawer() = assertEquals(setOf("c"), two.only(listOf("b", "c")).own[0].apps)

    @Test fun readsWhatItWrites() {
        val c = two.copy(filter = true).change(0, "Start", Sign.HOME)
        assertEquals(c, Categories.parse(c.json().toString()))
        assertEquals(Categories(), Categories.parse(null))
        assertEquals(Categories(), Categories.parse("nonsense"))
    }

    @Test fun leavesOutWhatMakesNoSense() {
        val c = Categories.of(JSONObject("""{"own": [{"name": " "}, 5, {"name": "A", "icon": "unknown", "apps": ["x", "x", ""]}, {"name": "B", "apps": ["x", "y"]}]}"""))
        assertEquals(listOf(Category("A", null, setOf("x")), Category("B", null, setOf("y"))), c.own)
    }

    @Test fun chooseMovesTickedAppsAndReturnsUnticked() {
        val picked = listOf("a", "b", "c", "d")
        val c = Categories(own = listOf(Category("Games", apps = setOf("a", "b")), Category("Work", apps = setOf("c"))))
        val after = c.choose(2, setOf("a", "c", "d"), picked)
        assertEquals(setOf("b"), after.own[0].apps) // "a" moved out of Games
        assertEquals(setOf("a", "c", "d"), after.own[1].apps)
        val back = after.choose(2, setOf("d"), picked)
        assertEquals(0, back.of("a")) // unticked: back to the first
        assertEquals(1, back.of("b")) // another category's app is left alone
        assertEquals(c, c.choose(0, setOf("a"), picked)) // the first has no list
        assertEquals(c, c.choose(5, setOf("a"), picked))
    }
}
