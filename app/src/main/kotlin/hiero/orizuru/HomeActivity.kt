package hiero.orizuru

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * The wallpaper and nothing else. Swiping up shows the drawer with the picked apps. Folding the phone doesn't restart this
 * activity, so an open drawer keeps its search text and scroll position.
 */
class HomeActivity : Activity() {
    private val apps by lazy { Apps(this) }
    private val worker = Executors.newSingleThreadExecutor()
    private var all = emptyList<App>()
    private val bar by lazy { BarPrefs(this) }
    private val layout get() = bar.layout

    private lateinit var root: FrameLayout
    private lateinit var drawer: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var grid: GridLayout
    private lateinit var empty: TextView
    private lateinit var search: EditText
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

    private val onPicked = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == "picked") show() }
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
        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private var used = false
            override fun onDown(e: MotionEvent): Boolean { used = false; return true }
            override fun onScroll(from: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
                val up = (from ?: return false).rawY - e.rawY
                if (!used && up > dp(40) && !isOpen) { used = true; open() }
                if (!used && up < -dp(40)) { used = true; if (isOpen) close() else Notices.open(this@HomeActivity) }
                return true
            }
            override fun onSingleTapUp(e: MotionEvent): Boolean { if (isOpen) close(); return true }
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
        if (BarService.failing(this)) Toast.makeText(this, getString(R.string.bar_failed), Toast.LENGTH_LONG).show()
    }

    /** Only here: other apps keep theirs. A swipe down from the top edge shows it for a moment. */
    private fun hideStatusBar() = window.insetsController?.run {
        systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsets.Type.statusBars())
    }

    override fun onWindowFocusChanged(on: Boolean) {
        super.onWindowFocusChanged(on)
        if (on) hideStatusBar()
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
        drawer = Drawer().apply {
            orientation = LinearLayout.VERTICAL
            background = round(surface, 28)
            isClickable = true // taps between icons don't close it
            isFocusableInTouchMode = true // or the search field takes the focus by itself
            setPadding(dp(PADDING), dp(PADDING), dp(PADDING), dp(PADDING))
            visibility = View.GONE
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(search, LinearLayout.LayoutParams(-1, dp(SEARCH)).apply { topMargin = dp(GAP) })
        }
        root = FrameLayout(this).apply { addView(drawer); setOnDragListener { _, e -> onDrag(e) } }
        setContentView(root)
    }

    /** The same size and distance from the bottom and the side on both screens. Only the room above it can shorten it. */
    private fun place() {
        val rows = (grid.childCount + COLUMNS - 1) / COLUMNS
        val content = if (grid.childCount == 0) dp(CELL) else rows * dp(CELL)
        val size = windowManager.currentWindowMetrics.bounds
        val b = Placement(size.width(), size.height(), resources.displayMetrics.density, layout)
            .drawer(content + dp(2 * PADDING + SEARCH + GAP), insetTop, insetBottom)
        drawer.layoutParams = FrameLayout.LayoutParams(b.width, b.height, Gravity.TOP or Gravity.LEFT).apply { leftMargin = b.x; topMargin = b.y }
        // On a screen narrower than the drawer the columns move together.
        val width = (b.width - dp(2 * PADDING)) / COLUMNS
        cells().forEach { c -> if (c.layoutParams.width != width) c.layoutParams = c.layoutParams.also { it.width = width } }
        if (menu != null) drawer.post { menu?.follow() }
    }

    private fun open() {
        if (isOpen) return
        scroll.scrollTo(0, 0)
        drawer.visibility = View.VISIBLE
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
        search.setText("")
    }

    private fun load() {
        if (worker.isShutdown) return
        worker.execute {
            val list = apps.load()
            runOnUiThread { all = list; show() }
        }
    }

    private fun results(): List<App> {
        val q = search.text.toString().trim()
        if (q.isNotEmpty()) return all.mapNotNull { a -> Order.rank(a.label, q)?.let { it to a } }.sortedBy { it.first }.map { it.second }
        val byKey = all.associateBy { it.key }
        return apps.picked.mapNotNull { byKey[it] }
    }

    private fun show() {
        val list = results()
        grid.removeAllViews()
        list.forEach { a -> grid.addView(cell(a), GridLayout.LayoutParams().apply { width = dp(CELL); height = dp(CELL) }) }
        empty.visibility = if (list.isEmpty() && all.isNotEmpty()) View.VISIBLE else View.GONE
        empty.text = if (search.text.isNotBlank()) getString(R.string.nothing_found) else getString(R.string.drawer_empty)
        empty.setOnClickListener { if (search.text.isBlank()) go(Intent(this, PickerActivity::class.java)) }
        place()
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

    private var lifting: App? = null
    private fun mark() = target().let { t -> cells().forEach { it.background = if (it === t && it.tag !== lifting) round(accent, 18) else null } }

    private fun onDrag(e: DragEvent): Boolean {
        val app = e.localState as? App ?: return false
        when (e.action) {
            DragEvent.ACTION_DRAG_STARTED -> lifting = app
            DragEvent.ACTION_DRAG_LOCATION -> {
                dragX = e.x; dragY = e.y // the root fills the window
                val at = IntArray(2).also { scroll.getLocationInWindow(it) }
                val icon = dragY - dp(LIFT + ICON / 2) - at[1]
                val before = scrollStep
                scrollStep = if (icon < dp(30)) -dp(5) else if (icon > scroll.height - dp(30)) dp(5) else 0
                if (before == 0 && scrollStep != 0) scroll.postOnAnimation(autoScroll)
                mark()
            }
            DragEvent.ACTION_DROP -> (target()?.tag as? App)?.let { apps.picked = Order.move(apps.picked, app.key, it.key) }
            DragEvent.ACTION_DRAG_EXITED -> { scrollStep = 0; cells().forEach { it.background = null } }
            DragEvent.ACTION_DRAG_ENDED -> { scrollStep = 0; lifting = null; cells().forEach { it.background = null } }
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

    /** Pulling it down closes it: from anywhere when the list is at its top, and always from the search field. */
    @SuppressLint("ViewConstructor")
    private inner class Drawer : LinearLayout(this) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var x0 = 0f
        private var y0 = 0f
        private var allowed = false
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
                }
            }
            return false
        }

        private fun begin(e: MotionEvent) {
            x0 = e.rawX; y0 = e.rawY
            allowed = !scroll.canScrollVertically(-1) || e.y > scroll.bottom
            speed?.recycle()
            speed = VelocityTracker.obtain()
            track(e)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            track(e)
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
        /** Gap between the finger and an icon being moved. */
        private const val LIFT = 28
        private const val PADDING = 14
        private const val SEARCH = 46
        private const val GAP = 10
    }
}
