package hiero.orizuru

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs

/**
 * A screen for the wallpaper. [mode] is Samsung's number for it, 0 elsewhere. [follows] means that Android cuts this screen's wallpaper
 * out of the middle of the main one by itself, because only Samsung keeps one wallpaper per screen.
 */
data class Screen(val label: Int, val size: Size, val mode: Int = 0, val follows: Boolean = false)

/**
 * The phone's screens. Each one is remembered when it has been seen, and a foldable's other one may be known before ([hidden]). A phone whose
 * main display has had two different shapes is a foldable; all others have one screen.
 */
object Screens {
    private const val COVER = 16
    private const val INNER = 4

    private fun Size.area() = w.toLong() * h
    private fun Size.shape() = w / h.toFloat()

    /** The same shape in another size is the same screen with another resolution. */
    fun add(known: List<Size>, seen: Size) = known.filter { abs(it.shape() / seen.shape() - 1) > 0.02f } + seen

    /** The main screen is the last one. Of three or more, only the smallest and the largest count. */
    fun roles(known: List<Size>, samsung: Boolean): List<Screen> {
        if (known.size < 2) return known.map { Screen(R.string.screen, it) }
        return listOf(Screen(R.string.cover_screen, known.minBy { it.area() }, if (samsung) COVER else 0, !samsung),
            Screen(R.string.inner_screen, known.maxBy { it.area() }, if (samsung) INNER else 0))
    }

    private fun prefs(c: Context) = c.getSharedPreferences("screens", Context.MODE_PRIVATE)
    private fun known(c: Context) = prefs(c).getString("sizes", "")!!.split(",").mapNotNull { s ->
        s.split("x").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 && it.all { n -> n > 0 } }?.let { (w, h) -> Size(w, h) }
    }

    /** Remembers the screen that [c], an activity or a window context, is on. */
    fun see(c: Context) {
        val display = c.display
        if (display.displayId != Display.DEFAULT_DISPLAY) return
        val b = c.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val turned = display.rotation == Surface.ROTATION_90 || display.rotation == Surface.ROTATION_270
        val before = known(c)
        val now = add(before, if (turned) Size(b.height(), b.width()) else Size(b.width(), b.height()))
        val other = if (now.size < 2 && folds(c)) hidden(c, display)?.takeIf { usable(now.last(), it) } else null
        val all = other?.let { add(listOf(it), now.last()) } ?: now
        if (all.toSet() != before.toSet()) prefs(c).edit().putString("sizes", all.joinToString(",") { "${it.w}x${it.h}" }).apply()
    }

    /**
     * The built-in display that is off while the phone is folded or open. Android lists it for this category, which is not documented, and some
     * phones may not; then the screen is learned when it is used. Other built-in displays have the same name, a monitor has its own.
     */
    private fun hidden(c: Context, main: Display): Size? = try {
        c.getSystemService(DisplayManager::class.java).getDisplays("android.hardware.display.category.ALL_INCLUDING_DISABLED")
            .firstOrNull { it.displayId != main.displayId && it.name == main.name }?.mode?.let { Size(it.physicalWidth, it.physicalHeight) }
    } catch (e: RuntimeException) { Log.w(TAG, "other display", e); null }

    /** Not the small outer display of a phone that folds to a square: it has no home screen of ours. */
    fun usable(seen: Size, other: Size) = minOf(seen.longest(), other.longest()) >= 0.7f * maxOf(seen.longest(), other.longest())
    private fun Size.longest() = maxOf(w, h)

    private fun folds(c: Context) = c.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)

    fun of(c: Context) = roles(known(c), Build.MANUFACTURER.equals("samsung", true))

    /** True for a phone that folds but has only shown one of its screens so far. */
    fun incomplete(c: Context) = known(c).size < 2 && folds(c)
}
