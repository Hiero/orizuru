package hiero.orizuru

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView

/** A small menu beside [anchor], which stays visible. The only kind of menu in the app. */
class Menu(private val a: Activity, private val anchor: View, items: List<Pair<String, () -> Unit>>, color: Int, pressed: Int, closed: () -> Unit = {}) {
    private fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()
    private fun round() = GradientDrawable().apply { setColor(surface); cornerRadius = dp(20).toFloat() }
    private val surface = color
    private val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
    private val popup = PopupWindow(ScrollView(a).apply { background = round(); clipToOutline = true; isVerticalScrollBarEnabled = false; addView(list) }, -2, -2, true).apply {
        elevation = dp(8).toFloat()
        inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
        isOutsideTouchable = true
        setBackgroundDrawable(round())
        setOnDismissListener { closed() }
    }

    init {
        items.forEach { (label, action) ->
            list.addView(TextView(a).apply {
                text = label
                textSize = 15f
                setTextColor(Palette.of(a).ink)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), 0, dp(18), 0)
                background = StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(pressed)) }
                setOnClickListener { popup.dismiss(); action() }
            }, LinearLayout.LayoutParams(-1, dp(46)))
        }
        list.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        where().let { popup.width = it.width; popup.height = it.height; popup.showAtLocation(a.window.decorView, Gravity.TOP or Gravity.LEFT, it.x, it.y) }
    }

    private fun where(): Box {
        val at = IntArray(2).also { anchor.getLocationInWindow(it) }
        val size = a.windowManager.currentWindowMetrics.bounds
        val i = a.window.decorView.rootWindowInsets
        val bars = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val bottom = maxOf(bars.bottom, i.getInsets(WindowInsets.Type.ime()).bottom)
        return Placement(size.width(), size.height(), a.resources.displayMetrics.density, BarLayout()).beside(
            Box(at[0], at[1], anchor.width, anchor.height), list.measuredWidth, minOf(list.measuredHeight, size.height() - bars.top - bottom - dp(16)), bars.top, bottom)
    }

    /** Next to its icon again after the page moved, as when the keyboard goes away. */
    fun follow() { if (anchor.isAttachedToWindow) where().let { popup.update(it.x, it.y, it.width, it.height) } else popup.dismiss() }
}
