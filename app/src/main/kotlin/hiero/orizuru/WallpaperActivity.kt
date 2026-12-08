package hiero.orizuru

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** One picture for all screens. Each screen gets its own part of it, chosen automatically and adjustable. */
class WallpaperActivity : Page() {
    override val recolors = false // it changes the wallpaper itself
    private var uri: Uri? = null
    private var painting: Painting? = null
    private var screens = emptyList<Screen>()
    private val framings = HashMap<Screen, Framing>()
    private var where = WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
    private var busy = false
    private var setting = false
    private val views = ArrayList<View>()
    private var sharpness: TextView? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Screens.see(this)
        screens = Screens.of(this)
        show()
        where = state?.getInt("where") ?: where
        val before = state?.getParcelable("uri", Uri::class.java)
        if (before != null) load(before, screens.mapNotNull { s -> state.getFloatArray("screen ${s.label}")?.let { s to Framing(it[0], it[1], it[2]) } }.toMap())
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("where", where)
        out.putParcelable("uri", uri)
        framings.forEach { (s, f) -> out.putFloatArray("screen ${s.label}", floatArrayOf(f.zoom, f.x, f.y)) }
    }

    /** Folding may show a screen for the first time. */
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        Screens.see(this)
        val now = Screens.of(this)
        if (now == screens) return
        screens = now
        framings.clear()
        painting?.let { framings.putAll(it.sketch.frames(now)) }
        if (!setting) show()
    }

    // The system's photo page: it needs no permission for the user's pictures.
    private fun choose() = startActivityForResult(Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), PICK)

    @Deprecated("Enough for one picture")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        if (request == PICK && result == RESULT_OK) data?.data?.let { load(it, emptyMap()) }
    }

    private fun say(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun load(from: Uri, kept: Map<Screen, Framing>) {
        busy = true
        show()
        thread {
            val p = try { Painting.load(this, from) } catch (e: Exception) { Log.w(TAG, "wallpaper", e); null }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                busy = false
                if (p == null) say(getString(R.string.picture_unreadable)) else { uri = from; painting = p; framings.putAll(p.sketch.frames(screens) + kept.filterKeys { it in screens }) }
                show()
            }
        }
    }

    private fun move(s: Screen, f: Framing) {
        val p = painting ?: return
        val main = screens.last()
        if (!s.follows) framings[s] = f.within(p.size, s.size)
        // A screen that follows moves the main one.
        else framings[main] = framings.getValue(main).let { it.copy(zoom = it.zoom * f.zoom / framings.getValue(s).zoom, x = f.x, y = f.y) }.within(p.size, main.size)
        screens.filter { it.follows }.forEach { framings[it] = framings.getValue(main).followed(p.size, main.size, it.size) }
        changed()
    }

    private fun changed() {
        views.forEach { it.invalidate() }
        val p = painting ?: return
        // How much the file's own pixels are enlarged on the screen that needs it most.
        val larger = screens.maxOf { framings.getValue(it).scale(p.original, it.size) }
        sharpness?.text = if (larger > 1.5f) getString(R.string.picture_size_soft, p.original.w, p.original.h, larger) else getString(R.string.picture_size, p.original.w, p.original.h)
    }

    private fun show() {
        page.removeAllViews()
        views.clear()
        header(getString(R.string.wallpaper))
        val p = painting
        if (p == null || busy) {
            if (busy) group().apply { note(this, getString(R.string.one_moment)) }
            else group(getString(R.string.picture_for)).apply {
                // Asked before the photos, so that someone who only wants a new lock screen sees that this is the right place.
                fun option(picture: Int, title: Int, to: Int) = row(this, picture, getString(title)) { where = to; choose() }
                option(R.drawable.ic_picture, R.string.picture_for_both, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                option(R.drawable.ic_home, R.string.picture_for_home, WallpaperManager.FLAG_SYSTEM)
                option(R.drawable.ic_lock, R.string.picture_for_lock, WallpaperManager.FLAG_LOCK)
                note(this, getString(R.string.picture_for_more))
            }
            return
        }
        // All screens at the same scale, standing on the same line.
        val gap = dp(12)
        // With one screen its preview is all there is to adjust, as large as it can be while the last button stays in sight.
        val single = screens.size == 1
        val tall = if (single) (scroll.height - dp(REST)).coerceIn(dp(220), dp(460)) else dp(330)
        val scale = minOf((minOf(dp(430), resources.displayMetrics.widthPixels) - dp(32) - gap) / screens.sumOf { it.size.w }.toFloat(), tall / screens.maxOf { it.size.h }.toFloat())
        page.addView(LinearLayout(this).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            screens.forEachIndexed { i, s ->
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(Preview(context, p, s, scale).also { views += it }, LinearLayout.LayoutParams((s.size.w * scale).toInt(), (s.size.h * scale).toInt()))
                    if (screens.size > 1) addView(label(getString(s.label), 13f, dim).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
                }, LinearLayout.LayoutParams((s.size.w * scale).toInt(), -2).apply { if (i > 0) marginStart = gap })
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        page.addView(label(if (Screens.incomplete(this)) getString(R.string.adjust_incomplete) else if (screens.size == 1) getString(R.string.adjust_one)
            else if (screens.any { it.follows }) getString(R.string.adjust_together) else getString(R.string.adjust_each), 13f, dim).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        sharpness = label("", 13f, dim)
        val buttons = LinearLayout(this).apply {
            addView(pill(getString(R.string.automatic)) { framings.putAll(p.sketch.frames(screens)); changed() }, LinearLayout.LayoutParams(0, dp(44), 1f))
            addView(pill(getString(R.string.other_picture)) { choose() }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginStart = dp(8) })
        }
        if (single) {
            page.addView(sharpness?.apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
            page.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        } else group(getString(R.string.tap_what_matters)).apply {
            // The whole picture shows how the screens share it.
            val w = minOf(dp(430), resources.displayMetrics.widthPixels) - dp(64)
            val fit = minOf(w / p.size.w.toFloat(), dp(260) / p.size.h.toFloat())
            addView(Whole(context, p).also { views += it }, LinearLayout.LayoutParams((p.size.w * fit).toInt(), (p.size.h * fit).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, dp(10), 0, dp(8)) })
            addView(sharpness?.apply { setPadding(dp(18), 0, dp(18), dp(8)) })
            addView(buttons.apply { setPadding(dp(16), 0, dp(16), dp(10)) })
        }
        group(getString(R.string.use_on)).apply {
            val home = WallpaperManager.FLAG_SYSTEM
            val lock = WallpaperManager.FLAG_LOCK
            choice(this, listOf((home or lock) to getString(R.string.use_on_both), home to getString(R.string.use_on_home), lock to getString(R.string.use_on_lock)), where) { where = it; show() }
        }
        page.addView(pill(getString(R.string.set_wallpaper), true) { v -> setting = true; v.isEnabled = false; v.alpha = 0.4f; (v as TextView).text = getString(R.string.one_moment); set(p) },
            LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(20) })
        changed()
    }

    private fun set(p: Painting) {
        val chosen = framings.filterKeys { !it.follows }
        val main = screens.last()
        val to = where
        thread {
            val failed = chosen.keys.filterNot { s ->
                try { p.set(applicationContext, s, chosen.getValue(s), to) } catch (e: Exception) { Log.w(TAG, "wallpaper ${s.size}", e); false }
            }
            if (to and WallpaperManager.FLAG_SYSTEM != 0 && main !in failed) Palette.remember(applicationContext, p.small)
            runOnUiThread {
                setting = false
                Palette.refresh(this)
                if (failed.isEmpty()) { say(getString(R.string.wallpaper_set)); finish() }
                else { say(getString(R.string.wallpaper_not_set, failed.joinToString { getString(it.label) })); if (!isDestroyed) show() }
            }
        }
    }

    /** One screen, small. */
    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class Preview(c: Context, private val p: Painting, private val s: Screen, private val small: Float) : View(c) {
        private var x0 = 0f
        private var y0 = 0f
        private val pinch = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean { framings.getValue(s).let { move(s, it.copy(zoom = it.zoom * d.scaleFactor)) }; return true }
        })

        init { background = round(Color.BLACK, 16); clipToOutline = true; contentDescription = getString(s.label) }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            parent.requestDisallowInterceptTouchEvent(true)
            pinch.onTouchEvent(e)
            // The middle of all fingers, so that nothing jumps when one leaves.
            val stay = (0 until e.pointerCount).filter { e.actionMasked != MotionEvent.ACTION_POINTER_UP || it != e.actionIndex }
            val x = stay.map { e.getX(it) }.average().toFloat()
            val y = stay.map { e.getY(it) }.average().toFloat()
            if (e.actionMasked == MotionEvent.ACTION_MOVE) framings.getValue(s).let { f ->
                val k = f.scale(p.size, s.size) * small
                move(s, f.copy(x = f.x - (x - x0) / (p.size.w * k), y = f.y - (y - y0) / (p.size.h * k)))
            }
            x0 = x
            y0 = y
            return true
        }

        override fun onDraw(canvas: Canvas) = p.draw(canvas, s.size, framings.getValue(s), small, p.small)
    }

    /** The whole picture with the outlines of what both screens show. */
    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class Whole(c: Context, private val p: Painting) : View(c) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp(2).toFloat(); color = accent }
        private val picture = Paint(Paint.FILTER_BITMAP_FLAG)

        init { background = round(Color.BLACK, 12); clipToOutline = true; contentDescription = getString(R.string.whole_picture) }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                screens.filterNot { it.follows }.forEach { s -> move(s, framings.getValue(s).copy(x = e.x / width, y = e.y / height)) }
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawBitmap(p.small, null, android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat()), picture)
            screens.forEach { s ->
                val f = framings.getValue(s)
                val k = f.scale(p.size, s.size)
                val w = s.size.w / (p.size.w * k) * width / 2
                val h = s.size.h / (p.size.h * k) * height / 2
                val edge = line.strokeWidth / 2
                canvas.drawRoundRect((f.x * width - w).coerceAtLeast(edge), (f.y * height - h).coerceAtLeast(edge),
                    (f.x * width + w).coerceAtMost(width - edge), (f.y * height + h).coerceAtMost(height - edge), dp(8).toFloat(), dp(8).toFloat(), line)
            }
        }
    }

    private companion object {
        const val PICK = 1
        /** Everything on the page except the preview of a single screen, in dp. */
        const val REST = 455
    }
}
