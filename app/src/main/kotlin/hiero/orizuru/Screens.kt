package hiero.orizuru

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
 * The phone's screens. Android only tells the size of the one in use, so each one is remembered when it has been seen. A phone whose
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
        if (now.toSet() != before.toSet()) prefs(c).edit().putString("sizes", now.joinToString(",") { "${it.w}x${it.h}" }).apply()
    }

    fun of(c: Context) = roles(known(c), Build.MANUFACTURER.equals("samsung", true))

    /** True for a phone that folds but has only shown one of its screens so far. */
    fun incomplete(c: Context) = known(c).size < 2 && c.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
}
