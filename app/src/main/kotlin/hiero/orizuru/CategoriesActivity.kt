package hiero.orizuru

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import kotlin.concurrent.thread

/** The drawer's categories and what the first one shows. */
class CategoriesActivity : Page() {
    private val apps by lazy { Apps(this) }

    override fun onResume() {
        super.onResume()
        show()
    }

    private fun show() {
        val now = apps.categories
        page.removeAllViews()
        header(getString(R.string.categories))
        group().apply {
            if (now.own.isNotEmpty()) now.tags.forEachIndexed { i, c ->
                row(this, c.sign?.picture ?: R.drawable.ic_tag, now.label(context, i), count(R.plurals.apps, now.shown(i, apps.picked).size)) { startActivity(CategoryActivity.edit(context, i)) }
            }
            row(this, R.drawable.ic_add, getString(R.string.category_new), if (now.own.isEmpty()) getString(R.string.category_new_more) else null) { startActivity(CategoryActivity.new(context)) }
        }
        if (now.own.isEmpty()) return
        group(getString(R.string.category_first)).apply {
            switch(this, R.drawable.ic_grid, getString(R.string.category_filter), getString(if (now.filter) R.string.category_filter_on else R.string.category_filter_off), now.filter) {
                apps.categories = apps.categories.copy(filter = it)
                page.postDelayed({ if (!isDestroyed) show() }, 200) // after the switch has moved
            }
        }
        group().apply { note(this, getString(R.string.category_hint)) }
    }
}

/** The name, the picture and the apps of one category, or of a new one. Nothing changes until Done. */
class CategoryActivity : Page() {
    private val apps by lazy { Apps(this) }
    private val index by lazy { intent.getIntExtra("tag", NEW) }
    private var sign: Sign? = null
    private lateinit var name: EditText
    private lateinit var signs: LinearLayout
    /** Null for the first category, which holds the apps without one. */
    private var chosen: MutableSet<String>? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val all = apps.categories
        if (index > all.own.size) return finish()
        val now = all.tags.getOrNull(index)
        sign = if (state != null) Sign.of(state.getString("sign", "")) else now?.sign
        header(getString(if (index == NEW) R.string.category_new else R.string.category))
        val done = pill(getString(R.string.done), true) { save() }
        fun ready() { done.isEnabled = index == 0 || name.text.isNotBlank(); done.alpha = if (done.isEnabled) 1f else 0.4f }
        name = EditText(this).apply {
            setText(state?.getString("name") ?: now?.name.orEmpty())
            setSelection(text.length)
            // The first one has a name of its own when this is empty.
            hint = if (index == 0) all.copy(first = Category()).label(context, 0) else getString(R.string.category_name_hint)
            textSize = 16f
            setTextColor(ink)
            setHintTextColor(dim)
            textCursorDrawable?.setTint(accent)
            background = null
            setPadding(dp(18), dp(12), dp(18), dp(12))
            filters = arrayOf(InputFilter.LengthFilter(Categories.LONGEST))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable?) = ready()
            })
        }
        group(getString(R.string.category_name)).addView(name, LinearLayout.LayoutParams(-1, -2))
        signs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(6), dp(10), dp(6)) }
        group(getString(R.string.category_shown_as)).addView(signs)
        showSigns()
        if (index != 0) {
            chosen = (state?.getStringArrayList("apps") ?: if (index == NEW) listOfNotNull(intent.getStringExtra("app")) else all.own[index - 1].apps).toMutableSet()
            val swap = icon(R.drawable.ic_grid, ink).apply { setPadding(dp(9), dp(9), dp(9), dp(9)); background = ripple(round(raised, 20)) }
            showApps(all, group(getString(R.string.category_apps), extra = swap), swap)
        }
        ready()
        page.addView(done, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(24) })
        if (index > 0) page.addView(pill(getString(R.string.category_delete)) {
            ask(getString(R.string.category_delete_question, all.label(this, index)), getString(if (all.filter) R.string.category_delete_filter else R.string.category_delete_more, all.label(this, 0)), getString(R.string.delete)) {
                apps.categories = apps.categories.remove(index)
                finish()
            }
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
        if (index == NEW && state == null) { name.requestFocus(); window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE) }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        if (!::name.isInitialized) return
        out.putString("name", name.text.toString())
        out.putString("sign", sign?.id.orEmpty())
        chosen?.let { out.putStringArrayList("apps", ArrayList(it)) }
    }

    private fun save() {
        val now = apps.categories
        val named = if (index != NEW) now.change(index, name.text.toString(), sign) else now.add(name.text.toString(), sign)
        val tag = if (index != NEW) index else named.own.size
        apps.categories = chosen?.let { named.choose(tag, it, apps.picked) } ?: named
        finish()
    }

    /** The drawer's apps in its order, with a tick for the ones in this category, as a list or as tiles. An app from another category moves here. */
    private fun showApps(all: Categories, to: LinearLayout, swap: ImageView) {
        val picked = apps.picked
        if (picked.isEmpty()) { swap.visibility = View.GONE; return note(to, getString(R.string.category_no_apps)) }
        thread {
            val found = apps.load().associateBy { it.key }
            val list = picked.mapNotNull(found::get)
            list.forEach { apps.icon(it) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                fun draw() {
                    to.removeAllViews()
                    swap.setImageResource(if (apps.tiles) R.drawable.ic_list else R.drawable.ic_grid)
                    swap.contentDescription = getString(if (apps.tiles) R.string.show_list else R.string.show_tiles)
                    if (apps.tiles) list.chunked(TILES).forEach { line ->
                        to.addView(LinearLayout(this).apply {
                            setPadding(dp(8), 0, dp(8), 0)
                            line.forEach { addView(tile(it, all), LinearLayout.LayoutParams(0, dp(94), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }) }
                            repeat(TILES - line.size) { addView(View(context), LinearLayout.LayoutParams(0, 0, 1f)) }
                        }, LinearLayout.LayoutParams(-1, -2))
                    } else list.forEach { to.addView(line(it, all), LinearLayout.LayoutParams(-1, -2)) }
                }
                swap.setOnClickListener { apps.tiles = !apps.tiles; draw() }
                draw()
            }
        }
    }

    private fun tick(padding: Int) = icon(R.drawable.ic_check, Ink.on(accent)).apply { setPadding(dp(padding), dp(padding), dp(padding), dp(padding)) }

    /** Shows whether [app] is ticked on [tick], and on [cell] for a tile; a tap changes it. */
    private fun ticking(app: App, cell: View, tick: ImageView, tile: Boolean) {
        fun paint() {
            val on = app.key in chosen!!
            tick.imageAlpha = if (on) 255 else 0
            // An empty circle on every tile would cover the icons.
            tick.background = round(if (on) accent else 0, 13).apply { if (!on && !tile) setStroke(dp(2), dim) }
            if (tile) cell.background = ripple(if (on) round(lifted, 18) else null)
            cell.stateDescription = getString(if (on) R.string.ticked else R.string.not_ticked)
        }
        paint()
        cell.setOnClickListener { chosen!!.let { if (!it.remove(app.key)) it.add(app.key) }; paint() }
    }

    private fun other(app: App, all: Categories) = all.of(app.key).takeIf { it != 0 && it != index }?.let { getString(R.string.category_now_in, all.label(this, it)) }

    private fun line(app: App, all: Categories): View {
        val tick = tick(5)
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = ripple()
            addView(ImageView(context).apply { setImageDrawable(apps.icon(app)) }, LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(texts(app.label, other(app, all)), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16); marginEnd = dp(8) })
            addView(tick, LinearLayout.LayoutParams(dp(26), dp(26)))
            ticking(app, this, tick, false)
        }
    }

    /** Like the drawer's icons. The other category only for screen readers: there is no room for it. */
    private fun tile(app: App, all: Categories): View {
        val tick = tick(4)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            contentDescription = listOfNotNull(app.label, other(app, all)).joinToString(", ")
            addView(FrameLayout(context).apply {
                addView(ImageView(context).apply { setImageDrawable(apps.icon(app)) }, FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER))
                addView(tick, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.END))
            }, LinearLayout.LayoutParams(dp(62), dp(56)))
            addView(label(app.label, 12f, ink).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(4), dp(3), dp(4), 0)
            }, LinearLayout.LayoutParams(-1, -2))
            ticking(app, this, tick, true)
        }
    }

    /** The name, or one of the pictures instead of it. */
    private fun showSigns() {
        signs.removeAllViews()
        (listOf<Sign?>(null) + Sign.entries).chunked(COLUMNS).forEach { line ->
            signs.addView(LinearLayout(this).apply {
                line.forEach { s ->
                    val on = s == sign
                    val color = if (on) Ink.on(accent) else ink
                    addView(FrameLayout(context).apply {
                        background = round(if (on) accent else 0, 14)
                        contentDescription = getString(s?.label ?: R.string.category_name)
                        stateDescription = getString(if (on) R.string.chosen else R.string.not_chosen)
                        if (s == null) addView(label("Abc", 15f, color), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                        else addView(icon(s.picture, color), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
                        setOnClickListener { sign = s; showSigns() }
                    }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                }
            }, LinearLayout.LayoutParams(-1, -2))
        }
    }

    companion object {
        private const val NEW = -1
        private const val COLUMNS = 7
        private const val TILES = 4
        fun edit(c: Context, index: Int): Intent = Intent(c, CategoryActivity::class.java).putExtra("tag", index)
        /** [app] moves into the new category. */
        fun new(c: Context, app: String? = null): Intent = Intent(c, CategoryActivity::class.java).putExtra("app", app)
    }
}
