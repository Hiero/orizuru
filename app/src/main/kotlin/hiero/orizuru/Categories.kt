package hiero.orizuru

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The pictures a tag can show instead of its name. The ids are saved, so they must stay. */
enum class Sign(val id: String, val picture: Int, val label: Int) {
    HOME("home", R.drawable.ic_home, R.string.sign_home),
    GRID("grid", R.drawable.ic_grid, R.string.sign_grid),
    STAR("star", R.drawable.ic_star, R.string.sign_star),
    HEART("heart", R.drawable.ic_heart, R.string.sign_heart),
    GAME("game", R.drawable.ic_game, R.string.sign_game),
    PLAY("play", R.drawable.ic_play, R.string.sign_play),
    MUSIC("music", R.drawable.ic_music, R.string.sign_music),
    PICTURE("picture", R.drawable.ic_picture, R.string.sign_picture),
    CAMERA("camera", R.drawable.ic_camera, R.string.sign_camera),
    CHAT("chat", R.drawable.ic_chat, R.string.sign_chat),
    PERSON("person", R.drawable.ic_person, R.string.sign_person),
    BOOK("book", R.drawable.ic_book, R.string.sign_book),
    WORK("work", R.drawable.ic_work, R.string.sign_work),
    MONEY("money", R.drawable.ic_money, R.string.sign_money),
    CART("cart", R.drawable.ic_cart, R.string.sign_cart),
    PLACE("place", R.drawable.ic_place, R.string.sign_place),
    FOOD("food", R.drawable.ic_food, R.string.sign_food),
    TOOLS("tools", R.drawable.ic_arrange, R.string.sign_tools),
    GLOBE("globe", R.drawable.ic_globe, R.string.sign_globe),
    FOLDER("folder", R.drawable.ic_folder, R.string.sign_folder);

    companion object { fun of(id: String) = entries.find { it.id == id } }
}

/** One tag of the drawer. Without a [sign] it shows its name. The order of its apps is the drawer's. */
data class Category(val name: String = "", val sign: Sign? = null, val apps: Set<String> = emptySet())

/**
 * The drawer's tags: the [first] one, which is always there, and the user's [own]. An app is in one of the own ones or in none.
 * The first shows the apps without a category, or with [filter] all of them. Its name is empty until the user changes it.
 */
data class Categories(val filter: Boolean = false, val first: Category = Category(), val own: List<Category> = emptyList()) {
    val tags get() = listOf(first) + own

    /** The tag of an app, 0 without a category. */
    fun of(key: String) = own.indexOfFirst { key in it.apps } + 1

    fun shown(tag: Int, picked: List<String>) = if (own.isEmpty() || tag == 0 && filter) picked else picked.filter { of(it) == tag }

    fun put(key: String, tag: Int) = copy(own = own.mapIndexed { i, c -> c.copy(apps = if (i + 1 == tag) c.apps + key else c.apps - key) })
    /** Of the [picked] apps, the [ticked] ones go into [tag], out of any other; the ones that were in it and aren't ticked go back to the first. */
    fun choose(tag: Int, ticked: Set<String>, picked: List<String>) =
        if (tag !in 1..own.size) this else picked.fold(this) { c, key -> if (key in ticked) c.put(key, tag) else if (c.of(key) == tag) c.put(key, 0) else c }

    fun add(name: String, sign: Sign?) = copy(own = own + Category(clean(name), sign))
    fun remove(tag: Int) = copy(own = own.filterIndexed { i, _ -> i + 1 != tag })

    fun change(tag: Int, name: String, sign: Sign?) =
        if (tag == 0) copy(first = first.copy(name = clean(name), sign = sign))
        else copy(own = own.mapIndexed { i, c -> if (i + 1 == tag) c.copy(name = clean(name), sign = sign) else c })

    /** The first one stays the first. */
    fun move(tag: Int, to: Int) = if (tag !in 1..own.size || to !in 1..own.size) this else copy(own = BarItems.move(own, tag - 1, to - 1))

    /** Forgets apps that are no longer in the drawer. */
    fun only(picked: Collection<String>) = picked.toSet().let { p -> copy(own = own.map { it.copy(apps = it.apps intersect p) }) }

    fun label(c: Context, tag: Int) = tags[tag].name.ifEmpty { c.getString(if (filter) R.string.category_all else R.string.category_main) }

    private fun json(c: Category) = JSONObject().put("name", c.name).apply { c.sign?.let { put("icon", it.id) } }
    fun json(): JSONObject = JSONObject().put("filter", filter).put("first", json(first))
        .put("own", JSONArray(own.map { json(it).put("apps", JSONArray(it.apps.toList())) }))

    companion object {
        const val LONGEST = 24
        private fun clean(name: String) = name.replace(Regex("\\s+"), " ").trim().take(LONGEST).trim()

        /** What makes no sense is left out. An app that stands in several categories stays in the first of them. */
        fun of(o: JSONObject): Categories {
            fun read(c: JSONObject?) = Category(clean(c?.optString("name").orEmpty()), Sign.of(c?.optString("icon").orEmpty()))
            val list = o.optJSONArray("own") ?: JSONArray()
            val seen = HashSet<String>()
            return Categories(o.optBoolean("filter"), read(o.optJSONObject("first")), (0 until list.length()).mapNotNull(list::optJSONObject).mapNotNull { c ->
                val apps = c.optJSONArray("apps") ?: JSONArray()
                read(c).takeIf { it.name.isNotEmpty() }?.copy(apps = (0 until apps.length()).map(apps::optString).filter { it.isNotEmpty() && seen.add(it) }.toSet())
            })
        }

        fun parse(text: String?) = try { if (text == null) Categories() else of(JSONObject(text)) } catch (e: JSONException) { Categories() }
    }
}
