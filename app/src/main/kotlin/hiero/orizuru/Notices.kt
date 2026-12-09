package hiero.orizuru

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import android.widget.Toast

/** What counting needs to know about one notification. */
data class Notice(val group: String, val summary: Boolean, val clearable: Boolean, val hidden: Boolean = false)

/** Counts the notifications for the bar, only when the open bar asks. Only in the "counter" flavor, where the user gives the access on an Android page. */
class Notices : NotificationListenerService() {
    override fun onListenerConnected() { live = this }
    override fun onListenerDisconnected() { live = null }
    override fun onDestroy() { live = null; super.onDestroy() }

    private fun read(): List<Notice> {
        val ranks = currentRanking
        val rank = Ranking()
        return activeNotifications.filter { it.packageName != packageName }.map {
            val minimal = ranks.getRanking(it.key, rank) && rank.importance <= NotificationManager.IMPORTANCE_MIN
            Notice(it.groupKey, it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0, it.isClearable, minimal)
        }
    }

    companion object {
        @Volatile private var live: Notices? = null
        private fun me(c: Context) = ComponentName(c, Notices::class.java)

        fun allowed(c: Context) = BuildConfig.COUNTS && c.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(me(c))

        /** This flavor can count, but the user has not allowed it. */
        fun missing(c: Context) = BuildConfig.COUNTS && !allowed(c)

        /** Lasting ones, such as a running download, don't count. Nor does the summary of a group whose notifications are there. */
        fun count(all: List<Notice>): Int {
            val real = all.filter { it.clearable && !it.hidden }
            val groups = real.filter { !it.summary }.map { it.group }.toSet()
            return real.count { !it.summary || it.group !in groups }
        }

        /** Null is "not known". */
        fun count(c: Context): Int? {
            if (!allowed(c)) return null
            val l = live ?: run { requestRebind(me(c)); return null }
            return try { count(l.read()) } catch (e: RuntimeException) { Log.w(TAG, "notices", e); null }
        }

        fun text(n: Int?) = when { n == null || n <= 0 -> ""; n > 99 -> "99+"; else -> "$n" }

        fun ask(c: Context) {
            Access.NOTICES.trying(c)
            val page = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me(c).flattenToString())
            // Not every phone has the page for one app.
            listOf(page, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)).firstOrNull {
                try { c.startActivity(it); true } catch (e: android.content.ActivityNotFoundException) { false }
            }
        }

        /** What launchers use for this; Android has no public call. The permission for it is given to every app that asks. */
        @Suppress("WrongConstant")
        fun open(c: Context) {
            try { c.getSystemService("statusbar").let { it.javaClass.getMethod("expandNotificationsPanel").invoke(it) } }
            catch (e: Exception) { Log.w(TAG, "notifications", e); Toast.makeText(c, c.getString(R.string.swipe_instead), Toast.LENGTH_SHORT).show() }
        }
    }
}
