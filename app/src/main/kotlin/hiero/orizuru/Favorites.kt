package hiero.orizuru

import org.json.JSONArray
import org.json.JSONObject

/** A few apps on the home screen itself, in the user's order. [show] ids are saved: never rename them. */
data class Favorites(val show: Show = Show.NEVER, val keys: List<String> = emptyList()) {
    enum class Show(val label: Int) { NEVER(R.string.favorites_never), UNLOCK(R.string.favorites_unlock), ALWAYS(R.string.favorites_always) }

    val full get() = keys.size >= MOST

    fun add(key: String) = if (full || key in keys) this else copy(keys = keys + key)
    fun remove(key: String) = copy(keys = keys - key)

    fun json(): JSONObject = JSONObject().put("show", show.name).put("apps", JSONArray(keys))

    companion object {
        const val MOST = 5

        fun of(o: JSONObject): Favorites {
            val a = o.optJSONArray("apps") ?: JSONArray()
            return Favorites(Show.entries.find { it.name == o.optString("show") } ?: Show.NEVER, (0 until a.length()).map { a.optString(it) }.filter { it.matches(Backup.KEY) }.distinct().take(MOST))
        }
    }
}

/**
 * When the favorites are there with [Favorites.Show.UNLOCK]: from the moment the screen goes off, so that they don't appear late, until a few
 * seconds after the home screen is first seen unlocked.
 */
object Unlock {
    const val STAY = 5000L

    /** True until the home screen has been seen. Also after a start of Orizuru, which may have missed the screen going off. */
    var waiting = true
}
