package hiero.orizuru

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Android can refuse these to apps that were not installed from a store. The way out, "Allow restricted settings" in App info, only appears
 * there after a refusal, and apps can't see whether there was one. So the help for it is shown when the user has tried and the access is still missing.
 */
enum class Access {
    OVERLAY, USAGE, NOTICES;

    fun tried(c: Context) = prefs(c).getBoolean(name, false)
    fun trying(c: Context) = prefs(c).edit().putBoolean(name, true).apply()

    private fun prefs(c: Context) = c.getSharedPreferences("access", Context.MODE_PRIVATE)

    companion object {
        fun appInfo(c: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))
    }
}
