package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val b = Backup(listOf("a.b/.Main", "c/c.Shell\$Home"), listOf("clock", "app:a.b/.Main", "line", "drawer"), Side.LEFT,
        mapOf(BarPrefs.Number.BOTTOM to 362, BarPrefs.Number.OPACITY to 15), 0xFF16213A.toInt())

    @Test fun readsWhatItWrites() {
        assertEquals(b, Backup.parse(b.format()))
        assertEquals(b.copy(color = null), Backup.parse(b.copy(color = null).format()))
    }

    @Test fun numberColorsAreOptional() {
        assertNull(Backup.parse(b.format())!!.levels) // files from before they existed
        val l = b.copy(levels = Levels().with(Level.CPU, true, 90))
        assertEquals(l.levels!!.limits(Level.CPU), Backup.parse(l.format())!!.levels!!.limits(Level.CPU))
    }

    @Test fun categoriesAreOptional() {
        assertNull(Backup.parse(b.format())!!.categories) // files from before 0.3.0
        val c = b.copy(categories = Categories(true, Category("Tudo"), listOf(Category("Jogos", Sign.GAME, setOf("a.b/.Main")))))
        assertEquals(c, Backup.parse(c.format()))
    }

    @Test fun favoritesAreOptional() {
        assertNull(Backup.parse(b.format())!!.favorites) // files from before 0.4.0
        val f = b.copy(favorites = Favorites(Favorites.Show.UNLOCK, listOf("a.b/.Main", "c/.D")))
        assertEquals(f, Backup.parse(f.format()))
        val many = b.copy(favorites = Favorites(Favorites.Show.ALWAYS, (1..9).map { "a/.M$it" } + "no app"))
        assertEquals((1..5).map { "a/.M$it" }, Backup.parse(many.format())!!.favorites!!.keys)
    }

    @Test fun sidewaysIsOptional() {
        assertNull(Backup.parse(b.format())!!.sideways) // files from before 0.6.0
        val s = b.copy(sideways = "a.b/.Main")
        assertEquals(s, Backup.parse(s.format()))
        assertNull(Backup.parse(b.copy(sideways = "no app").format())!!.sideways)
    }

    @Test fun refusesOtherFiles() {
        assertNull(Backup.parse(""))
        assertNull(Backup.parse("hello"))
        assertNull(Backup.parse("{}"))
        assertNull(Backup.parse(b.format().replace("\"orizuru\": 1", "\"orizuru\": 99")))
    }

    @Test fun leavesOutWhatMakesNoSense() {
        val odd = b.copy(picked = b.picked + "no app", items = b.items + "weather" + "app:", numbers = mapOf(BarPrefs.Number.OPACITY to 900))
        assertEquals(b.copy(numbers = mapOf(BarPrefs.Number.OPACITY to 100)), Backup.parse(odd.format()))
    }

    @Test fun stopsAfterManyFailures() {
        val now = 10_000_000L
        assertTrue(Restarts.allowed(emptyList(), now))
        assertTrue(Restarts.allowed(listOf(now - 3, now - 2, now - 1), now))
        assertFalse(Restarts.allowed(listOf(now - 4, now - 3, now - 2, now - 1), now))
        assertTrue(Restarts.allowed(List(9) { now - Restarts.WINDOW - 1 }, now))
    }
}
