package hiero.orizuru

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** The bar's items, its handle and its color. Every change counts at once, so the handle moves while its slider does. */
class EditActivity : Page() {
    private val apps by lazy { Apps(this) }
    private lateinit var rows: LinearLayout
    private lateinit var look: LinearLayout

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        look = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        header("The bar")
        group("Items, from top to bottom").apply {
            addView(rows)
            addView(LinearLayout(context).apply {
                setPadding(dp(16), dp(8), dp(16), dp(10))
                addView(pill("Add apps") { startActivity(Intent(context, PickerActivity::class.java).putExtra("bar", true)) }, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(pill("Add other items", action = ::addPart), LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginStart = dp(8) })
            })
        }
        page.addView(look)
    }

    override fun onResume() {
        super.onResume()
        showItems()
        showLook() // the number colors may have been turned on or off
    }

    private fun showItems() {
        rows.removeAllViews()
        bar.items.forEachIndexed { i, item -> rows.addView(row(i, item), LinearLayout.LayoutParams(-1, dp(ROW))) }
    }

    private fun row(i: Int, item: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        val part = Part.of(item)
        val component = BarItems.appKey(item)?.let(ComponentName::unflattenFromString)
        val info = try { component?.let { packageManager.getActivityInfo(it, 0) } } catch (e: Exception) { null }
        val name = part?.label ?: info?.loadLabel(packageManager)?.toString() ?: "Not installed"
        setPadding(dp(16), 0, dp(4), 0)
        addView(FrameLayout(context).apply {
            if (info != null) addView(ImageView(context).apply { setImageDrawable(apps.icon(App(component!!, name))) })
            else if (part != null) addView(icon(picture(part), accent), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        }, LinearLayout.LayoutParams(dp(32), dp(32)))
        val silent = part == Part.NOTICES && !Notices.allowed(context)
        if (silent) setOnClickListener { Notices.ask(context) }
        addView(texts(name, if (part?.helper == true) "Through Porter" else if (silent) "Tap to show how many" else null, if (part == null && info == null) dim else ink),
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16) })
        addView(icon(R.drawable.ic_close, dim).apply {
            setPadding(dp(13), dp(17), dp(13), dp(17))
            contentDescription = "Remove $name"
            setOnClickListener { bar.items = bar.items.filterIndexed { n, _ -> n != i }; showItems() }
        }, LinearLayout.LayoutParams(dp(48), -1))
        addView(icon(R.drawable.ic_grip, ink).apply {
            setPadding(dp(12), dp(16), dp(12), dp(16))
            contentDescription = "Move $name"
            setOnTouchListener(Mover(this, i))
        }, LinearLayout.LayoutParams(dp(48), -1))
    }

    private fun picture(p: Part) = when (p) {
        Part.CLOCK -> R.drawable.ic_clock
        Part.BATTERY -> R.drawable.ic_battery
        Part.RAM -> R.drawable.ic_ram
        Part.CPU -> R.drawable.ic_cpu
        Part.GPU -> R.drawable.ic_gpu
        Part.HEAT -> R.drawable.ic_heat
        Part.NETWORK -> R.drawable.ic_network
        Part.STORAGE -> R.drawable.ic_storage
        Part.NOTICES -> R.drawable.ic_bell
        Part.TORCH -> R.drawable.ic_torch
        Part.VOLUME -> R.drawable.ic_volume
        Part.DRAWER -> R.drawable.ic_grid
        Part.LINE -> R.drawable.ic_line
    }

    /** Moves the row with the finger; the others make room. Saved when the finger leaves. */
    private inner class Mover(private val grip: View, private val from: Int) : View.OnTouchListener {
        private var y0 = 0f
        private var to = from

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val row = grip.parent as View
            // The page can't scroll meanwhile, so the finger's way is the row's way.
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    y0 = e.rawY
                    to = from
                    scroll.requestDisallowInterceptTouchEvent(true)
                    grip.parent.requestDisallowInterceptTouchEvent(true)
                    row.background = round(lifted, 16)
                    row.translationZ = dp(6).toFloat()
                }
                MotionEvent.ACTION_MOVE -> {
                    val way = e.rawY - y0
                    row.translationY = way
                    to = (from + Math.round(way / row.height)).coerceIn(0, rows.childCount - 1)
                    for (n in 0 until rows.childCount) if (n != from)
                        rows.getChildAt(n).translationY = (if (n in (from + 1)..to) -row.height else if (n in to until from) row.height else 0).toFloat()
                }
                MotionEvent.ACTION_UP -> { if (to != from) bar.items = BarItems.move(bar.items, from, to); rows.post { showItems() } }
                MotionEvent.ACTION_CANCEL -> rows.post { showItems() }
            }
            return true
        }
    }

    private fun addPart(anchor: View) {
        val free = Part.entries.filter { it == Part.LINE || it.id !in bar.items }
        menu(anchor, free.map { p -> p.label + (if (p.helper) "  (Porter)" else "") to { bar.items = bar.items + p.id; showItems() } })
    }

    private fun slider(to: LinearLayout, n: BarPrefs.Number) =
        slider(to, n.min..n.max, bar.number(n), n.label, { "$it" + if (n == BarPrefs.Number.OPACITY) "%" else "" }) { bar.set(n, it) }

    private fun showLook() {
        look.removeAllViews()
        group("Handle", look).apply {
            choice(this, listOf(Side.LEFT to "Left edge", Side.RIGHT to "Right edge"), bar.side) { bar.side = it; showLook() }
            (BarPrefs.Number.entries - BarPrefs.Number.APPS).forEach { slider(this, it) }
        }
        group("Apps", look).apply {
            slider(this, BarPrefs.Number.APPS)
            note(this, "With more apps than this, only the apps scroll.")
        }
        group("Color", look).apply {
            swatches(this, COLORS, bar.color) { bar.color = it; showLook() }
            note(this, "A takes the color from your wallpaper.")
            row(this, R.drawable.ic_color, "Colors for the numbers", if (bar.levels.on) "On" else "Off") { startActivity(Intent(this@EditActivity, LevelsActivity::class.java)) }
        }
    }

    private companion object {
        const val ROW = 56
        val COLORS = listOf(null, 0xFF000000.toInt(), 0xFF16213A.toInt(), 0xFF5A1220.toInt(), 0xFF123B32.toInt(), 0xFF3A2358.toInt(), 0xFFF3EEE6.toInt())
    }
}
