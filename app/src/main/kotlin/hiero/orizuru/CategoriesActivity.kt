package hiero.orizuru

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout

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

/** The name and the picture of one category, or of a new one. Nothing changes until Done. */
class CategoryActivity : Page() {
    private val apps by lazy { Apps(this) }
    private val index by lazy { intent.getIntExtra("tag", NEW) }
    private var sign: Sign? = null
    private lateinit var name: EditText
    private lateinit var signs: LinearLayout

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
    }

    private fun save() {
        val now = apps.categories
        apps.categories = if (index != NEW) now.change(index, name.text.toString(), sign)
            else now.add(name.text.toString(), sign).let { c -> intent.getStringExtra("app")?.let { c.put(it, c.own.size) } ?: c }
        finish()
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
        fun edit(c: Context, index: Int): Intent = Intent(c, CategoryActivity::class.java).putExtra("tag", index)
        /** [app] moves into the new category. */
        fun new(c: Context, app: String? = null): Intent = Intent(c, CategoryActivity::class.java).putExtra("app", app)
    }
}
