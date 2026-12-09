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
        startBar(::show)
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
        header(getString(TITLES[step])) { if (step == 0) finish() else go(step - 1) }
        when (step) {
            0 -> welcome()
            1 -> drawer()
            2 -> edge()
            3 -> extras()
            else -> home()
        }
        val last = step == TITLES.lastIndex
        page.addView(pill(if (last) getString(R.string.done) else getString(R.string.next), true) { if (last) finish() else go(step + 1) }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(28) })
        page.addView(label(getString(R.string.step, step + 1, TITLES.size), 13f, dim).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }

    private fun text(s: String) = page.addView(label(s, 15f, dim), LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(8), dp(8), dp(8), dp(4)) })

    private fun welcome() {
        text(getString(R.string.welcome_text))
        group().apply {
            row(this, R.drawable.ic_grid, getString(R.string.swipe_up), getString(R.string.swipe_up_more))
            row(this, R.drawable.ic_bar, getString(R.string.swipe_in), getString(R.string.swipe_in_more))
            row(this, R.drawable.ic_arrange, getString(R.string.hold_home), getString(R.string.hold_home_more))
        }
        text(getString(R.string.welcome_skip))
    }

    private fun drawer() {
        text(getString(R.string.setup_drawer))
        group().apply {
            if (!apps.chosen) {
                if (apps.mayCount) row(this, R.drawable.ic_check, getString(R.string.suggested), getString(R.string.suggested_more))
                else row(this, R.drawable.ic_clock, getString(R.string.suggest), getString(R.string.suggest_more)) {
                    Access.USAGE.trying(context)
                    open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", packageName, null)), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                if (!apps.mayCount) blocked(this, Access.USAGE)
            }
            row(this, R.drawable.ic_grid, getString(R.string.choose_apps), if (apps.chosen) count(R.plurals.apps_chosen, apps.picked.size) else getString(R.string.some_ticked)) {
                startActivity(Intent(this@SetupActivity, PickerActivity::class.java))
            }
        }
        text(getString(R.string.setup_drawer_later))
    }

    private fun edge() {
        text(getString(R.string.setup_bar))
        val allowed = Settings.canDrawOverlays(this)
        group().apply {
            if (!allowed) {
                row(this, R.drawable.ic_layers, getString(R.string.overlay), getString(R.string.setup_overlay_more)) { askOverlay() }
                blocked(this, Access.OVERLAY)
            } else switch(this, R.drawable.ic_bar, getString(R.string.show_bar), if (BarService.running) getString(R.string.setup_bar_on) else getString(R.string.bar_off), BarService.running) {
                BarService.turn(context, it)
                page.postDelayed({ if (!isDestroyed) show() }, 400)
            }
        }
        if (allowed) group(getString(R.string.handle)).apply {
            choice(this, listOf(Side.LEFT to getString(R.string.left_edge), Side.RIGHT to getString(R.string.right_edge)), bar.side) { bar.side = it; show() }
            note(this, getString(R.string.setup_bar_hold))
        }
    }

    private fun home() {
        // Last, because Android then shows the new home screen instead of this page.
        text(getString(R.string.setup_home))
        text(getString(R.string.setup_home_back))
        group().apply {
            if (getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) row(this, R.drawable.ic_check, getString(R.string.is_home))
            else {
                row(this, R.drawable.ic_play, getString(R.string.try_home)) { startActivity(Intent(this@SetupActivity, HomeActivity::class.java)) }
                row(this, R.drawable.ic_home, getString(R.string.use_home), getString(R.string.use_home_more)) { done(this@SetupActivity); becomeHome(this@SetupActivity) }
            }
        }
    }

    private fun extras() {
        text(getString(R.string.setup_extras))
        group().apply {
            row(this, R.drawable.ic_picture, getString(R.string.choose_wallpaper), getString(R.string.setup_wallpaper_more)) { startActivity(Intent(this@SetupActivity, WallpaperActivity::class.java)) }
            row(this, R.drawable.ic_star, getString(R.string.favorites_row), getString(R.string.favorites_row_more)) { startActivity(Intent(this@SetupActivity, FavoritesActivity::class.java)) }
            if (Notices.allowed(context)) row(this, R.drawable.ic_check, getString(R.string.setup_counting))
            else if (Notices.missing(context)) {
                row(this, R.drawable.ic_bell, getString(R.string.setup_count), getString(R.string.setup_count_more)) { Notices.ask(context) }
                blocked(this, Access.NOTICES)
            }
            row(this, R.drawable.ic_cpu, getString(R.string.setup_readings), getString(R.string.setup_readings_more)) { porterGuide() }
        }
    }

    companion object {
        private val TITLES = listOf(R.string.welcome, R.string.your_apps, R.string.the_bar, R.string.extras, R.string.home_screen)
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
