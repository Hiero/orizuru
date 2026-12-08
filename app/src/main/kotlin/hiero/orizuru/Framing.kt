package hiero.orizuru

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Size(val w: Int, val h: Int)

/** What a screen shows of a picture. [zoom] 1 just fills the screen, less leaves room around it. [x] and [y] (0 to 1) are the picture's point at the screen's center. */
data class Framing(val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f) {
    fun scale(picture: Size, screen: Size) = fill(picture, screen) * zoom

    /** Never zoomed out further than the whole picture, and no gap where the picture is larger than the screen. */
    fun within(picture: Size, screen: Size): Framing {
        val z = zoom.coerceIn(least(picture, screen), MAX)
        val s = fill(picture, screen) * z
        fun keep(v: Float, half: Float) = v.coerceIn(min(half, 1 - half), max(half, 1 - half))
        return Framing(z, keep(x, screen.w / (picture.w * s) / 2), keep(y, screen.h / (picture.h * s) / 2))
    }

    /** What [other] shows when Android fills it with the middle of [screen]'s wallpaper. */
    fun followed(picture: Size, screen: Size, other: Size) = copy(zoom = scale(picture, screen) * fill(screen, other) / fill(picture, other))

    companion object {
        const val MAX = 4f
        fun fill(p: Size, s: Size) = max(s.w / p.w.toFloat(), s.h / p.h.toFloat())
        fun least(p: Size, s: Size) = min(s.w / p.w.toFloat(), s.h / p.h.toFloat()) / fill(p, s)
    }
}

/**
 * A small copy of a picture ([w] x [h] colors), to find out where its important parts are. [edges] are the colors along the top, bottom,
 * left and right edge. No recognition of things: what differs from the edges and has detail counts, a little more in the middle.
 */
class Sketch(val size: Size, private val w: Int, private val h: Int, pixels: IntArray, private val edges: List<IntArray>) {
    private val columns = DoubleArray(w)
    private val rows = DoubleArray(h)

    init {
        val c = Array(w * h) { rgb(pixels[it]) }
        fun at(x: Int, y: Int) = c[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        val rim = (0 until w).flatMap { listOf(at(it, 0), at(it, h - 1)) } + (0 until h).flatMap { listOf(at(0, it), at(w - 1, it)) }
        val usual = IntArray(3) { n -> rim.map { it[n] }.sorted()[rim.size / 2] }
        fun steps(a: IntArray, b: IntArray) = (0..2).sumOf { abs(a[it] - b[it]) }.toDouble()
        val other = DoubleArray(w * h) { i -> sqrt((0..2).sumOf { n -> (c[i][n] - usual[n]).let { it * it } }.toDouble()) }
        val detail = DoubleArray(w * h) { i -> (i % w).let { x -> (i / w).let { y -> steps(at(x + 1, y), at(x - 1, y)) + steps(at(x, y + 1), at(x, y - 1)) } } }
        val most = max(other.max(), 1.0)
        val busiest = max(detail.max(), 1.0)
        val sum = DoubleArray(w * h) { other[it] / most + detail[it] / busiest }
        val little = sum.average() / 2
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x + 0.5) / w * 2 - 1
            val dy = (y + 0.5) / h * 2 - 1
            val v = max(sum[y * w + x] - little, 0.0) * (1 - (dx * dx + dy * dy) / 4)
            columns[x] += v
            rows[y] += v
        }
    }

    /** True when the picture's two edges can be continued without a visible seam, between [from] and [to] (0 to 1) along them. */
    fun plain(vertical: Boolean, from: Float = 0f, to: Float = 1f) = (if (vertical) edges.take(2) else edges.drop(2)).all { e ->
        val a = (from * e.size).toInt().coerceIn(0, e.size - 1)
        val part = e.slice(a until ceil(to * e.size).toInt().coerceIn(a + 1, e.size)).map(::rgb)
        (0..2).all { n -> part.maxOf { it[n] } - part.minOf { it[n] } < 24 }
    }

    /** Shows as much as possible of what is important. Zooms out only for a subject that doesn't fit and with edges that can be continued. */
    fun frame(screen: Size): Framing {
        if (columns.sum() <= 0) return Framing()
        val (x0, x1) = span(columns)
        val (y0, y1) = span(rows)
        val fill = Framing.fill(size, screen)
        val needed = min(screen.w / ((x1 - x0) * ROOM * size.w), screen.h / ((y1 - y0) * ROOM * size.h)) / fill
        val tall = screen.w / size.w.toFloat() < screen.h / size.h.toFloat()
        val zoom = if (needed < 1 && (if (tall) plain(true, x0, x1) else plain(false, y0, y1))) max(needed, Framing.least(size, screen)) else 1f
        val s = fill * zoom
        return Framing(zoom, middle(columns, (x0 + x1) / 2, screen.w / (size.w * s)), middle(rows, (y0 + y1) / 2, screen.h / (size.h * s))).within(size, screen)
    }

    /** One framing for every screen. When a screen only gets the middle of the main one, its subject decides where that middle is. */
    fun frames(screens: List<Screen>): Map<Screen, Framing> {
        val main = screens.last()
        val own = screens.associateWith { frame(it.size) }
        val narrow = screens.firstOrNull { it.follows } ?: return own
        val f = own.getValue(main).copy(x = own.getValue(narrow).x, y = own.getValue(narrow).y).within(size, main.size)
        return screens.associateWith { if (it.follows) f.followed(size, main.size, it.size) else f }
    }

    private companion object {
        const val ROOM = 1.08f
        fun rgb(c: Int) = intArrayOf(c shr 16 and 255, c shr 8 and 255, c and 255)
        fun sums(m: DoubleArray) = DoubleArray(m.size + 1).also { for (i in m.indices) it[i + 1] = it[i] + m[i] }

        /** The shortest stretch with 95% of what is important. */
        fun span(m: DoubleArray): Pair<Float, Float> {
            val c = sums(m)
            if (c.last() <= 0) return 0f to 1f
            var best = 0 to m.size
            for (i in m.indices) {
                val j = (i + 1..m.size).firstOrNull { c[it] - c[i] >= 0.95 * c.last() } ?: break
                if (j - i < best.second - best.first) best = i to j
            }
            return best.first / m.size.toFloat() to best.second / m.size.toFloat()
        }

        /** Where to put the center of a window of size [view] (0 to 1): the most important parts inside, and not far from the subject's middle. */
        fun middle(m: DoubleArray, subject: Float, view: Float): Float {
            if (view >= 1) return 0.5f
            val c = sums(m)
            if (c.last() <= 0) return 0.5f
            fun upTo(p: Float): Double { val t = (p * m.size).coerceIn(0f, m.size.toFloat()); val i = min(t.toInt(), m.size - 1); return (c[i] + m[i] * (t - i)) / c.last() }
            return (0..100).map { view / 2 + (1 - view) * it / 100f }.maxBy { upTo(it + view / 2) - upTo(it - view / 2) - 0.4 * abs(it - subject) }
        }
    }
}
