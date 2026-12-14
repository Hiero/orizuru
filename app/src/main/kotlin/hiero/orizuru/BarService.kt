package hiero.orizuru

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/** Owns the handle at the screen's edge and, while it is open, the bar. Both are ordinary "display over other apps" windows. */
class BarService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val choices by lazy { BarPrefs(this) }
    private val apps by lazy { Apps(this) }
    private val layout get() = choices.layout
    private val onChoice = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> if (running) { place(); handle?.invalidate() } }
    private lateinit var ctx: Context
    private lateinit var wm: WindowManager
    private var handle: HandleView? = null
    private var bar: View? = null
    private var lastSize: Rect? = null

    /** Folding changes the size of the same display. */
    private val onChange = object : ComponentCallbacks {
        override fun onConfigurationChanged(c: Configuration) = place()
        @Deprecated("Required by the interface") override fun onLowMemory() = Unit
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel("bar", getString(R.string.bar), NotificationManager.IMPORTANCE_MIN)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        try { startForeground(1, Notification.Builder(this, "bar").setSmallIcon(R.drawable.ic_crane).setContentTitle(getString(R.string.bar_available)).build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (e: IllegalStateException) { Log.w(TAG, "start refused", e); stopSelf(); return } // the home screen tries again
        if (!countStart(this)) { Log.e(TAG, "the bar failed too often"); stopSelf(); return }
        if (!Settings.canDrawOverlays(this)) { Log.w(TAG, "no overlay permission"); stopSelf(); return }
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        ctx = createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        wm = ctx.getSystemService(WindowManager::class.java)
        ctx.registerComponentCallbacks(onChange)
        place()
        choices.prefs.registerOnSharedPreferenceChangeListener(onChoice)
        getSystemService(CameraManager::class.java).registerTorchCallback(onTorch, main)
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int) = START_STICKY

    override fun onDestroy() {
        val worked = running
        running = false
        close()
        if (worked) forgetStarts(this) // a clean end
        choices.prefs.unregisterOnSharedPreferenceChangeListener(onChoice)
        getSystemService(CameraManager::class.java).unregisterTorchCallback(onTorch)
        handle?.let(wm::removeViewImmediate)
        handle = null
        if (::ctx.isInitialized) ctx.unregisterComponentCallbacks(onChange)
        super.onDestroy()
    }

    private val density get() = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private fun placement() = wm.maximumWindowMetrics.bounds.let { Placement(it.width(), it.height(), density, layout) }

    private fun params(b: Box, title: String) = WindowManager.LayoutParams(b.width, b.height, b.x, b.y, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        this.title = title
    }

    /** Puts the handle where it belongs on the current screen, and the open bar too. */
    private fun place() {
        val size = Rect(wm.maximumWindowMetrics.bounds)
        val top = wm.maximumWindowMetrics.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).top
        val p = params(placement().handle(top), "Orizuru handle")
        Log.i(TAG, "screen ${size.width()}x${size.height()} density $density handle ${p.x},${p.y} ${p.width}x${p.height}")
        val h = handle
        if (h == null) handle = HandleView(ctx).also { wm.addView(it, p) } else wm.updateViewLayout(h, p)
        if (bar != null && size != lastSize) { close(); open() }
        lastSize = size
        Screens.see(ctx)
    }

    private inner class HandleView(c: Context) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var x0 = 0f
        private var y0 = 0f
        private var used = false

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
        }

        override fun onDraw(canvas: Canvas) {
            val w = dp(4).toFloat()
            val x = if (layout.side == Side.RIGHT) width - w - dp(2) else dp(2).toFloat()
            val shown = choices.number(BarPrefs.Number.OPACITY)
            paint.color = (shown * 255 / 100 shl 24) or 0xFFFFFF
            canvas.drawRoundRect(x, 0f, x + w, height.toFloat(), w / 2, w / 2, paint)
            // A dark outline, or it can't be seen on white apps.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = shown * 170 / 100 shl 24
            canvas.drawRoundRect(x, 1f, x + w, height - 1f, w / 2, w / 2, paint)
            paint.style = Paint.Style.FILL
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; used = false }
                MotionEvent.ACTION_MOVE -> {
                    val inward = if (layout.side == Side.RIGHT) x0 - e.rawX else e.rawX - x0
                    if (!used && inward > dp(16) && inward > abs(e.rawY - y0)) { used = true; Log.i(TAG, "opened by swipe"); open() }
                }
                MotionEvent.ACTION_UP -> if (!used && abs(e.rawX - x0) < dp(8) && abs(e.rawY - y0) < dp(8)) { Log.i(TAG, "opened by tap"); open() }
                // Seen when Android takes the touch for its Back gesture.
                MotionEvent.ACTION_CANCEL -> Log.i(TAG, "touch taken away, bar opened: $used")
            }
            return true
        }
    }

    // The bar

    private var surface = 0
    private var ink = 0
    private var raised = 0

    private fun text(size: Float, color: Int) = TextView(ctx).apply {
        textSize = size
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(color)
    }

    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun open() {
        if (bar != null) return
        try { show() } catch (e: Exception) {
            // The home screen lives in the same process, so this must not take it down.
            Log.e(TAG, "bar", e)
            close()
            Toast.makeText(this, getString(R.string.bar_cannot_open, e.message), Toast.LENGTH_LONG).show()
        }
    }

    private fun show() {
        surface = choices.color ?: Palette.of(this).surface
        ink = Ink.on(surface)
        raised = Ink.mix(surface, ink, 0.14f)
        val values = HashMap<Part, TextView>()
        fun column(list: List<String>) = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            for (item in list) {
                val part = Part.of(item)
                val v = if (part != null) partView(part, values) else appView(BarItems.appKey(item) ?: continue) ?: continue
                v.setOnLongClickListener { go(Intent(context, EditActivity::class.java)); true }
                addView(v)
            }
        }
        fun tall(v: View): Int {
            v.measure(View.MeasureSpec.makeMeasureSpec(dp(layout.barWidth), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
            return v.measuredHeight
        }
        fun scroller(v: View) = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            // Shows that there is more.
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(28))
            addView(v)
        }
        val pad = dp(12)
        val (first, middle, last) = BarItems.split(choices.items).toList().map(::column)
        if (first.childCount + middle.childCount + last.childCount == 0)
            first.addView(text(12f, ink).apply { text = getString(R.string.bar_empty); setOnClickListener { go(Intent(context, EditActivity::class.java)) } }, LinearLayout.LayoutParams(-1, dp(60)))
        val ends = tall(first) to tall(last)
        val apps = tall(middle)
        val insets = wm.maximumWindowMetrics.windowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val window = placement().scrolling(apps, ends.first + pad, ends.second + pad, choices.number(BarPrefs.Number.APPS), dp(APP), insets.top, insets.bottom)
        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = round(surface, 26)
            clipToOutline = true
            isClickable = true
            setPadding(0, pad, 0, pad)
            if (window != null) {
                addView(first, LinearLayout.LayoutParams(-1, ends.first))
                addView(scroller(middle), LinearLayout.LayoutParams(-1, 0, 1f))
                addView(last, LinearLayout.LayoutParams(-1, ends.second))
            } else addView(scroller(LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; addView(first); addView(middle); addView(last) }), LinearLayout.LayoutParams(-1, -1))
        }
        val b = placement().bar(ends.first + (window ?: apps) + ends.second + 2 * pad, insets.top, insets.bottom)
        // Covers the screen, so the tap that closes the bar doesn't also press something in the app behind it.
        val root = FrameLayout(ctx).apply {
            setOnClickListener { close() }
            addView(panel, FrameLayout.LayoutParams(b.width, b.height, Gravity.TOP or Gravity.LEFT).apply { leftMargin = b.x; topMargin = b.y })
        }
        val size = wm.maximumWindowMetrics.bounds
        wm.addView(root, params(Box(0, 0, size.width(), size.height()), "Orizuru bar"))
        bar = root
        panel.translationX = (if (layout.side == Side.RIGHT) 1 else -1) * (b.width + dp(layout.barMargin)).toFloat()
        panel.animate().translationX(0f).setDuration(160).start()
        sample(values)
    }

    private fun appView(key: String): View? {
        val app = find(key) ?: return null
        return ImageView(ctx).apply {
            setImageDrawable(apps.icon(app))
            contentDescription = app.label
            setPadding(dp(5), dp(5), dp(5), dp(5))
            layoutParams = LinearLayout.LayoutParams(dp(APP), dp(APP))
            setOnClickListener { go(apps.launchIntent(app)) }
        }
    }

    /** [key] is an activity, or only a package in the list the app starts with. Null when it isn't installed. */
    private fun find(key: String): App? = try {
        val c = ComponentName.unflattenFromString(key) ?: packageManager.getLaunchIntentForPackage(key)?.component
        c?.let { App(it, packageManager.getActivityInfo(it, 0).loadLabel(packageManager).toString()) }
    } catch (e: PackageManager.NameNotFoundException) { null }

    private fun partView(part: Part, values: HashMap<Part, TextView>): View = when (part) {
        Part.LINE -> View(ctx).apply {
            background = round(raised, 1)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(2)).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        Part.NOTICES, Part.TORCH, Part.VOLUME, Part.DRAWER -> FrameLayout(ctx).apply {
            contentDescription = getString(part.label)
            val on = part == Part.TORCH && torch
            background = round(if (on) ink else raised, 18)
            addView(Glyph(ctx, part, if (on) surface else ink), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
            // The number sits on the bell's corner. Without one there is only the bell.
            if (part == Part.NOTICES) addView(text(11f, surface).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                background = round(ink, 9)
                minWidth = dp(18)
                setPadding(dp(4), 0, dp(4), 0)
                visibility = View.GONE
                values[part] = this
            }, FrameLayout.LayoutParams(-2, dp(18), Gravity.TOP or Gravity.RIGHT).apply { topMargin = dp(3); rightMargin = dp(3) })
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(44)).apply { topMargin = dp(4); bottomMargin = dp(4) }
            setOnClickListener {
                when (part) {
                    Part.NOTICES -> { close(); Notices.open(this@BarService) }
                    Part.TORCH -> { close(); switchTorch() }
                    Part.VOLUME -> { close(); getSystemService(AudioManager::class.java).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI) }
                    else -> go(HomeActivity.drawer(context))
                }
            }
        }
        else -> LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(4))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            if (part != Part.CLOCK) addView(text(10f, Ink.mix(ink, surface, 0.35f)).apply {
                text = getString(part.short)
            })
            // As many lines as it will have, because the bar's height is measured before the first reading.
            addView(text(if (part == Part.CLOCK) 16f else 14f, ink).apply {
                text = "–"
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setLines(if (part in TWO_LINES) 2 else 1)
                values[part] = this
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
            // Without a value there is something to set up.
            if (part.helper) setOnClickListener { if (values[part]?.text?.toString() == "–") go(Intent(context, MainActivity::class.java)) }
        }
    }

    private fun switchTorch() {
        try {
            val cameras = getSystemService(CameraManager::class.java)
            cameras.setTorchMode(torchCamera ?: return, !torch)
        } catch (e: Exception) { Log.w(TAG, "torch", e); Toast.makeText(this, getString(R.string.no_flashlight), Toast.LENGTH_SHORT).show() }
    }

    private val torchesOn = HashSet<String>()
    private val torch get() = torchesOn.isNotEmpty() && torchCamera in torchesOn
    private val torchCamera by lazy {
        val cameras = getSystemService(CameraManager::class.java)
        cameras.cameraIdList.firstOrNull { id ->
            cameras.getCameraCharacteristics(id).let { it[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true && it[CameraCharacteristics.LENS_FACING] == CameraCharacteristics.LENS_FACING_BACK }
        }
    }
    private val onTorch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, on: Boolean) { if (on) torchesOn += id else torchesOn -= id }
    }

    private fun close() {
        bar?.let(wm::removeViewImmediate)
        bar = null
        sampler?.quitSafely()
        sampler = null
        Helper.disconnect(BarService)
    }

    private fun go(start: Intent) {
        try { ctx.startActivity(Intent(start).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {
            Log.w(TAG, "launch", e)
            Toast.makeText(this, getString(R.string.cannot_open, e.message), Toast.LENGTH_LONG).show()
        }
        // Android allows the launch because this window is visible, so it goes away after it.
        close()
    }

    private fun colored(lines: List<Line>, levels: Levels) = SpannableStringBuilder().apply {
        lines.forEachIndexed { i, l ->
            if (i > 0) append("\n")
            val color = l.level?.let { levels.color(it, l.value) }
            if (color == null) append(l.text) else append(l.text, ForegroundColorSpan(Ink.readable(color, surface)), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private var sampler: HandlerThread? = null

    /** Reads on its own thread, only while the bar is open: once a second, faster until the helper has answered. */
    private fun sample(values: Map<Part, TextView>) {
        if (values.isEmpty()) return
        val levels = choices.levels
        val meters = Meters(this, values.keys.toSet())
        if (meters.usesHelper) Helper.connect(BarService)
        val h = Handler(HandlerThread("readings").also { it.start(); sampler = it }.looper)
        var quick = 12
        h.post(object : Runnable {
            override fun run() {
                val now = try { meters.read() } catch (e: Exception) { Log.w(TAG, "readings", e); emptyMap() }
                main.post { values.forEach { (p, v) ->
                    v.text = now[p]?.let { colored(it, levels) } ?: if (p == Part.NOTICES) "" else "–"
                    if (p == Part.NOTICES) {
                        v.visibility = if (v.text.isEmpty()) View.GONE else View.VISIBLE
                        (v.parent as View).contentDescription = listOf(getString(p.label), v.text).filter { it.isNotEmpty() }.joinToString(", ")
                    }
                } }
                h.postDelayed(this, if (quick-- > 0 && now.values.any { it == null }) 250 else 1000)
            }
        })
    }

    companion object {
        @Volatile var running = false
            private set

        private fun prefs(c: Context) = c.getSharedPreferences("bar", Context.MODE_PRIVATE)

        /** Remembers the choice, so the home screen can bring the bar back. */
        fun turn(c: Context, on: Boolean) {
            prefs(c).edit().putBoolean("on", on).apply()
            forgetStarts(c)
            if (on) startIfWanted(c) else c.stopService(Intent(c, BarService::class.java))
        }

        // Kept apart from the choices, whose changes redraw the handle.
        private fun state(c: Context) = c.getSharedPreferences("starts", Context.MODE_PRIVATE)
        private fun starts(c: Context) = state(c).getString("times", "")!!.split(",").mapNotNull { it.toLongOrNull() }
        fun forgetStarts(c: Context) = state(c).edit().clear().apply()

        /** It stays off until the user turns it on again, or Orizuru or the phone restarts. */
        fun failing(c: Context) = state(c).getBoolean("failing", false)

        private fun countStart(c: Context): Boolean {
            val now = System.currentTimeMillis()
            val ok = !failing(c) && Restarts.allowed(starts(c), now)
            // Written at once: the process may not live long.
            state(c).edit().putString("times", (starts(c).takeLast(Restarts.LIMIT) + now).joinToString(",")).putBoolean("failing", !ok).commit()
            return ok
        }

        /** On unless the user turned it off: giving the permission is enough to get the bar. */
        fun wanted(c: Context) = prefs(c).getBoolean("on", true) && !failing(c) && Settings.canDrawOverlays(c)

        fun startIfWanted(c: Context) {
            if (running || !wanted(c)) return
            try { c.startForegroundService(Intent(c, BarService::class.java)) } catch (e: Exception) { Log.w(TAG, "bar start", e) }
        }

        private const val APP = 56
        private val TWO_LINES = setOf(Part.CLOCK, Part.BATTERY, Part.NETWORK)
    }
}
