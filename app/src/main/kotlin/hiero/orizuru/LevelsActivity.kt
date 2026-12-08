package hiero.orizuru

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.SeekBar

/** When the bar's numbers change color. */
class LevelsActivity : Page() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        show()
    }

    private fun change(l: Levels) { bar.levels = l; show() }

    private fun show() {
        val now = bar.levels
        page.removeAllViews()
        header(getString(R.string.number_colors))
        group().apply {
            switch(this, R.drawable.ic_color, getString(R.string.change_colors), getString(R.string.change_colors_more), now.on) { change(bar.levels.copy(on = it)) }
        }
        if (!now.on) return
        group(getString(R.string.first_color)).apply { swatches(this, FIRST, now.colors.first) { c -> change(bar.levels.let { it.copy(colors = c to it.colors.second) }) } }
        group(getString(R.string.second_color)).apply { swatches(this, SECOND, now.colors.second) { c -> change(bar.levels.let { it.copy(colors = it.colors.first to c) }) } }
        Level.entries.forEach { l ->
            val card = group(getString(l.label))
            val sliders = ArrayList<SeekBar>()
            for (second in listOf(false, true)) {
                val limit = now.limits(l).let { if (second) it.second else it.first }
                val color = if (second) now.colors.second else now.colors.first
                sliders += slider(card, l.min..l.max, limit, if (second) getString(R.string.second_limit) else getString(R.string.first_limit), { getString(if (l.falling) R.string.or_less else R.string.or_more, "$it${l.unit}") }, color) { v ->
                    bar.levels = bar.levels.with(l, second, v)
                    // The other limit may have moved along.
                    bar.levels.limits(l).let { (a, b) -> if (second) sliders[0].progress = a else sliders[1].progress = b }
                }
            }
        }
        page.addView(pill(getString(R.string.starting_values)) { change(Levels()) }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(24) })
    }

    private companion object {
        val FIRST = listOf(Levels.YELLOW, 0xFFFFA24D.toInt(), 0xFF7BE08A.toInt(), 0xFF73BFFF.toInt(), 0xFFFF9AD5.toInt())
        val SECOND = listOf(Levels.RED, 0xFFFF7A2F.toInt(), 0xFFFF5CC8.toInt(), 0xFFC58BFF.toInt(), 0xFF5C9DFF.toInt())
    }
}
