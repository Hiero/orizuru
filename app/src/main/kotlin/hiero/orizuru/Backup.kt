package hiero.orizuru

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The user's layout as a file: the drawer's apps and everything about the bar. Null numbers and colors are the defaults. */
data class Backup(val picked: List<String>, val items: List<String>, val side: Side, val numbers: Map<BarPrefs.Number, Int>, val color: Int?,
                  val levels: Levels? = null, val categories: Categories? = null, val favorites: Favorites? = null, val sideways: String? = null) {
    fun format(): String = JSONObject()
        .put("orizuru", VERSION)
        .put("drawer", JSONArray(picked))
        .apply { categories?.let { put("categories", it.json()) } }
        .apply { favorites?.let { put("favorites", it.json()) } }
        .apply { sideways?.let { put("sideways", it) } }
        .put("bar", JSONObject().put("items", JSONArray(items)).put("side", side.name).put("color", color?.let { "#%06X".format(it and 0xFFFFFF) } ?: "wallpaper")
            .put("handle", JSONObject().apply { numbers.forEach { (n, v) -> put(n.name, v) } })
            .apply { levels?.let { put("numberColors", it.json()) } })
        .toString(2)

    companion object {
        const val VERSION = 1
        val KEY = Regex("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")

        /** Null when it isn't one of our files. Single entries that make no sense are left out. */
        fun parse(text: String): Backup? = try {
            val o = JSONObject(text)
            if (o.getInt("orizuru") != VERSION) null else {
                val bar = o.getJSONObject("bar")
                val handle = bar.getJSONObject("handle")
                Backup(
                    strings(o.getJSONArray("drawer")).filter { it.matches(KEY) }.distinct(),
                    strings(bar.getJSONArray("items")).filter { i -> Part.of(i) != null || BarItems.appKey(i)?.matches(KEY) == true },
                    if (bar.getString("side") == Side.LEFT.name) Side.LEFT else Side.RIGHT,
                    BarPrefs.Number.entries.filter { handle.has(it.name) }.associateWith { handle.getInt(it.name).coerceIn(it.min, it.max) },
                    bar.getString("color").takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) }?.drop(1)?.toInt(16)?.or(0xFF shl 24),
                    bar.optJSONObject("numberColors")?.let(Levels::of), // not in the first files
                    o.optJSONObject("categories")?.let(Categories::of), // since 0.3.0
                    o.optJSONObject("favorites")?.let(Favorites::of), // since 0.4.0
                    o.optString("sideways").takeIf { it.matches(KEY) }, // since 0.6.0
                )
            }
        } catch (e: JSONException) { null }

        private fun strings(a: JSONArray) = (0 until a.length()).map { a.getString(it) }

        fun of(apps: Apps, bar: BarPrefs) = Backup(apps.picked, bar.items, bar.side, BarPrefs.Number.entries.associateWith(bar::number), bar.color, bar.levels, apps.categories, apps.favorites, apps.sideways)
    }

    fun apply(apps: Apps, bar: BarPrefs) {
        categories?.let { apps.categories = it }
        apps.picked = picked // also forgets categories of apps that are not in it
        favorites?.let { apps.favorites = it }
        sideways?.let { apps.sideways = it }
        bar.items = items
        bar.side = side
        numbers.forEach { (n, v) -> bar.set(n, v) }
        bar.color = color
        levels?.let { bar.levels = it }
    }
}
