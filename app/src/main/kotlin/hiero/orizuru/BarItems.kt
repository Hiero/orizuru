package hiero.orizuru

import android.content.Context
import android.content.SharedPreferences

/** What the bar can show besides apps. [helper] ones need Porter. [short] is the name on the bar itself. */
enum class Part(val id: String, val label: Int, val helper: Boolean = false, val short: Int = label) {
    CLOCK("clock", R.string.clock),
    BATTERY("battery", R.string.battery),
    RAM("ram", R.string.ram),
    CPU("cpu", R.string.cpu, true),
    GPU("gpu", R.string.gpu, true),
    HEAT("heat", R.string.cpu_heat, true, R.string.cpu_heat_short),
    NETWORK("network", R.string.network, short = R.string.network_short),
    STORAGE("storage", R.string.storage, short = R.string.storage_short),
    NOTICES("notices", R.string.notifications),
    TORCH("torch", R.string.flashlight),
    VOLUME("volume", R.string.volume),
    DRAWER("drawer", R.string.app_drawer),
    LINE("line", R.string.separator);

    companion object { fun of(id: String) = entries.find { it.id == id } }
}

/** The bar's list, top to bottom: a [Part] id, or "app:" and the app's key. */
object BarItems {
    private const val APP = "app:"
    fun app(key: String) = APP + key
    fun appKey(item: String) = if (item.startsWith(APP)) item.removePrefix(APP) else null

    fun parse(text: String) = text.split("\n").filter { Part.of(it) != null || !appKey(it).isNullOrEmpty() }
    fun format(items: List<String>) = items.joinToString("\n")

    fun start(apps: List<String>) = BarPrefs.START.let { s -> s.indexOf("line").let { s.take(it + 1) + apps.map(::app) + "line" + s.drop(it + 1) } }

    /** New apps go after the last app, or to the top. Everything else keeps its place. */
    fun mergeApps(items: List<String>, offered: List<String>, ticked: Set<String>): List<String> {
        val kept = items.filter { i -> appKey(i).let { it == null || it in ticked || it !in offered } }
        val new = offered.filter { it in ticked && app(it) !in items }.map(::app)
        val at = kept.indexOfLast { appKey(it) != null } + 1
        return kept.take(at) + new + kept.drop(at)
    }

    /** The bar's three parts: what stays at the top, what scrolls (from the first app to the last) and what stays at the bottom. */
    fun split(items: List<String>): Triple<List<String>, List<String>, List<String>> {
        val first = items.indexOfFirst { appKey(it) != null }
        if (first < 0) return Triple(items, emptyList(), emptyList())
        val end = items.indexOfLast { appKey(it) != null } + 1
        return Triple(items.take(first), items.subList(first, end), items.drop(end))
    }

    fun move(items: List<String>, from: Int, to: Int) = items.toMutableList().apply { add(to, removeAt(from)) }.toList()
}

/** The user's choices for the bar, the same for both screens. */
class BarPrefs(c: Context) {
    val prefs: SharedPreferences = c.getSharedPreferences("bar", Context.MODE_PRIVATE)

    var items: List<String>
        get() = prefs.getString("items", null)?.let(BarItems::parse) ?: START
        set(v) = prefs.edit().putString("items", BarItems.format(v)).apply()

    /** Until the user changes something, the bar has the first apps of the drawer. */
    fun fill(picked: List<String>) {
        if (!prefs.contains("items") && picked.isNotEmpty()) items = BarItems.start(picked.take(4))
    }

    var side: Side
        get() = if (prefs.getString("side", null) == Side.LEFT.name) Side.LEFT else Side.RIGHT
        set(v) = prefs.edit().putString("side", v.name).apply()

    /** Numbers in dp, except the opacity in percent. */
    fun number(n: Number) = prefs.getInt(n.name, n.start).coerceIn(n.min, n.max)
    fun set(n: Number, v: Int) = prefs.edit().putInt(n.name, v.coerceIn(n.min, n.max)).apply()

    /** Null is the wallpaper's color. */
    var color: Int?
        get() = if (prefs.contains("color")) prefs.getInt("color", 0) else null
        set(v) = prefs.edit().apply { if (v == null) remove("color") else putInt("color", v) }.apply()

    var levels: Levels
        get() = Levels.parse(prefs.getString("levels", null))
        set(v) = prefs.edit().putString("levels", v.json().toString()).apply()

    val layout get() = BarLayout(side = side, handleBottom = number(Number.BOTTOM), handleLength = number(Number.LENGTH))

    enum class Number(val label: Int, val min: Int, val max: Int, val start: Int) {
        BOTTOM(R.string.handle_height, 60, 700, 330),
        LENGTH(R.string.handle_length, 60, Placement.MAX_LENGTH, 140),
        OPACITY(R.string.handle_visibility, 0, 100, 60),
        APPS(R.string.apps_before_scrolling, 2, 10, 5),
    }

    companion object {
        /** Works without any permission or helper. */
        val START = listOf("clock", "battery", "ram", "line", "notices", "torch", "drawer")
    }
}

/** Black or white text, whichever can be read better on [color]. */
object Ink {
    val WHITE = 0xFFF6F6F8.toInt()
    val BLACK = 0xFF101014.toInt()
    private fun parts(c: Int) = listOf(c shr 16 and 255, c shr 8 and 255, c and 255)

    fun on(color: Int): Int {
        return if (light(color) > 0.179) BLACK else WHITE
    }

    private fun light(c: Int) = parts(c).map { (it / 255.0).let { s -> if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4) } }
        .let { (r, g, b) -> 0.2126 * r + 0.7152 * g + 0.0722 * b }

    fun contrast(a: Int, b: Int) = listOf(light(a), light(b)).sorted().let { (x, y) -> (y + 0.05) / (x + 0.05) }

    /** [color], moved towards black or white until it can be read on [surface]. */
    fun readable(color: Int, surface: Int) = (0..10).map { mix(color, on(surface), it / 10f) }.first { contrast(it, surface) >= 4 || it == mix(color, on(surface), 1f) }

    fun mix(a: Int, b: Int, part: Float) = parts(a).zip(parts(b)) { x, y -> (x + (y - x) * part).toInt() }.fold(0xFF) { all, x -> all shl 8 or x }
}
