package hiero.orizuru

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import kotlin.concurrent.thread

/** Ticks for every app, for the drawer or (extra "bar") for the bar. Nothing changes until Done. */
class PickerActivity : Page() {
    private val apps by lazy { Apps(this) }
    private val forBar by lazy { intent.getBooleanExtra("bar", false) }
    private var all = emptyList<App>()
    private var ticked = mutableSetOf<String>()
    private lateinit var count: TextView

    override val scrolls = false // the list does

    private val rows = object : BaseAdapter() {
        override fun getCount() = all.size
        override fun getItem(i: Int) = all[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val row = old as? LinearLayout ?: LinearLayout(this@PickerActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
                addView(ImageView(context), LinearLayout.LayoutParams(dp(40), dp(40)))
                addView(label("", 16f, ink), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16); marginEnd = dp(8) })
                // Samsung's CheckBox is invisible on this background.
                addView(icon(R.drawable.ic_check, Ink.on(accent)).apply { setPadding(dp(5), dp(5), dp(5), dp(5)) }, LinearLayout.LayoutParams(dp(26), dp(26)))
            }
            (row.getChildAt(0) as ImageView).setImageDrawable(apps.icon(all[i]))
            (row.getChildAt(1) as TextView).text = all[i].label
            val on = all[i].key in ticked
            row.stateDescription = if (on) getString(R.string.ticked) else getString(R.string.not_ticked)
            (row.getChildAt(2) as ImageView).apply {
                imageAlpha = if (on) 255 else 0
                background = round(if (on) accent else 0, 13).apply { if (!on) setStroke(dp(2), dim) }
            }
            return row
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val list = ListView(this).apply {
            divider = null
            background = round(raised, 24)
            clipToOutline = true
            isVerticalScrollBarEnabled = false
            selector = ripple()
            adapter = rows
            setOnItemClickListener { _, _, i, _ ->
                all[i].key.let { if (!ticked.remove(it)) ticked.add(it) }
                rows.notifyDataSetChanged()
                count()
            }
        }
        val done = pill(getString(R.string.done), true) {
            val keys = all.map { it.key }
            if (forBar) bar.items = BarItems.mergeApps(bar.items, keys, ticked) else { apps.picked = Order.merge(apps.picked, keys, ticked); bar.fill(apps.picked) }
            finish()
        }
        fun ready(on: Boolean) { done.isEnabled = on; done.alpha = if (on) 1f else 0.4f }
        ready(false)
        count = label("", 14f, dim).apply { setPadding(dp(8), 0, 0, dp(14)) }
        header(if (forBar) getString(R.string.apps_on_bar) else getString(R.string.apps_in_drawer))
        page.addView(count)
        page.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(done, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) })
        val saved = state?.getStringArrayList("ticked")
        thread {
            val found = apps.load()
            found.forEach { apps.icon(it) }
            // Ticked ones first: the user's own order, or the most used for the first list.
            val own = forBar || apps.chosen
            val place = if (forBar) bar.items.mapNotNull(BarItems::appKey) else if (own) apps.picked else apps.suggested(found.map { it.component.packageName }.toSet())
            fun at(a: App) = place.indexOf(if (own) a.key else a.component.packageName)
            val start = found.filter { at(it) >= 0 }.sortedBy(::at)
            runOnUiThread {
                all = start + (found - start.toSet())
                ticked = (saved ?: start.map { it.key }).toMutableSet()
                rows.notifyDataSetChanged()
                ready(true)
                count()
            }
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        if (all.isNotEmpty()) out.putStringArrayList("ticked", ArrayList(ticked))
    }

    private fun count() { count.text = count(R.plurals.apps_chosen, ticked.size) }
}
