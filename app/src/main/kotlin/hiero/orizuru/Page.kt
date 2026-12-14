package hiero.orizuru

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/** The look of all settings pages: a large title and rounded groups of rows, in the wallpaper's colors. */
abstract class Page : Activity() {
    protected val bar by lazy { BarPrefs(this) }
    protected lateinit var scroll: ScrollView
    protected lateinit var page: LinearLayout

    /** False for a page with a list that scrolls by itself. */
    protected open val scrolls = true

    protected val tones by lazy { Palette.of(this) }
    protected val ink get() = tones.ink
    protected val dim get() = tones.dim
    protected val raised get() = tones.raised
    protected val lifted get() = tones.lifted
    protected val accent get() = tones.accent
    private val onColors = { if (recolors) recreate() }

    /** False for a page that must not start again when the wallpaper changes. */
    protected open val recolors = true
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    protected fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    protected fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    /** "1 app", "5 apps" */
    protected fun count(id: Int, n: Int) = resources.getQuantityString(id, n, n)
    protected fun label(s: CharSequence, size: Float, color: Int) = TextView(this).apply { text = s; textSize = size; setTextColor(color) }
    protected fun icon(res: Int, color: Int) = ImageView(this).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(color) }
    protected fun ripple(content: Drawable? = null) =
        RippleDrawable(ColorStateList.valueOf(accent and 0xFFFFFF or (0x33 shl 24)), content, if (content == null) ColorDrawable(Color.WHITE) else null)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setBackgroundDrawable(ColorDrawable(tones.surface))
        Palette.listen(onColors)
        page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), dp(if (scrolls) 32 else 12)) }
        if (scrolls) scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(page) }
        setContentView(FrameLayout(this).apply {
            setOnApplyWindowInsetsListener { v, i ->
                i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { v.setPadding(it.left, it.top, it.right, it.bottom) }
                i
            }
            addView(if (scrolls) scroll else page, FrameLayout.LayoutParams(minOf(dp(430), resources.displayMetrics.widthPixels), -1, Gravity.CENTER_HORIZONTAL))
        })
    }

    override fun onDestroy() {
        Palette.forget(onColors)
        super.onDestroy()
    }

    protected fun menu(anchor: View, items: List<Pair<String, () -> Unit>>) { Menu(this, anchor, items, tones.track, tones.deep) }

    /** A question with Cancel and one other answer. */
    protected fun ask(title: String, more: String, yes: String, action: () -> Unit) = Dialog(this).run {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = round(raised, 28)
            setPadding(dp(24), dp(24), dp(24), dp(20))
            addView(label(title, 22f, ink))
            addView(label(more, 15f, dim), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12); bottomMargin = dp(24) })
            addView(LinearLayout(context).apply {
                addView(pill(getString(R.string.cancel)) { dismiss() }, LinearLayout.LayoutParams(0, dp(48), 1f))
                addView(pill(yes, true) { dismiss(); action() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) })
            })
        }, ViewGroup.LayoutParams(minOf(dp(360), resources.displayMetrics.widthPixels - dp(48)), -2))
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setGravity(Gravity.CENTER) // Samsung puts dialogs at the bottom edge
        show()
    }

    protected fun header(title: String, back: () -> Unit = { finish() }) {
        page.addView(icon(R.drawable.ic_back, ink).apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = ripple(round(raised, 22))
            contentDescription = getString(R.string.back)
            setOnClickListener { back() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        page.addView(label(title, 30f, ink).apply { isAccessibilityHeading = true }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(8), dp(20), dp(8), dp(4)) })
    }

    /** A rounded box for rows, with its name above it, and an [extra] button at the end of the name. */
    protected fun group(title: String? = null, to: LinearLayout = page, extra: View? = null): LinearLayout {
        val name = title?.let { label(it, 14f, accent).apply { typeface = medium; isAccessibilityHeading = true } }
        if (name != null && extra == null) to.addView(name, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(22), dp(16), dp(8)) })
        else if (name != null) to.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            addView(extra, LinearLayout.LayoutParams(dp(40), dp(40)))
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(12), dp(4), dp(4)) })
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(raised, 24)
            clipToOutline = true
            setPadding(0, dp(6), 0, dp(6))
            to.addView(this, LinearLayout.LayoutParams(-1, -2).apply { if (title == null) topMargin = dp(16) })
        }
    }

    protected fun texts(title: String, more: String?, color: Int = ink) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(title, 16f, color))
        if (more != null) addView(label(more, 13f, dim), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
    }

    private fun line(to: LinearLayout, picture: Int, title: String, more: String?) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(18), dp(10), dp(16), dp(10))
        addView(icon(picture, accent), LinearLayout.LayoutParams(dp(24), dp(24)))
        addView(texts(title, more), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(18); marginEnd = dp(12) })
        to.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    /** Without an [action] the row only tells something. */
    protected fun row(to: LinearLayout, picture: Int, title: String, more: String? = null, action: (() -> Unit)? = null) {
        val row = line(to, picture, title, more)
        if (action == null) return
        row.addView(icon(R.drawable.ic_next, dim), LinearLayout.LayoutParams(dp(20), dp(20)))
        row.background = ripple()
        row.setOnClickListener { action() }
    }

    /** The first of [pages] that this phone has. */
    protected fun open(vararg pages: Intent) { pages.firstOrNull { try { startActivity(it); true } catch (e: ActivityNotFoundException) { false } } }

    protected fun askOverlay() {
        Access.OVERLAY.trying(this)
        BarService.turn(this, true) // it starts when the user comes back with the permission
        open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
    }

    /** For pages with the bar's switch, when they are shown: the permission may be new. [show] follows once the bar runs. */
    protected fun startBar(show: () -> Unit) {
        if (BarService.running || !BarService.wanted(this)) return
        BarService.startIfWanted(this)
        page.postDelayed({ if (!isDestroyed) show() }, 400)
    }

    /** Below the row that asks for [access], once that was tried. */
    protected fun blocked(to: LinearLayout, access: Access) {
        if (access.tried(this)) row(to, R.drawable.ic_lock, getString(R.string.blocked), getString(R.string.blocked_more)) { unblock() }
    }

    protected fun unblock() { ask(getString(R.string.blocked_title), getString(R.string.blocked_steps), getString(R.string.app_info)) { open(Access.appInfo(this)) } }

    /** Opens the wiki in the browser: Orizuru itself has no internet access. */
    protected fun porterGuide() = open(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.porter_guide))))

    protected fun switch(to: LinearLayout, picture: Int, title: String, more: String?, on: Boolean, changed: (Boolean) -> Unit) {
        val row = line(to, picture, title, more)
        val knob = Toggle(this, on, accent, Ink.on(accent), dim, lifted)
        row.addView(knob, LinearLayout.LayoutParams(dp(50), dp(30)))
        row.background = ripple()
        row.stateDescription = if (on) getString(R.string.on) else getString(R.string.off)
        row.setOnClickListener { knob.turn(); row.stateDescription = if (knob.on) getString(R.string.on) else getString(R.string.off); changed(knob.on) }
    }

    protected fun note(to: LinearLayout, s: String) = to.addView(label(s, 13f, dim).apply { setPadding(dp(18), dp(2), dp(18), dp(10)) })

    protected fun pill(s: String, strong: Boolean = false, action: (View) -> Unit) = label(s, 15f, if (strong) Ink.on(accent) else ink).apply {
        typeface = medium
        gravity = Gravity.CENTER
        background = ripple(round(if (strong) accent else lifted, 26))
        setOnClickListener(action)
    }

    /** Two or more names next to each other, one of them chosen. */
    protected fun <T> choice(to: LinearLayout, options: List<Pair<T, String>>, now: T, chosen: (T) -> Unit) = to.addView(LinearLayout(this).apply {
        background = round(lifted, 22)
        options.forEach { (o, name) ->
            val on = o == now
            addView(label(name, 15f, if (on) Ink.on(accent) else ink).apply {
                typeface = medium
                gravity = Gravity.CENTER
                background = if (on) round(accent, 22) else null
                stateDescription = if (on) getString(R.string.chosen) else getString(R.string.not_chosen)
                setOnClickListener { chosen(o) }
            }, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
    }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(10), dp(16), dp(8)) })

    /** [text] is made again for every value. */
    protected fun slider(to: LinearLayout, range: IntRange, now: Int, name: String, text: (Int) -> String, color: Int = ink, changed: (Int) -> Unit): SeekBar {
        val value = label(text(now), 15f, color).apply { typeface = medium }
        to.addView(LinearLayout(this).apply {
            setPadding(dp(18), dp(10), dp(18), 0)
            addView(label(name, 15f, ink), LinearLayout.LayoutParams(0, -2, 1f))
            addView(value)
        })
        return SeekBar(this).apply {
            min = range.first
            max = range.last
            progress = now
            contentDescription = name
            stateDescription = text(now)
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(tones.track)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { value.text = text(v); stateDescription = text(v); if (user) changed(v) }
                override fun onStartTrackingTouch(s: SeekBar) = Unit
                override fun onStopTrackingTouch(s: SeekBar) = Unit
            })
            to.addView(this, LinearLayout.LayoutParams(-1, dp(40)).apply { setMargins(dp(4), 0, dp(4), dp(2)) })
        }
    }

    /** Null in [colors] is the wallpaper's color. */
    protected fun <T : Int?> swatches(to: LinearLayout, colors: List<T>, now: T, chosen: (T) -> Unit) = to.addView(LinearLayout(this).apply {
        colors.forEach { c ->
            val shown: Int = c ?: tones.surface
            addView(label(if (now == c) "✓" else if (c == null) "A" else "", 16f, Ink.on(shown)).apply {
                gravity = Gravity.CENTER
                contentDescription = if (c == null) getString(R.string.color_wallpaper) else "#%06X".format(shown and 0xFFFFFF)
                stateDescription = if (now == c) getString(R.string.chosen) else getString(R.string.not_chosen)
                background = round(shown, 20).apply { if (now == c) setStroke(dp(3), accent) else setStroke(dp(1), dim) }
                setOnClickListener { chosen(c) }
            }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) })
        }
    }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(10), dp(6), dp(10)) })
}

/** An on / off switch in our colors. The row around it takes the touches. */
@SuppressLint("ViewConstructor")
private class Toggle(c: Context, var on: Boolean, private val track: Int, private val knob: Int, private val offKnob: Int, private val offTrack: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var at = if (on) 1f else 0f

    fun turn() {
        on = !on
        ValueAnimator.ofFloat(at, if (on) 1f else 0f).apply { duration = 160; addUpdateListener { at = it.animatedValue as Float; invalidate() } }.start()
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        p.color = Ink.mix(offTrack, track, at)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, p)
        p.color = Ink.mix(offKnob, knob, at)
        canvas.drawCircle(h / 2 + (width - h) * at, h / 2, h * (0.28f + 0.1f * at), p)
    }
}
