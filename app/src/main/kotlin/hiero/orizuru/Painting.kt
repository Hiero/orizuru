package hiero.orizuru

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A picture and what is needed to show it on a screen. [original] is its size in the file. */
class Painting private constructor(private val full: Bitmap, val original: Size) {
    val size = Size(full.width, full.height)
    val small: Bitmap = shrink(full, if (max(size.w, size.h) > 1400) 1400 else max(size.w, size.h))
    val sketch: Sketch
    private val edges: List<Bitmap>

    init {
        val tiny = shrink(full, 64)
        // Top, bottom, left, right. The last two are turned, so that all of them run from left to right.
        val n = min(8, min(size.w, size.h))
        val turned = Matrix().apply { postRotate(-90f); postScale(-1f, 1f) }
        fun line(b: Bitmap, m: Matrix?) = squash(if (m == null) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true))
        val lines = listOf(
            line(Bitmap.createBitmap(full, 0, 0, size.w, n), null), line(Bitmap.createBitmap(full, 0, size.h - n, size.w, n), null),
            line(Bitmap.createBitmap(full, 0, 0, n, size.h), turned), line(Bitmap.createBitmap(full, size.w - n, 0, n, size.h), turned))
        sketch = Sketch(size, tiny.width, tiny.height, IntArray(tiny.width * tiny.height).also { tiny.getPixels(it, 0, tiny.width, 0, 0, tiny.width, tiny.height) }, lines)
        edges = lines.mapIndexed { i, l ->
            // Few colors, so that the continued part is a soft gradient without stripes.
            val few = IntArray(8) { k -> average(l.slice(k * 8 until k * 8 + 8)) }
            if (i < 2) Bitmap.createBitmap(few, 8, 1, Bitmap.Config.ARGB_8888) else Bitmap.createBitmap(few, 1, 8, Bitmap.Config.ARGB_8888)
        }
    }

    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    /** Draws what [screen] shows, [to] times its size. Next to a picture that doesn't fill the screen its edges go on. */
    fun draw(canvas: Canvas, screen: Size, f: Framing, to: Float = 1f, bitmap: Bitmap = full) {
        val s = f.scale(size, screen) * to
        val w = size.w * s
        val h = size.h * s
        val width = screen.w * to
        val height = screen.h * to
        val r = RectF(width / 2 - f.x * w, height / 2 - f.y * h, width / 2 - f.x * w + w, height / 2 - f.y * h + h)
        canvas.drawBitmap(bitmap, null, r, smooth)
        if (r.top > 0.5f || r.bottom < height - 0.5f) {
            val soft = h * if (sketch.plain(true)) 0.01f else 0.1f
            beyond(canvas, edges[0], RectF(r.left, 0f, r.right, r.top + soft), LinearGradient(0f, r.top, 0f, r.top + soft, SOLID, CLEAR, Shader.TileMode.CLAMP))
            beyond(canvas, edges[1], RectF(r.left, r.bottom - soft, r.right, height), LinearGradient(0f, r.bottom, 0f, r.bottom - soft, SOLID, CLEAR, Shader.TileMode.CLAMP))
        }
        if (r.left > 0.5f || r.right < width - 0.5f) {
            val soft = w * if (sketch.plain(false)) 0.01f else 0.1f
            beyond(canvas, edges[2], RectF(0f, r.top, r.left + soft, r.bottom), LinearGradient(r.left, 0f, r.left + soft, 0f, SOLID, CLEAR, Shader.TileMode.CLAMP))
            beyond(canvas, edges[3], RectF(r.right - soft, r.top, width, r.bottom), LinearGradient(r.right, 0f, r.right - soft, 0f, SOLID, CLEAR, Shader.TileMode.CLAMP))
        }
    }

    private fun beyond(canvas: Canvas, edge: Bitmap, to: RectF, fade: Shader) {
        canvas.saveLayer(to, null)
        canvas.drawBitmap(edge, null, to, smooth)
        canvas.drawRect(to, Paint().apply { shader = fade; xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        canvas.restore()
    }

    /** [where] is WallpaperManager.FLAG_SYSTEM, FLAG_LOCK or both. Android's own call takes Samsung's screen number in the same argument. */
    @SuppressLint("WrongConstant", "MissingPermission")
    fun set(c: Context, screen: Screen, f: Framing, where: Int): Boolean {
        val b = Bitmap.createBitmap(screen.size.w, screen.size.h, Bitmap.Config.ARGB_8888)
        draw(Canvas(b), screen.size, f)
        return WallpaperManager.getInstance(c).setBitmap(b, null, true, where or screen.mode) != 0
    }

    companion object {
        private const val SOLID = 0xFF000000.toInt()
        private const val CLEAR = 0
        private const val PIXELS = 20_000_000

        fun load(c: Context, uri: Uri): Painting {
            var original = Size(0, 0)
            val b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
                original = Size(info.size.width, info.size.height)
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val less = sqrt(PIXELS / (info.size.width.toFloat() * info.size.height))
                if (less < 1) d.setTargetSize(max(1, (info.size.width * less).toInt()), max(1, (info.size.height * less).toInt()))
            }
            return Painting(b, original)
        }

        /** Halved again and again, so that every pixel counts. */
        private fun shrink(b: Bitmap, longest: Int): Bitmap {
            var now = b
            while (max(now.width, now.height) >= longest * 2) now = Bitmap.createScaledBitmap(now, max(1, now.width / 2), max(1, now.height / 2), true)
            val s = longest / max(now.width, now.height).toFloat()
            return if (s == 1f) now else Bitmap.createScaledBitmap(now, max(1, (now.width * s).toInt()), max(1, (now.height * s).toInt()), true)
        }

        private fun average(c: List<Int>): Int {
            fun part(shift: Int) = c.sumOf { it shr shift and 255 } / c.size shl shift
            return SOLID or part(16) or part(8) or part(0)
        }

        /** 64 colors along a strip. */
        private fun squash(strip: Bitmap): IntArray {
            val p = IntArray(strip.width * strip.height).also { strip.getPixels(it, 0, strip.width, 0, 0, strip.width, strip.height) }
            return IntArray(64) { k ->
                val a = k * strip.width / 64
                val b = max(a + 1, (k + 1) * strip.width / 64)
                average((a until b).flatMap { x -> (0 until strip.height).map { y -> p[y * strip.width + x] } })
            }
        }
    }
}
