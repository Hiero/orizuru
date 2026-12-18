package hiero.orizuru

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import java.text.Collator
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONException
import org.json.JSONObject

/** One launcher icon. [key] is its activity, so an app with two icons has two entries. */
class App(val component: ComponentName, val label: String) {
    val key: String = component.flattenToShortString()
}

/** Changes to the list of picked apps. Keys of apps that are missing for now stay in it. */
object Order {
    /** Puts [key] where [target] is; the ones in between move up by one. */
    fun move(list: List<String>, key: String, target: String): List<String> {
        val to = list.indexOf(target)
        if (key !in list || to < 0 || key == target) return list
        return (list - key).toMutableList().apply { add(to, key) }
    }

    /** Keeps the user's order, drops what was unticked and adds new ones at the end. [offered] are the apps that could be ticked. */
    fun merge(old: List<String>, offered: List<String>, ticked: Set<String>) =
        old.filter { it in ticked || it !in offered } + offered.filter { it in ticked && it !in old }

    /** At least five minutes, longest first. [times] in milliseconds. */
    fun mostUsed(times: Map<String, Long>, offered: Set<String>, limit: Int = 24) =
        times.filter { it.key in offered && it.value >= 5 * 60_000 }.entries.sortedByDescending { it.value }.take(limit).map { it.key }

    /** Names that start with the text come first, then names with a word that does, then the rest. */
    fun rank(label: String, query: String): Int? {
        val name = plain(label)
        val q = plain(query)
        return when {
            name.startsWith(q, true) -> 0
            name.split(' ', '-', '.').any { it.startsWith(q, true) } -> 1
            name.contains(q, true) -> 2
            else -> null
        }
    }

    /** Without accents, so that "relogio" finds "Relógio". */
    private fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}

class Apps(private val ctx: Context) {
    val prefs = ctx.getSharedPreferences("apps", Context.MODE_PRIVATE)

    fun load(): List<App> {
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, PackageManager.ResolveInfoFlags.of(0))
            .map { App(ComponentName(it.activityInfo.packageName, it.activityInfo.name), it.loadLabel(pm).toString().trim()) }
            .distinctBy { it.key }.sortedWith(compareBy(Collator.getInstance()) { it.label })
    }

    /** Apps that came with the phone can't be uninstalled, and the home screen shouldn't offer to remove itself. */
    fun removable(pkg: String) = pkg != ctx.packageName &&
        try { ctx.packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM == 0 } catch (e: PackageManager.NameNotFoundException) { false }

    private fun lines(name: String) = prefs.getString(name, "")!!.split("\n").filter { it.isNotEmpty() }

    /** The apps in the drawer, in the user's order. */
    var picked: List<String>
        get() = lines("picked")
        set(v) = prefs.edit().putString("picked", v.joinToString("\n")).putString("categories", categories.only(v).json().toString()).apply()

    var categories: Categories
        get() = Categories.parse(prefs.getString("categories", null))
        set(v) = prefs.edit().putString("categories", v.json().toString()).apply()

    var favorites: Favorites
        get() = try { Favorites.of(JSONObject(prefs.getString("favorites", "{}")!!)) } catch (e: JSONException) { Favorites() }
        set(v) = prefs.edit().putString("favorites", v.json().toString()).apply()

    /** Two taps on the empty home screen lock the phone, through the helper. */
    var tapsLock: Boolean
        get() = prefs.getBoolean("tapsLock", false)
        set(v) = prefs.edit().putBoolean("tapsLock", v).apply()

    /** The app that a swipe to either side opens on the empty home screen, or null. */
    var sideways: String?
        get() = prefs.getString("sideways", null)
        set(v) = prefs.edit().putString("sideways", v).apply()

    /** How the page for choosing apps shows them. */
    var tiles: Boolean
        get() = prefs.getBoolean("tiles", false)
        set(v) = prefs.edit().putBoolean("tiles", v).apply()

    /** False until the user has confirmed a list once. */
    val chosen get() = prefs.contains("picked")

    /** Whether the user let us see which apps they use. Android's own page for it can be opened from the setup. */
    val mayCount get() = ctx.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED

    /** Packages for the first list: the most used of the last 30 days, or without that access the phone's basic apps. Nothing is stored or sent. */
    fun suggested(offered: Set<String>): List<String> {
        if (mayCount) {
            val now = System.currentTimeMillis()
            val times = ctx.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(now - 30L * 24 * 3600 * 1000, now).mapValues { it.value.totalTimeInForeground }
            Order.mostUsed(times, offered - ctx.packageName).let { if (it.isNotEmpty()) return it }
        }
        fun by(i: Intent) = ctx.packageManager.resolveActivity(i, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))?.activityInfo?.packageName
        return (listOf(ctx.getSystemService(TelecomManager::class.java).defaultDialerPackage, Telephony.Sms.getDefaultSmsPackage(ctx),
            by(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))), by(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)), by(Intent(Settings.ACTION_SETTINGS))) +
            listOf(Intent.CATEGORY_APP_GALLERY, Intent.CATEGORY_APP_EMAIL, Intent.CATEGORY_APP_CALENDAR, Intent.CATEGORY_APP_MAPS, Intent.CATEGORY_APP_MARKET)
                .map { by(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, it)) }).filterNotNull().distinct().filter { it in offered }
    }

    fun cachedIcon(a: App): Drawable? = icons[a.key]
    fun icon(a: App): Drawable = icons.getOrPut(a.key) {
        try { ctx.packageManager.getActivityIcon(a.component) } catch (e: Exception) { ctx.packageManager.defaultActivityIcon }
    }

    fun launchIntent(a: App): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    companion object {
        private val icons = ConcurrentHashMap<String, Drawable>()
        fun forget(pkg: String) { icons.keys.removeAll { it.startsWith("$pkg/") } }
    }
}
