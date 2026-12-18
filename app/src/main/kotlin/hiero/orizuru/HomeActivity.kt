package hiero.orizuru

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.Log
import android.view.DragEvent
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The wallpaper and nothing else, unless the user wants a few favorites on it. Swiping up shows the drawer with the picked apps. Folding the phone doesn't restart this
 * activity, so an open drawer keeps its search text and scroll position.
 */
class HomeActivity : Activity() {
    private val apps by lazy { Apps(this) }
    private val worker = Executors.newSingleThreadExecutor()
    private var all = emptyList<App>()
    private val bar by lazy { BarPrefs(this) }
    private val layout get() = bar.layout

    private lateinit var root: Root
    private lateinit var drawer: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var gestures: GestureDetector
    private var resumed = false
    private lateinit var scroll: ScrollView
    private lateinit var grid: GridLayout
    private lateinit var empty: TextView
    private lateinit var search: EditText
    private lateinit var tags: LinearLayout
    private lateinit var tagRow: HorizontalScrollView
    private var current = 0
    private var insetTop = 0
    private var insetBottom = 0

    private val tones by lazy { Palette.of(this) }
    private val surface get() = tones.surface
    private val raised get() = tones.raised
    private val ink get() = tones.ink
    private val dim get() = tones.dim
    private val accent get() = tones.deep
    private val onColors = { recreate() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private val isOpen get() = drawer.visibility == View.VISIBLE

    private val onPicked = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == "picked" || key == "categories") show() else if (key == "favorites") fillDock() }
    private val onScreen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = if (i.action == Intent.ACTION_SCREEN_OFF) { Unlock.waiting = true; showDock() } else seen(true)
    }
    private val onPackages = object : LauncherApps.Callback() {
        private fun changed(pkg: String) { Apps.forget(pkg); load() }
        override fun onPackageRemoved(pkg: String, user: UserHandle) = changed(pkg)
        override fun onPackageAdded(pkg: String, user: UserHandle) = changed(pkg)
        override fun onPackageChanged(pkg: String, user: UserHandle) = changed(pkg)
        override fun onPackagesAvailable(pkgs: Array<out String>, user: UserHandle, replacing: Boolean) = load()
        override fun onPackagesUnavailable(pkgs: Array<out String>, user: UserHandle, replacing: Boolean) = load()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setDecorFitsSystemWindows(false)
        // The space around the camera stays part of the screen when the status bar is hidden.
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        build()
        hideStatusBar()
        gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private var used = false
            private var closing = false
            override fun onDown(e: MotionEvent): Boolean { used = false; return true }
            override fun onScroll(from: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
                val up = (from ?: return false).rawY - e.rawY
                val side = abs(e.rawX - from.rawX)
                if (!used && !isOpen && side > dp(56) && side > 2 * abs(up)) { used = true; sideways() }
                if (!used && up > dp(40) && !isOpen) { used = true; open() }
                if (!used && up < -dp(40)) { used = true; if (isOpen) close() else Notices.open(this@HomeActivity) }
                return true
            }
            override fun onSingleTapUp(e: MotionEvent): Boolean { closing = isOpen; if (isOpen) close(); return true }
            // When the second finger leaves, so that a tap and a swipe don't count. Nor does a tap that closed the drawer.
            override fun onDoubleTapEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { x = e.rawX; y = e.rawY }
                val still = abs(e.rawX - x) < dp(16) && abs(e.rawY - y) < dp(16) && e.eventTime - e.downTime < ViewConfiguration.getLongPressTimeout()
                if (e.actionMasked == MotionEvent.ACTION_UP && still && !closing && !isOpen) lock()
                return true
            }
            private var x = 0f
            private var y = 0f
            override fun onLongPress(e: MotionEvent) { if (!isOpen) homeOptions(e.x, e.y) }
        })
        root.setOnTouchListener { _, e -> gestures.onTouchEvent(e) }
        root.setOnApplyWindowInsetsListener { _, i ->
            val bars = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            insetTop = bars.top
            insetBottom = maxOf(bars.bottom, i.getInsets(WindowInsets.Type.ime()).bottom)
            place()
            i
        }
        Palette.listen(onColors)
        registerReceiver(onScreen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }, RECEIVER_NOT_EXPORTED)
        apps.prefs.registerOnSharedPreferenceChangeListener(onPicked)
        getSystemService(LauncherApps::class.java).registerCallback(onPackages, Handler(Looper.getMainLooper()))
        load()
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        BarService.startIfWanted(this)
        Screens.see(this)
        Palette.refresh(this) // another app may have set a wallpaper
        place() // the side may have changed
        resumed = true
        root.removeCallbacks(rest)
        if (apps.tapsLock) Helper.connect(this) else Helper.disconnect(this)
        seen()
        if (BarService.failing(this)) Toast.makeText(this, getString(R.string.bar_failed), Toast.LENGTH_LONG).show()
    }

    override fun onPause() {
        resumed = false
        root.postDelayed(rest, 30_000)
        super.onPause()
    }

    private val scope = MainScope()

    /** The helper needs a moment to start, so it stays for short visits to other apps. */
    private val rest = Runnable { Helper.disconnect(this) }

    private fun sideways() {
        val to = apps.sideways?.let(ComponentName::unflattenFromString) ?: return
        open(apps.launchIntent(App(to, "")))
    }

    private fun lock() {
        if (apps.tapsLock) scope.launch { if (!Helper.lock()) Toast.makeText(this@HomeActivity, getString(R.string.taps_failed), Toast.LENGTH_LONG).show() }
    }

    /** Only here: other apps keep theirs. A swipe down from the top edge shows it for a moment. */
    private fun hideStatusBar() = window.insetsController?.run {
        systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsets.Type.statusBars())
    }

    override fun onWindowFocusChanged(on: Boolean) {
        super.onWindowFocusChanged(on)
        if (on) { hideStatusBar(); seen() } // the focus comes when the lock screen has gone
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Home closes the drawer; the bar's drawer button opens it. */
    private fun handle(intent: Intent) = if (intent.getBooleanExtra("drawer", false)) open() else close()

    @Deprecated("Still what Android calls for this target version")
    override fun onBackPressed() { if (search.text.isNotEmpty()) search.setText("") else close() }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        Screens.see(this)
        root.requestApplyInsets()
        root.post { place() }
    }

    override fun onDestroy() {
        Palette.forget(onColors)
        unregisterReceiver(onScreen)
        root.removeCallbacks(rest)
        Helper.disconnect(this)
        scope.cancel()
        dock.removeCallbacks(fade)
        apps.prefs.unregisterOnSharedPreferenceChangeListener(onPicked)
        getSystemService(LauncherApps::class.java).unregisterCallback(onPackages)
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun build() {
        grid = GridLayout(this).apply { columnCount = COLUMNS }
        empty = TextView(this).apply { textSize = 14f; setTextColor(dim); gravity = Gravity.CENTER; setPadding(dp(16), dp(32), dp(16), dp(32)) }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(empty, LinearLayout.LayoutParams(-1, -2)); addView(grid) })
        }
        search = object : EditText(this) {
            // Text fields otherwise catch the icon being moved.
            override fun onDragEvent(e: DragEvent) = false
        }.apply {
            hint = getString(R.string.search)
            textSize = 15f
            setTextColor(ink)
            setHintTextColor(dim)
            textCursorDrawable?.setTint(tones.accent)
            background = round(raised, 22)
            setPadding(dp(18), 0, dp(18), 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setOnEditorActionListener { _, _, _ -> if (text.isNotBlank()) results().firstOrNull()?.let(::launch); true }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable?) { scroll.scrollTo(0, 0); show() }
            })
        }
        tags = LinearLayout(this)
        tagRow = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; visibility = View.GONE; addView(tags) }
        drawer = Drawer().apply {
            orientation = LinearLayout.VERTICAL
            background = round(surface, 28)
            isClickable = true // taps between icons don't close it
            isFocusableInTouchMode = true // or the search field takes the focus by itself
            setPadding(dp(PADDING), dp(PADDING), dp(PADDING), dp(PADDING))
            visibility = View.GONE
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(tagRow, LinearLayout.LayoutParams(-1, dp(TAGS)).apply { topMargin = dp(GAP) })
            addView(search, LinearLayout.LayoutParams(-1, dp(SEARCH)).apply { topMargin = dp(GAP) })
        }
        dock = LinearLayout(this).apply { visibility = View.GONE }
        root = Root().apply { addView(dock); addView(drawer); setOnDragListener { _, e -> onDrag(e) } }
        setContentView(root)
    }

    /** The same size and distance from the bottom and the side on both screens. Only the room above it can shorten it. */
    private fun place() {
        val rows = (grid.childCount + COLUMNS - 1) / COLUMNS
        val content = if (grid.childCount == 0) dp(CELL) else rows * dp(CELL)
        val size = windowManager.currentWindowMetrics.bounds
        val b = Placement(size.width(), size.height(), resources.displayMetrics.density, layout)
            .drawer(content + dp(2 * PADDING + SEARCH + GAP + if (tagRow.visibility == View.VISIBLE) TAGS + GAP else 0), insetTop, insetBottom)
        drawer.layoutParams = FrameLayout.LayoutParams(b.width, b.height, Gravity.TOP or Gravity.LEFT).apply { leftMargin = b.x; topMargin = b.y }
        // On a screen narrower than the drawer the columns move together.
        val width = (b.width - dp(2 * PADDING)) / COLUMNS
        cells().forEach { c -> if (c.layoutParams.width != width) c.layoutParams = c.layoutParams.also { it.width = width } }
        val f = Placement(size.width(), size.height(), resources.displayMetrics.density, layout).favorites(dock.childCount, insetBottom)
        dock.layoutParams = FrameLayout.LayoutParams(f.width, f.height, Gravity.TOP or Gravity.LEFT).apply { leftMargin = f.x; topMargin = f.y }
        if (menu != null) drawer.post { menu?.follow() }
    }

    private fun open() {
        if (isOpen) return
        scroll.scrollTo(0, 0)
        drawer.visibility = View.VISIBLE
        showDock()
        drawer.requestFocus()
        drawer.alpha = 0f
        drawer.translationY = dp(40).toFloat()
        drawer.animate().alpha(1f).translationY(0f).setDuration(140).start()
    }

    private fun close() {
        if (!isOpen) return
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(search.windowToken, 0)
        drawer.animate().cancel()
        drawer.visibility = View.GONE
        showDock()
        current = 0
        search.setText("") // also shows the first category again
    }

    private fun load() {
        if (worker.isShutdown) return
        worker.execute {
            val list = apps.load()
            runOnUiThread { all = list; show(); fillDock() }
        }
    }

    // The favorites on the home screen.

    private fun fillDock() {
        val byKey = all.associateBy { it.key }
        dock.removeAllViews()
        apps.favorites.keys.mapNotNull { byKey[it] }.forEach { app ->
            dock.addView(FrameLayout(this).apply {
                val icon = ImageView(context)
                addView(icon, FrameLayout.LayoutParams(dp(FAVORITE_ICON), dp(FAVORITE_ICON), Gravity.CENTER))
                contentDescription = app.label
                setOnClickListener { launch(app) }
                setOnLongClickListener { root.forget(); favoriteOptions(app, this); true }
                setIcon(icon, app)
            }, LinearLayout.LayoutParams(0, -1, 1f))
        }
        place()
        showDock()
    }

    private val fade = Runnable { staying = false; dock.animate().alpha(0f).setDuration(600).withEndAction { showDock() }.start() }
    private var staying = false

    /**
     * The home screen is visible and may be unlocked: from now on the favorites stay for a moment. [unlocked] is Android's message about it, which
     * can come while the keyguard still counts as locked.
     */
    private fun seen(unlocked: Boolean = false) {
        if (!resumed || !Unlock.waiting || !unlocked && getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        Unlock.waiting = false
        stay()
    }

    private fun stay() {
        if (apps.favorites.show != Favorites.Show.UNLOCK) return
        staying = true
        showDock()
        dock.removeCallbacks(fade)
        dock.postDelayed(fade, Unlock.STAY)
    }

    private fun showDock() {
        val on = !isOpen && dock.childCount > 0 && when (apps.favorites.show) {
            Favorites.Show.NEVER -> false
            Favorites.Show.UNLOCK -> Unlock.waiting || staying
            Favorites.Show.ALWAYS -> true
        }
        dock.animate().cancel()
        dock.alpha = 1f
        dock.visibility = if (on) View.VISIBLE else View.GONE
    }

    private fun favoriteOptions(app: App, anchor: View) {
        val keys = apps.favorites.keys
        val at = keys.indexOf(app.key)
        fun move(to: Int) { apps.favorites = apps.favorites.copy(keys = BarItems.move(keys, at, to)) }
        dock.removeCallbacks(fade)
        anchor.background = round(accent, 18) // like in the drawer
        menu(anchor, listOfNotNull(
            if (at > 0) getString(R.string.category_left) to { move(at - 1) } else null,
            if (at < keys.lastIndex) getString(R.string.category_right) to { move(at + 1) } else null,
            getString(R.string.favorites_remove) to { apps.favorites = apps.favorites.remove(app.key) },
            getString(R.string.app_info) to { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.component.packageName, null))) },
            getString(R.string.favorites) to { open(Intent(this, FavoritesActivity::class.java)) },
        )) { anchor.background = null; stay() }
    }

    private fun results(): List<App> {
        val q = search.text.toString().trim()
        if (q.isNotEmpty()) return all.mapNotNull { a -> Order.rank(a.label, q)?.let { it to a } }.sortedBy { it.first }.map { it.second }
        val byKey = all.associateBy { it.key }
        return apps.categories.shown(current, apps.picked).mapNotNull { byKey[it] }
    }

    private fun show() {
        showTags()
        val list = results()
        grid.removeAllViews()
        list.forEach { a -> grid.addView(cell(a), GridLayout.LayoutParams().apply { width = dp(CELL); height = dp(CELL) }) }
        empty.visibility = if (list.isEmpty() && all.isNotEmpty()) View.VISIBLE else View.GONE
        val unused = apps.picked.isEmpty()
        empty.text = getString(if (search.text.isNotBlank()) R.string.nothing_found else if (unused) R.string.drawer_empty else R.string.category_empty)
        empty.setOnClickListener { if (search.text.isBlank() && unused) go(Intent(this, PickerActivity::class.java)) }
        place()
    }

    /** Only with categories, and not while searching, which always looks at all apps. */
    private fun showTags() {
        val c = apps.categories
        current = current.coerceIn(0, c.own.size)
        tagRow.visibility = if (c.own.isEmpty() || search.text.isNotBlank()) View.GONE else View.VISIBLE
        tags.removeAllViews()
        if (c.own.isNotEmpty()) c.tags.forEachIndexed { i, t ->
            val color = if (i == current) ink else dim
            val view = t.sign?.let { s -> ImageView(this).apply { setImageResource(s.picture); imageTintList = ColorStateList.valueOf(color) } }
                ?: TextView(this).apply { text = c.label(context, i); textSize = 14f; gravity = Gravity.CENTER; setTextColor(color) }
            view.contentDescription = c.label(this, i)
            view.isSelected = i == current
            view.background = tagBackground(i)
            view.setPadding(dp(14), dp(if (t.sign == null) 0 else 8), dp(14), dp(if (t.sign == null) 0 else 8))
            view.setOnClickListener { choose(i) }
            view.setOnLongClickListener { tagOptions(i, view); true }
            tags.addView(view, LinearLayout.LayoutParams(-2, -1).apply { marginEnd = dp(4) })
        }
        // It may be outside of the row after a swipe.
        tagRow.post { tags.getChildAt(current)?.let { v -> if (v.left < tagRow.scrollX || v.right > tagRow.scrollX + tagRow.width) tagRow.smoothScrollTo(v.left - dp(24), 0) } }
    }

    private fun tagBackground(i: Int) = if (i == current) round(raised, TAGS / 2) else null

    private fun choose(to: Int) {
        if (to == current || to !in 0..apps.categories.own.size) return
        val way = if (to > current) 1 else -1
        current = to
        scroll.scrollTo(0, 0)
        show()
        scroll.translationX = way * dp(36).toFloat()
        scroll.alpha = 0f
        scroll.animate().translationX(0f).alpha(1f).setDuration(140).start()
    }

    private fun tagOptions(i: Int, anchor: View) = menu(anchor, listOfNotNull(
        getString(R.string.category_edit) to { open(CategoryActivity.edit(this, i)) },
        if (i > 1) getString(R.string.category_left) to { shift(i, i - 1) } else null,
        if (i > 0 && i < apps.categories.own.size) getString(R.string.category_right) to { shift(i, i + 1) } else null,
        getString(R.string.categories) to { open(Intent(this, CategoriesActivity::class.java)) },
    ))

    /** The shown category stays the same one. */
    private fun shift(from: Int, to: Int) {
        if (current == from) current = to else if (current == to) current = from
        apps.categories = apps.categories.move(from, to)
    }

    private fun categoryOptions(app: App, anchor: View) {
        if (!anchor.isAttachedToWindow) return
        val c = apps.categories
        anchor.background = round(accent, 18)
        menu(anchor, c.tags.indices.filter { it != c.of(app.key) }.map { i ->
            (if (i == 0 && c.filter) getString(R.string.category_none) else c.label(this, i)) to { apps.categories = apps.categories.put(app.key, i) }
        }.filter { c.own.isNotEmpty() } + (getString(R.string.category_new) to { open(CategoryActivity.new(this, app.key)) })) { anchor.background = null }
    }

    private fun cell(app: App) = LinearLayout(this).apply {
        tag = app
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        val icon = ImageView(context)
        addView(icon, LinearLayout.LayoutParams(dp(ICON), dp(ICON)))
        addView(TextView(context).apply {
            text = app.label
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(ink)
            setPadding(dp(4), dp(6), dp(4), 0)
        })
        setOnClickListener { launch(app) }
        val hold = Hold(this, icon, app)
        setOnTouchListener(hold)
        setOnLongClickListener { if (search.text.isNotBlank()) options(app, this) else hold.begin(); true }
        setIcon(icon, app)
    }

    private fun setIcon(icon: ImageView, app: App) {
        val ready = apps.cachedIcon(app)
        if (ready != null) icon.setImageDrawable(ready)
        else if (!worker.isShutdown) worker.execute { apps.icon(app).let { d -> runOnUiThread { icon.setImageDrawable(d) } } }
    }

    private fun cells() = (0 until grid.childCount).map { grid.getChildAt(it) }

    // Moving an icon. It floats above the finger, and what counts is where the icon is, not the finger.

    /** After a long press: moving the finger lifts the icon. Keeping it still for a moment, or letting go, shows the options. */
    private inner class Hold(private val cell: View, private val icon: View, private val app: App) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(this@HomeActivity).scaledTouchSlop
        private var held = false
        private var x = 0f
        private var y = 0f
        private val menu = Runnable { if (end()) options(app, cell) }

        fun begin() {
            held = true
            cell.parent.requestDisallowInterceptTouchEvent(true) // neither scroll nor pull the drawer down
            icon.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).start()
            cell.postDelayed(menu, WAIT)
        }

        private fun end(): Boolean {
            val was = held
            held = false
            cell.removeCallbacks(menu)
            if (was) { icon.animate().cancel(); icon.scaleX = 1f; icon.scaleY = 1f }
            return was
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { end(); x = e.rawX; y = e.rawY }
                // Until the long press counts, the start follows the finger.
                MotionEvent.ACTION_MOVE -> if (!held) { x = e.rawX; y = e.rawY }
                    else if (abs(e.rawX - x) > slop || abs(e.rawY - y) > slop) { end(); cell.startDragAndDrop(null, lifted(icon), app, 0) }
                MotionEvent.ACTION_UP -> if (end()) options(app, cell)
                MotionEvent.ACTION_CANCEL -> end()
            }
            return false
        }
    }

    private var dragX = 0f
    private var dragY = 0f
    private var scrollStep = 0

    private val autoScroll = object : Runnable {
        override fun run() {
            if (scrollStep == 0) return
            scroll.scrollBy(0, scrollStep)
            mark()
            scroll.postOnAnimation(this)
        }
    }

    private fun lifted(icon: View) = object : View.DragShadowBuilder(icon) {
        override fun onProvideShadowMetrics(size: Point, touch: Point) {
            size.set(icon.width, icon.height + dp(LIFT))
            touch.set(icon.width / 2, icon.height + dp(LIFT))
        }
    }

    /** The cell behind the floating icon, if that part of the list is visible. */
    private fun target(): View? {
        val at = IntArray(2)
        scroll.getLocationInWindow(at)
        val y = dragY - dp(LIFT + ICON / 2)
        if (y < at[1] || y >= at[1] + scroll.height) return null
        grid.getLocationInWindow(at)
        return cells().firstOrNull { dragX - at[0] >= it.left && dragX - at[0] < it.right && y - at[1] >= it.top && y - at[1] < it.bottom }
    }

    /** The tag that the floating icon touches, or -1. */
    private fun targetTag(): Int {
        if (tagRow.visibility != View.VISIBLE) return -1
        val at = IntArray(2).also { tagRow.getLocationInWindow(it) }
        if (dragX < at[0] || dragX >= at[0] + tagRow.width) return -1
        if (dragY - dp(LIFT) < at[1] || dragY - dp(LIFT + ICON) >= at[1] + tagRow.height) return -1
        tags.getLocationInWindow(at)
        return (0 until tags.childCount).firstOrNull { i -> tags.getChildAt(i).let { dragX - at[0] >= it.left && dragX - at[0] < it.right } } ?: -1
    }

    private var lifting: App? = null
    private fun mark() {
        val tag = targetTag()
        val t = if (tag < 0) target() else null
        cells().forEach { it.background = if (it === t && it.tag !== lifting) round(accent, 18) else null }
        for (i in 0 until tags.childCount) tags.getChildAt(i).background = if (i == tag) round(accent, TAGS / 2) else tagBackground(i)
    }
    private fun unmark() {
        scrollStep = 0
        cells().forEach { it.background = null }
        for (i in 0 until tags.childCount) tags.getChildAt(i).background = tagBackground(i)
    }

    private fun onDrag(e: DragEvent): Boolean {
        val app = e.localState as? App ?: return false
        when (e.action) {
            DragEvent.ACTION_DRAG_STARTED -> lifting = app
            DragEvent.ACTION_DRAG_LOCATION -> {
                dragX = e.x; dragY = e.y // the root fills the window
                val at = IntArray(2).also { scroll.getLocationInWindow(it) }
                val icon = dragY - dp(LIFT + ICON / 2) - at[1]
                val before = scrollStep
                scrollStep = if (targetTag() >= 0) 0 else if (icon < dp(30)) -dp(5) else if (icon > scroll.height - dp(30)) dp(5) else 0
                if (before == 0 && scrollStep != 0) scroll.postOnAnimation(autoScroll)
                mark()
            }
            DragEvent.ACTION_DROP -> targetTag().let { tag ->
                if (tag >= 0) apps.categories = apps.categories.put(app.key, tag)
                else (target()?.tag as? App)?.let { apps.picked = Order.move(apps.picked, app.key, it.key) }
            }
            DragEvent.ACTION_DRAG_EXITED -> unmark()
            DragEvent.ACTION_DRAG_ENDED -> { lifting = null; unmark() }
        }
        return true
    }

    private fun launch(app: App) { if (go(apps.launchIntent(app))) close() }

    private fun go(intent: Intent): Boolean = try { startActivity(intent); true } catch (e: Exception) {
        Log.w(TAG, "open $intent", e)
        Toast.makeText(this, getString(R.string.cannot_open, e.message), Toast.LENGTH_LONG).show()
        false
    }

    private var menu: Menu? = null

    private fun menu(anchor: View, items: List<Pair<String, () -> Unit>>, closed: () -> Unit = {}) { menu = Menu(this, anchor, items, raised, accent) { menu = null; closed() } }

    private fun options(app: App, anchor: View) {
        if (!anchor.isAttachedToWindow) return
        val pkg = app.component.packageName
        anchor.background = round(accent, 18) // like the place for a moved icon
        menu(anchor, listOfNotNull(
            if (app.key in apps.picked) getString(R.string.drawer_remove) to { apps.picked = apps.picked - app.key }
            else getString(R.string.drawer_add) to { apps.picked = apps.picked + app.key },
            if (BarItems.app(app.key) in bar.items) getString(R.string.bar_remove) to { bar.items = bar.items - BarItems.app(app.key) }
            else getString(R.string.bar_add) to { bar.items = BarItems.mergeApps(bar.items, listOf(app.key), setOf(app.key)) },
            apps.favorites.let { f ->
                if (f.show == Favorites.Show.NEVER) null
                else if (app.key in f.keys) getString(R.string.favorites_remove) to { apps.favorites = f.remove(app.key) }
                else if (!f.full) getString(R.string.favorites_add) to { apps.favorites = f.add(app.key) } else null
            },
            if (app.key in apps.picked) getString(R.string.category_move) to { categoryOptions(app, anchor) } else null,
            getString(R.string.app_info) to { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))) },
            // Android asks before it does it.
            if (apps.removable(pkg)) getString(R.string.uninstall) to { open(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null))) } else null,
        )) { anchor.background = null }
    }

    private fun open(intent: Intent) { go(intent) }

    private fun homeOptions(x: Float, y: Float) {
        val spot = View(this)
        root.addView(spot, FrameLayout.LayoutParams(1, 1).apply { leftMargin = x.toInt(); topMargin = y.toInt() })
        // Menus need a laid out view to stand next to.
        spot.post {
            menu(spot, listOf(
                getString(R.string.choose_apps) to { open(Intent(this, PickerActivity::class.java)) },
                getString(R.string.arrange_bar) to { open(Intent(this, EditActivity::class.java)) },
                getString(R.string.change_wallpaper) to { open(Intent(this, WallpaperActivity::class.java)) },
                getString(R.string.orizuru_settings) to { open(Intent(this, MainActivity::class.java)) },
            )) { root.removeView(spot) }
        }
    }

    /** Swipes on the home screen also work when they start on a favorite. */
    @SuppressLint("ViewConstructor")
    private inner class Root : FrameLayout(this) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var down: MotionEvent? = null

        /** The rest of this touch is no swipe, as after a long press: its old start would count as one on the home screen too. */
        fun forget() { down?.recycle(); down = null }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { forget(); if (!isOpen && dock.visibility == View.VISIBLE) down = MotionEvent.obtain(e) }
                MotionEvent.ACTION_MOVE -> down?.let { d ->
                    if (abs(e.rawY - d.rawY) <= slop && abs(e.rawX - d.rawX) <= slop) return false
                    gestures.onTouchEvent(d) // they have not seen the start
                    forget()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> forget()
            }
            return false
        }
    }

    /** Pulling it down closes it: from anywhere when the list is at its top, and always from the search field. Swiping the list sideways shows the next category. */
    @SuppressLint("ViewConstructor")
    private inner class Drawer : LinearLayout(this) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var x0 = 0f
        private var y0 = 0f
        private var allowed = false
        private var sideways = false
        private var inList = false
        private var speed: VelocityTracker? = null

        private fun track(e: MotionEvent) {
            // Screen coordinates: the drawer moves with the finger.
            val copy = MotionEvent.obtain(e).apply { setLocation(e.rawX, e.rawY) }
            speed?.addMovement(copy)
            copy.recycle()
        }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> begin(e)
                MotionEvent.ACTION_MOVE -> {
                    track(e)
                    val down = e.rawY - y0
                    // A little earlier than the list, which would keep the touch.
                    if (allowed && lifting == null && down > slop * 0.8f && down > abs(e.rawX - x0)) return true
                    val side = abs(e.rawX - x0)
                    if (inList && tagRow.visibility == View.VISIBLE && lifting == null && side > slop && side > 1.5f * abs(down)) { sideways = true; return true }
                }
            }
            return false
        }

        private fun begin(e: MotionEvent) {
            x0 = e.rawX; y0 = e.rawY
            allowed = !scroll.canScrollVertically(-1) || e.y > scroll.bottom
            inList = e.y <= scroll.bottom
            sideways = false
            speed?.recycle()
            speed = VelocityTracker.obtain()
            track(e)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            track(e)
            if (sideways) {
                if (e.actionMasked == MotionEvent.ACTION_UP && abs(e.rawX - x0) > dp(40)) choose(current + if (e.rawX < x0) 1 else -1)
                return true
            }
            val down = if (allowed) maxOf(0f, e.rawY - y0) else 0f
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> translationY = down
                MotionEvent.ACTION_UP -> {
                    speed?.computeCurrentVelocity(1000)
                    val fast = (speed?.yVelocity ?: 0f) > dp(500) && down > dp(24)
                    if (fast || down > dp(110)) animate().translationY(root.height - top.toFloat()).setDuration(140).withEndAction { this@HomeActivity.close() }.start()
                    else animate().translationY(0f).setDuration(120).start()
                }
                MotionEvent.ACTION_CANCEL -> animate().translationY(0f).setDuration(120).start()
            }
            return true
        }
    }

    companion object {
        /** Opens the home screen with the drawer. As a Home press when Orizuru is the home app, or Android would make a second one. */
        fun drawer(c: Context): Intent {
            val home = ComponentName(c, "hiero.orizuru.Home")
            val on = c.packageManager.getComponentEnabledSetting(home) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            return (if (on) Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(home) else Intent(c, HomeActivity::class.java)).putExtra("drawer", true)
        }

        private const val COLUMNS = 4
        /** Milliseconds of holding still after the long press. */
        private const val WAIT = 700L
        private const val CELL = 94
        private const val ICON = 50
        private const val FAVORITE_ICON = 54
        /** Gap between the finger and an icon being moved. */
        private const val LIFT = 28
        private const val PADDING = 14
        private const val SEARCH = 46
        private const val TAGS = 38
        private const val GAP = 10
    }
}
