package hiero.orizuru

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
                say("Layout saved")
            } else {
                val b = contentResolver.openInputStream(file)!!.use { Backup.parse(String(it.readNBytes(1_000_000))) } ?: return say("This is not an Orizuru layout")
                ask("Load this layout?", "It has ${b.picked.size} apps in the drawer and ${b.items.size} items on the bar, and replaces what you have now.", "Load") {
                    b.apply(Apps(this), BarPrefs(this)); show(); say("Layout loaded")
                }
            }
        } catch (e: Exception) { Log.w(TAG, "layout file", e); say("That did not work: ${e.message}") }
    }

    private companion object { const val SAVE = 1; const val LOAD = 2 }

    private fun go(c: Class<*>) = startActivity(Intent(this, c))

    private fun show() {
        val allowed = Settings.canDrawOverlays(this)
        page.removeAllViews()
        header("Orizuru")
        group("Bar").apply {
            if (!allowed) row(this, R.drawable.ic_layers, "Allow display over other apps", "The bar needs this. In a list of apps, choose Orizuru.") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
            } else switch(this, R.drawable.ic_bar, "Show the bar",
                if (BarService.running) "Swipe in from the handle" else if (BarService.failing(context)) "Off, because it kept failing" else "Off", BarService.running) {
                BarService.turn(context, it)
                page.postDelayed({ if (!isDestroyed) show() }, 400)
            }
            if (Part.NOTICES.id in BarPrefs(context).items && !Notices.allowed(context))
                row(this, R.drawable.ic_bell, "Count the notifications", "Optional. Allow Orizuru on Android's page for notification access.") { Notices.ask(context) }
            row(this, R.drawable.ic_arrange, "Arrange the bar", "Items, handle and colors") { go(EditActivity::class.java) }
        }
        group("Drawer").apply {
            val n = Apps(context).picked.count { k -> // uninstalled ones stay in the list
                try { packageManager.getActivityInfo(ComponentName.unflattenFromString(k)!!, 0); true } catch (e: PackageManager.NameNotFoundException) { false }
            }
            row(this, R.drawable.ic_grid, "Choose apps", if (n == 1) "1 app" else "$n apps") { go(PickerActivity::class.java) }
        }
        group("Wallpaper").apply { row(this, R.drawable.ic_picture, "Choose a wallpaper", if (Screens.of(context).size > 1) "One picture that fits both screens" else "Framed around what matters") { go(WallpaperActivity::class.java) } }
        // Nothing to do for someone who already uses it.
        if (!getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) group("Home screen").apply {
            row(this, R.drawable.ic_play, "Try the home screen") { go(HomeActivity::class.java) }
            row(this, R.drawable.ic_home, "Use it as the home app") {
                SetupActivity.becomeHome(context)
            }
        }
        group("CPU and GPU readings").apply {
            val ask = { scope.launch {
                if (!Helper.ask()) Toast.makeText(context, "Porter won't ask again. Allow Orizuru in Porter's app list.", Toast.LENGTH_LONG).show()
            }; Unit }
            when (helperState) {
                Helper.State.READY -> row(this, R.drawable.ic_cpu, "Porter", "Connected")
                Helper.State.NOT_ALLOWED -> row(this, R.drawable.ic_cpu, "Allow Orizuru in Porter", "Porter is running, but Orizuru can't use it yet", ask)
                Helper.State.STOPPED -> row(this, R.drawable.ic_cpu, "Porter", "Not installed or not running. Everything else works without it.")
                Helper.State.INCOMPATIBLE -> row(this, R.drawable.ic_cpu, "Porter", "This version doesn't fit Orizuru")
            }
        }
        group("Help").apply { row(this, R.drawable.ic_play, "Guided setup", "The first steps again. Nothing is reset.") { go(SetupActivity::class.java) } }
        group("Layout file").apply {
            row(this, R.drawable.ic_save, "Save the layout", "Drawer, bar, handle and colors") {
                startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "orizuru-layout.json"), SAVE)
            }
            row(this, R.drawable.ic_load, "Load a layout", "Asks before it replaces yours") {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), LOAD)
            }
        }
    }
}
