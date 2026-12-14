package hiero.orizuru

enum class Side { LEFT, RIGHT }

data class Box(val x: Int, val y: Int, val width: Int, val height: Int)

/** The user's choices, in dp. There is one set for both screens. [handleBottom] is the distance from the screen's bottom edge. */
data class BarLayout(
    val side: Side = Side.RIGHT,
    val handleBottom: Int = 330,
    val handleLength: Int = 140,
    val barWidth: Int = 76,
    val barMargin: Int = 8,
)

/**
 * Where things go on a screen, in pixels. Everything is measured from the bottom and from the chosen side, so the thumb finds it
 * in the same place on the cover and on the inner screen.
 */
class Placement(private val width: Int, private val height: Int, private val density: Float, private val layout: BarLayout) {
    private fun px(dp: Int) = (dp * density).toInt()
    private fun fromSide(size: Int, margin: Int) = if (layout.side == Side.LEFT) margin else width - size - margin

    /**
     * The strip that reacts to touches. Android only lets an app keep 200 dp of an edge from the Back gesture.
     * Stays below the [top] inset when the screen is too short for the chosen height, as in landscape.
     */
    fun handle(top: Int = 0): Box {
        val w = px(TOUCH_WIDTH)
        val h = px(layout.handleLength.coerceIn(60, MAX_LENGTH))
        return Box(fromSide(w, 0), (height - px(layout.handleBottom) - h).coerceIn(0, height - h).coerceAtLeast(minOf(top, height - h)), w, h)
    }

    /** The bar for [content] pixels of items: centered on the handle, moved or shortened to stay between [top] and [bottom] insets. */
    fun bar(content: Int, top: Int, bottom: Int): Box {
        val margin = px(layout.barMargin)
        val first = top + margin
        val last = height - bottom - margin
        val h = content.coerceAtMost(last - first)
        val middle = handle().let { it.y + it.height / 2 }
        val w = px(layout.barWidth)
        return Box(fromSide(w, margin), (middle - h / 2).coerceIn(first, last - h), w, h)
    }

    /**
     * Height of the part of the bar that scrolls, between parts of [above] and [below] pixels that don't: at most [apps] icons of [icon]
     * pixels, less if the bar would get too tall for [BAR_HEIGHT] or for the screen between the [top] and [bottom] insets.
     * Null when not even one icon fits, as on a short screen in landscape; then the whole bar has to scroll.
     */
    fun scrolling(content: Int, above: Int, below: Int, apps: Int, icon: Int, top: Int, bottom: Int): Int? {
        val room = minOf(px(BAR_HEIGHT), height - top - bottom - 2 * px(layout.barMargin)) - above - below
        return if (room < icon) null else minOf(content, apps * icon, room)
    }

    /** The drawer for [content] pixels: as low as possible, above the [bottom] inset or the keyboard. */
    fun drawer(content: Int, top: Int, bottom: Int): Box {
        val margin = px(DRAWER_MARGIN)
        val last = height - maxOf(bottom + px(8), px(DRAWER_BOTTOM))
        val h = content.coerceAtMost(minOf(last - top - margin, px(DRAWER_HEIGHT))).coerceAtLeast(0)
        val w = px(DRAWER_WIDTH).coerceAtMost(width - 2 * margin)
        return Box(fromSide(w, margin), last - h, w, h)
    }

    /** The row of [count] favorites: low, above the [bottom] inset, in the middle of where the drawer opens. That is the middle of a narrow screen, where the icons move together if they have to. */
    fun favorites(count: Int, bottom: Int): Box {
        val margin = px(DRAWER_MARGIN)
        val room = px(DRAWER_WIDTH).coerceAtMost(width - 2 * margin)
        val w = px(count * FAVORITE).coerceAtMost(room)
        return Box(fromSide(room, margin) + (room - w) / 2, height - maxOf(bottom + px(16), px(FAVORITES_BOTTOM)) - px(FAVORITE), w, px(FAVORITE))
    }

    /** A menu of [w] x [h] pixels next to [anchor] without covering it: to its right, else to its left, else below or above. */
    fun beside(anchor: Box, w: Int, h: Int, top: Int, bottom: Int): Box {
        val gap = px(6)
        val edge = px(8)
        val right = anchor.x + anchor.width + gap
        val left = anchor.x - gap - w
        val highest = top + edge
        val lowest = maxOf(highest, height - bottom - edge - h)
        if (right + w + edge <= width) return Box(right, anchor.y.coerceIn(highest, lowest), w, h)
        if (left >= edge) return Box(left, anchor.y.coerceIn(highest, lowest), w, h)
        val x = (anchor.x + anchor.width / 2 - w / 2).coerceIn(edge, maxOf(edge, width - edge - w))
        val below = anchor.y + anchor.height + gap
        return Box(x, if (below <= lowest) below else maxOf(highest, anchor.y - gap - h), w, h)
    }

    companion object {
        const val DRAWER_WIDTH = 400
        const val DRAWER_MARGIN = 15
        const val DRAWER_BOTTOM = 32
        const val FAVORITE = 72
        const val FAVORITES_BOTTOM = 48
        /** Fits both screens, so the same rows are visible on both. */
        const val DRAWER_HEIGHT = 750
        /** Fits both screens, like the drawer. */
        const val BAR_HEIGHT = 850
        const val TOUCH_WIDTH = 18
        const val MAX_LENGTH = 200
    }
}
