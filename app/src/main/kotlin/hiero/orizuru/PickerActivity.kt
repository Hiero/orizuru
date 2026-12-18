package hiero.orizuru

import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** Ticks for every app, as a list or as tiles, for the drawer or (extra "bar" or "favorites") for the bar or the home screen.
 * With the extra "sideways" for the one app a swipe opens: at most one tick. Nothing changes until Done. */
class PickerActivity : Page() {
    private val apps by lazy { Apps(this) }
    private val forBar by lazy { intent.getBooleanExtra("bar", false) }
    private val forFavorites by lazy { intent.getBooleanExtra("favorites", false) }
    private val forSideways by lazy { intent.getBooleanExtra("sideways", false) }
    private var all = emptyList<App>()
    private var ticked = mutableSetOf<String>()
    private lateinit var count: TextView
    private lateinit var list: GridView
    private lateinit var swap: ImageView

    override val scrolls = false // the list does

    private val rows = object : BaseAdapter() {
        override fun getCount() = all.size
        override fun getItem(i: Int) = all[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val cell = old ?: if (apps.tiles) tile() else line()
            val on = all[i].key in ticked
            cell.findViewById<ImageView>(R.id.picker_icon).setImageDrawable(apps.icon(all[i]))
            cell.findViewById<TextView>(R.id.picker_name).text = all[i].label
            cell.stateDescription = if (on) getString(R.string.ticked) else getString(R.string.not_ticked)
            cell.findViewById<ImageView>(R.id.picker_tick).apply {
                imageAlpha = if (on) 255 else 0
                // An empty circle on every tile would cover the icons.
                background = round(if (on) accent else 0, 13).apply { if (!on && !apps.tiles) setStroke(dp(2), dim) }
            }
            if (apps.tiles) cell.background = if (on) round(lifted, 18) else null
            return cell
        }
    }

    // Samsung's CheckBox is invisible on this background.
    private fun tick(padding: Int) = icon(R.drawable.ic_check, Ink.on(accent)).apply { id = R.id.picker_tick; setPadding(dp(padding), dp(padding), dp(padding), dp(padding)) }

    private fun line() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(10), dp(16), dp(10))
        addView(ImageView(context).apply { id = R.id.picker_icon }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label("", 16f, ink).apply { id = R.id.picker_name }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16); marginEnd = dp(8) })
        addView(tick(5), LinearLayout.LayoutParams(dp(26), dp(26)))
    }

    /** Like the drawer's icons. */
    private fun tile() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        layoutParams = AbsListView.LayoutParams(-1, dp(94))
        addView(FrameLayout(context).apply {
            addView(ImageView(context).apply { id = R.id.picker_icon }, FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER))
            addView(tick(4), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.END))
        }, LinearLayout.LayoutParams(dp(62), dp(56)))
        addView(label("", 12f, ink).apply {
            id = R.id.picker_name
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(3), dp(4), 0)
        }, LinearLayout.LayoutParams(-1, -2))
    }

    /** One grid for both: the list is a grid with one column. */
    private fun arrange() {
        val first = list.firstVisiblePosition
        val edge = dp(if (apps.tiles) 8 else 0)
        list.numColumns = if (apps.tiles) 4 else 1
        list.setPadding(edge, edge, edge, edge)
        list.horizontalSpacing = edge / 2
        list.verticalSpacing = edge / 2
        list.adapter = rows // also forgets the old kind of cells
        list.setSelection(first)
        swap.setImageResource(if (apps.tiles) R.drawable.ic_list else R.drawable.ic_grid)
        swap.contentDescription = getString(if (apps.tiles) R.string.show_list else R.string.show_tiles)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        list = GridView(this).apply {
            clipToPadding = false
            isDrawSelectorOnTop = true // the ticked tiles have a background
            background = round(raised, 24)
            clipToOutline = true
            isVerticalScrollBarEnabled = false
            selector = ripple()
            setOnItemClickListener { _, _, i, _ ->
                val key = all[i].key
                if (!ticked.remove(key)) {
                    if (forFavorites && ticked.size >= Favorites.MOST) {
                        Toast.makeText(context, getString(R.string.favorites_full, Favorites.MOST), Toast.LENGTH_SHORT).show()
                        return@setOnItemClickListener
                    }
                    if (forSideways) ticked.clear()
                    ticked.add(key)
                }
                rows.notifyDataSetChanged()
                count()
            }
        }
        val done = pill(getString(R.string.done), true) {
            val keys = all.map { it.key }
            if (forSideways) apps.sideways = ticked.firstOrNull()
            else if (forFavorites) apps.favorites = apps.favorites.let { it.copy(keys = Order.merge(it.keys, keys, ticked).take(Favorites.MOST)) }
            else if (forBar) bar.items = BarItems.mergeApps(bar.items, keys, ticked) else { apps.picked = Order.merge(apps.picked, keys, ticked); bar.fill(apps.picked) }
            finish()
        }
        fun ready(on: Boolean) { done.isEnabled = on; done.alpha = if (on) 1f else 0.4f }
        ready(false)
        count = label("", 14f, dim).apply { setPadding(dp(8), 0, 0, 0) }
        swap = icon(R.drawable.ic_grid, ink).apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = ripple(round(raised, 22))
            setOnClickListener { apps.tiles = !apps.tiles; arrange() }
        }
        arrange()
        header(if (forSideways) getString(R.string.sideways) else if (forFavorites) getString(R.string.favorites) else if (forBar) getString(R.string.apps_on_bar) else getString(R.string.apps_in_drawer))
        page.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(count, LinearLayout.LayoutParams(0, -2, 1f))
            addView(swap, LinearLayout.LayoutParams(dp(44), dp(44)))
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        page.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(done, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) })
        val saved = state?.getStringArrayList("ticked")
        thread {
            val found = apps.load()
            found.forEach { apps.icon(it) }
            // Ticked ones first: the user's own order, or the most used for the first list.
            val own = forSideways || forFavorites || forBar || apps.chosen
            val place = if (forSideways) listOfNotNull(apps.sideways) else if (forFavorites) apps.favorites.keys else if (forBar) bar.items.mapNotNull(BarItems::appKey) else if (own) apps.picked else apps.suggested(found.map { it.component.packageName }.toSet())
            fun at(a: App) = place.indexOf(if (own) a.key else a.component.packageName)
            val start = found.filter { at(it) >= 0 }.sortedBy(::at)
            runOnUiThread {
                all = start + (found - start.toSet())
                ticked = (saved ?: start.map { it.key }).toMutableSet()
                arrange() // only telling the grid about them leaves the first row too high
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
