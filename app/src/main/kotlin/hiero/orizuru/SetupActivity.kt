package hiero.orizuru

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout

/** The first steps, one page each. Everything on them can also be found in the settings, and every step can be skipped. */
class SetupActivity : Page() {
    private var step = 0
    private val apps by lazy { Apps(this) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        step = state?.getInt("step") ?: 0
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("step", step)
    }

    // Also after coming back from one of Android's pages.
    override fun onResume() {
        super.onResume()
        show()
    }

    override fun finish() {
        done(this)
        super.finish()
    }

    @Deprecated("The gesture does the same as the arrow")
    override fun onBackPressed() { if (step == 0) finish() else go(step - 1) }

    private fun go(to: Int) {
        step = to
        scroll.scrollTo(0, 0)
        show()
    }

    private fun show() {
        page.removeAllViews()
        header(TITLES[step]) { if (step == 0) finish() else go(step - 1) }
        when (step) {
            0 -> welcome()
            1 -> drawer()
            2 -> edge()
            3 -> extras()
            else -> home()
        }
        val last = step == TITLES.lastIndex
        page.addView(pill(if (last) "Done" else "Next", true) { if (last) finish() else go(step + 1) }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(28) })
        page.addView(label("${step + 1} of ${TITLES.size}", 13f, dim).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }

    private fun text(s: String) = page.addView(label(s, 15f, dim), LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(8), dp(8), dp(8), dp(4)) })

    private fun welcome() {
        text("A home screen with nothing on it. What you need is one swipe away.")
        group().apply {
            row(this, R.drawable.ic_grid, "Swipe up", "Your apps, and a search for all the others")
            row(this, R.drawable.ic_bar, "Swipe in from the edge", "A bar with apps and readings, over every app")
            row(this, R.drawable.ic_arrange, "Hold the home screen", "Wallpaper, bar, drawer and settings")
        }
        text("The next pages set this up. You can skip any of them.")
    }

    private fun drawer() {
        text("The drawer only shows the apps you choose.")
        group().apply {
            if (!apps.chosen) {
                if (apps.mayCount) row(this, R.drawable.ic_check, "Your most used apps are ticked for you", "You can take the access away again afterwards")
                else row(this, R.drawable.ic_clock, "Suggest the apps I use most", "Optional. Allow Orizuru on Android's page for usage access. Nothing leaves this phone.") {
                    open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", packageName, null)), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
            }
            row(this, R.drawable.ic_grid, "Choose apps", if (apps.chosen) "${apps.picked.size} chosen" else "Some are ticked to start with") {
                startActivity(Intent(this@SetupActivity, PickerActivity::class.java))
            }
        }
        text("Later, hold an app in the drawer to move it or to see its options.")
    }

    private fun edge() {
        text("The bar opens with a swipe from the edge of the screen, where its handle is. It works over other apps, so Android asks for your permission.")
        val allowed = Settings.canDrawOverlays(this)
        group().apply {
            if (!allowed) row(this, R.drawable.ic_layers, "Allow display over other apps", "If you get a list of apps, choose Orizuru there") {
                open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
            } else switch(this, R.drawable.ic_bar, "Show the bar", if (BarService.running) "Try it: swipe in from the handle" else "Off", BarService.running) {
                BarService.turn(context, it)
                page.postDelayed({ if (!isDestroyed) show() }, 400)
            }
        }
        if (allowed) group("Handle").apply {
            choice(this, listOf(Side.LEFT to "Left edge", Side.RIGHT to "Right edge"), bar.side) { bar.side = it; show() }
            note(this, "Hold something on the bar to arrange it.")
        }
    }

    private fun home() {
        // Last, because Android then shows the new home screen instead of this page.
        text("Once you choose Orizuru, you land on its empty home screen. Swipe up for your apps, and hold the screen for everything else.")
        text("You can go back to your old home app at any time, in Android's settings under default apps.")
        group().apply {
            if (getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) row(this, R.drawable.ic_check, "Orizuru is your home app")
            else {
                row(this, R.drawable.ic_play, "Try the home screen") { startActivity(Intent(this@SetupActivity, HomeActivity::class.java)) }
                row(this, R.drawable.ic_home, "Use it as the home app", "Choose Orizuru on Android's page") { done(this@SetupActivity); becomeHome(this@SetupActivity) }
            }
        }
    }

    private fun extras() {
        text("More things you may like, now or later.")
        group().apply {
            row(this, R.drawable.ic_picture, "Choose a wallpaper", "The colors of Orizuru follow it") { startActivity(Intent(this@SetupActivity, WallpaperActivity::class.java)) }
            if (Notices.allowed(context)) row(this, R.drawable.ic_check, "The bar counts your notifications")
            else row(this, R.drawable.ic_bell, "Count the notifications on the bar", "Optional. Allow Orizuru on Android's page for notification access. Nothing leaves this phone.") { Notices.ask(context) }
            row(this, R.drawable.ic_cpu, "CPU and GPU on the bar", "Optional, with the separate app Porter. See the settings.")
        }
    }

    /** Not every phone has the page for one app. */
    private fun open(vararg pages: Intent) { pages.firstOrNull { try { startActivity(it); true } catch (e: android.content.ActivityNotFoundException) { false } } }

    companion object {
        private val TITLES = listOf("Welcome", "Your apps", "The bar", "Extras", "Home screen")
        private fun prefs(c: Context) = c.getSharedPreferences("setup", Context.MODE_PRIVATE)

        private fun done(c: Context) = prefs(c).edit().putBoolean("done", true).apply()

        fun wanted(c: Context) = !prefs(c).getBoolean("done", false) && !Apps(c).chosen

        /** Only offered to Android now, because a new home candidate can make it forget the present default. */
        fun becomeHome(c: Context) {
            c.packageManager.setComponentEnabledSetting(ComponentName(c, "hiero.orizuru.Home"), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            c.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }
}
