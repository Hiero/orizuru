package hiero.orizuru

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** The settings: the bar, the drawer, the home role, the readings and the layout file. */
class MainActivity : Page() {
    private val scope = MainScope()
    private var helperState = Helper.State.STOPPED

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Screens.see(this)
        if (state == null && SetupActivity.wanted(this)) go(SetupActivity::class.java)
        scope.launch { Helper.states.collect { helperState = it; show() } }
    }

    override fun onResume() {
        super.onResume()
        show()
        startBar(::show)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    @Deprecated("Enough for two files")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val file = data?.data ?: return
        if (result != RESULT_OK) return
        fun say(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
        try {
            if (request == SAVE) {
                contentResolver.openOutputStream(file, "wt")!!.use { it.write(Backup.of(Apps(this), BarPrefs(this)).format().toByteArray()) }
                say(getString(R.string.layout_saved))
            } else {
                val b = contentResolver.openInputStream(file)!!.use { Backup.parse(String(it.readNBytes(1_000_000))) } ?: return say(getString(R.string.layout_wrong))
                ask(getString(R.string.layout_question), getString(R.string.layout_question_more, count(R.plurals.apps, b.picked.size), count(R.plurals.items, b.items.size)), getString(R.string.load)) {
                    b.apply(Apps(this), BarPrefs(this)); show(); say(getString(R.string.layout_loaded))
                }
            }
        } catch (e: Exception) { Log.w(TAG, "layout file", e); say(getString(R.string.did_not_work, e.message)) }
    }

    private companion object { const val SAVE = 1; const val LOAD = 2 }

    private fun go(c: Class<*>) = startActivity(Intent(this, c))

    private fun show() {
        val allowed = Settings.canDrawOverlays(this)
        page.removeAllViews()
        header("Orizuru")
        group(getString(R.string.bar)).apply {
            if (!allowed) {
                row(this, R.drawable.ic_layers, getString(R.string.overlay), getString(R.string.overlay_more)) { askOverlay() }
                blocked(this, Access.OVERLAY)
            } else switch(this, R.drawable.ic_bar, getString(R.string.show_bar),
                if (BarService.running) getString(R.string.bar_on) else if (BarService.failing(context)) getString(R.string.bar_off_failing) else getString(R.string.bar_off), BarService.running) {
                BarService.turn(context, it)
                page.postDelayed({ if (!isDestroyed) show() }, 400)
            }
            if (Part.NOTICES.id in BarPrefs(context).items && Notices.missing(context)) {
                row(this, R.drawable.ic_bell, getString(R.string.count_notifications), getString(R.string.count_notifications_more)) { Notices.ask(context) }
                blocked(this, Access.NOTICES)
            }
            row(this, R.drawable.ic_arrange, getString(R.string.arrange_bar), getString(R.string.arrange_bar_more)) { go(EditActivity::class.java) }
        }
        group(getString(R.string.drawer)).apply {
            val n = Apps(context).picked.count { k -> // uninstalled ones stay in the list
                try { packageManager.getActivityInfo(ComponentName.unflattenFromString(k)!!, 0); true } catch (e: PackageManager.NameNotFoundException) { false }
            }
            row(this, R.drawable.ic_grid, getString(R.string.choose_apps), count(R.plurals.apps, n)) { go(PickerActivity::class.java) }
            val own = Apps(context).categories.own.size
            row(this, R.drawable.ic_tag, getString(R.string.categories), if (own == 0) getString(R.string.categories_more) else count(R.plurals.categories, own)) { go(CategoriesActivity::class.java) }
        }
        group(getString(R.string.home_screen)).apply {
            val apps = Apps(context)
            val f = apps.favorites
            row(this, R.drawable.ic_star, getString(R.string.favorites_row), if (f.show == Favorites.Show.NEVER) getString(R.string.favorites_row_more) else getString(f.show.label)) { go(FavoritesActivity::class.java) }
            val side = apps.sideways?.let { k ->
                try { ComponentName.unflattenFromString(k)?.let { packageManager.getActivityInfo(it, 0).loadLabel(packageManager).toString() } } catch (e: PackageManager.NameNotFoundException) { null }
            }
            row(this, R.drawable.ic_sideways, getString(R.string.sideways), side ?: getString(R.string.sideways_more)) { open(Intent(context, PickerActivity::class.java).putExtra("sideways", true)) }
            switch(this, R.drawable.ic_lock, getString(R.string.taps_lock), getString(if (apps.tapsLock && helperState != Helper.State.READY) R.string.taps_lock_waiting else R.string.taps_lock_more), apps.tapsLock) {
                apps.tapsLock = it
                page.postDelayed({ if (!isDestroyed) show() }, 200)
            }
            // Nothing to do for someone who already uses it.
            if (!getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) {
                row(this, R.drawable.ic_play, getString(R.string.try_home)) { go(HomeActivity::class.java) }
                row(this, R.drawable.ic_home, getString(R.string.use_home)) { SetupActivity.becomeHome(context) }
            }
        }
        group(getString(R.string.wallpaper)).apply { row(this, R.drawable.ic_picture, getString(R.string.choose_wallpaper), getString(R.string.choose_wallpaper_more)) { go(WallpaperActivity::class.java) } }
        group(getString(R.string.readings)).apply {
            val porter = packageManager.getLaunchIntentForPackage("eu.darken.porter") // null: not installed
            val ask = { scope.launch {
                if (!Helper.ask()) {
                    Toast.makeText(context, getString(R.string.porter_silent), Toast.LENGTH_LONG).show()
                    porter?.let { open(it) }
                }
            }; Unit }
            when (helperState) {
                Helper.State.READY -> row(this, R.drawable.ic_cpu, "Porter", getString(R.string.porter_ready))
                Helper.State.NOT_ALLOWED -> row(this, R.drawable.ic_cpu, getString(R.string.porter_allow), getString(R.string.porter_allow_more), ask)
                Helper.State.STOPPED -> if (porter == null) row(this, R.drawable.ic_cpu, "Porter", getString(R.string.porter_missing)) { porterGuide() } else {
                    row(this, R.drawable.ic_cpu, getString(R.string.porter_open), getString(R.string.porter_stopped)) { open(porter) }
                    row(this, R.drawable.ic_book, getString(R.string.porter_how), getString(R.string.porter_how_more)) { porterGuide() }
                }
                Helper.State.INCOMPATIBLE -> row(this, R.drawable.ic_cpu, "Porter", getString(R.string.porter_incompatible)) { porterGuide() }
            }
        }
        group(getString(R.string.help)).apply { row(this, R.drawable.ic_play, getString(R.string.setup), getString(R.string.setup_more)) { go(SetupActivity::class.java) } }
        group(getString(R.string.layout_file)).apply {
            row(this, R.drawable.ic_save, getString(R.string.layout_save), getString(R.string.layout_save_more)) {
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "orizuru-layout.json"), SAVE)
            }
            row(this, R.drawable.ic_load, getString(R.string.layout_load), getString(R.string.layout_load_more)) {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), LOAD)
            }
        }
    }
}
