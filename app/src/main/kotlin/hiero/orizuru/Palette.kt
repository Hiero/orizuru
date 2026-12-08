package hiero.orizuru

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/** All colors of the app, made from one color of the wallpaper. They differ in lightness like Android's own tones, so text stays readable for every wallpaper. */
class Tones(val seed: Int) {
    private val hue = Oklab.of(seed).let { (_, a, b) -> hypot(a, b).let { c -> if (c < 0.015) null else a / c to b / c } }
    private fun tone(light: Int, strength: Double) = Oklab.color(light, (hue?.first ?: 0.0) * strength, (hue?.second ?: 0.0) * strength)

    val surface = tone(10, 0.035)
    val raised = tone(20, 0.04)
    val lifted = tone(30, 0.045)
    val track = tone(40, 0.045)
    val dim = tone(72, 0.035)
    val ink = tone(95, 0.01)
    val accent = tone(80, 0.11)
    val deep = tone(40, 0.12)

    companion object {
        /** The most colorful one. Without any color everything becomes gray. */
        fun pick(colors: List<Int>) = colors.maxByOrNull { c -> Oklab.of(c).let { (_, a, b) -> hypot(a, b) } }
    }
}

/** A way to write colors in which hue and strength stay the same when only the lightness changes. */
object Oklab {
    private fun linear(v: Int) = (v / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    private fun coded(v: Double) = ((if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055) * 255).roundToInt().coerceIn(0, 255)

    fun of(c: Int): Triple<Double, Double, Double> {
        val (r, g, b) = listOf(16, 8, 0).map { linear(c shr it and 255) }
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return Triple(0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s, 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s, 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s)
    }

    private fun rgb(light: Double, a: Double, b: Double): List<Double> {
        val l = (light + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (light - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (light - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return listOf(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s, -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s, -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)
    }

    /** [tone] is the lightness from 0 to 100 as Android counts it. A color that screens can't show gets weaker until they can. */
    fun color(tone: Int, a: Double, b: Double): Int {
        val light = cbrt(if (tone > 8) ((tone + 16) / 116.0).pow(3) else tone / 903.3)
        val shown = (20 downTo 0).map { rgb(light, a * it / 20, b * it / 20) }.firstOrNull { c -> c.all { it in -0.0005..1.0005 } } ?: rgb(light, 0.0, 0.0)
        return shown.fold(0xFF) { all, v -> all shl 8 or coded(v.coerceIn(0.0, 1.0)) }
    }
}

/** The colors in use. Always from the main screen's wallpaper, so that folding the phone doesn't change them. */
object Palette {
    private fun main(c: Context) = WallpaperManager.FLAG_SYSTEM or (Screens.of(c).lastOrNull()?.mode ?: 0)
    private var now: Tones? = null
    private val listeners = LinkedHashSet<() -> Unit>()

    fun of(c: Context): Tones = now ?: run {
        val app = c.applicationContext
        WallpaperManager.getInstance(app).addOnColorsChangedListener({ _, _ -> refresh(app) }, Handler(Looper.getMainLooper()))
        Tones(read(app)).also { now = it }
    }

    /** On the main thread. Looks again and tells everyone if the color is another one. */
    fun refresh(c: Context) {
        val before = of(c).seed
        val seed = read(c.applicationContext)
        if (seed != before) { now = Tones(seed); listeners.toList().forEach { it() } }
    }

    fun listen(l: () -> Unit) { listeners += l }
    fun forget(l: () -> Unit) { listeners -= l }

    private fun prefs(c: Context) = c.getSharedPreferences("palette", Context.MODE_PRIVATE)
    private fun colors(w: WallpaperColors?) = listOfNotNull(w?.primaryColor, w?.secondaryColor, w?.tertiaryColor).map(Color::toArgb)

    /** For the wallpaper that our own picker has just set: Samsung doesn't tell other apps the colors of it. */
    fun remember(c: Context, picture: Bitmap) {
        val seed = Tones.pick(colors(WallpaperColors.fromBitmap(picture))) ?: return
        val id = WallpaperManager.getInstance(c).getWallpaperId(main(c))
        Log.i(TAG, "wallpaper $id has the color #%06X".format(seed and 0xFFFFFF))
        prefs(c).edit().putInt("id", id).putInt("seed", seed).commit()
    }

    private fun read(c: Context): Int {
        val m = WallpaperManager.getInstance(c)
        val p = prefs(c)
        val id = m.getWallpaperId(main(c))
        if (id > 0 && p.getInt("id", 0) == id) return p.getInt("seed", 0)
        // Set by another app: what Android knows, else the phone's palette.
        val known = try { m.getWallpaperColors(main(c)) } catch (e: Exception) { Log.w(TAG, "wallpaper colors", e); null }
        return Tones.pick(colors(known)) ?: c.getColor(android.R.color.system_accent1_500)
    }
}
