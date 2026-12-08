package hiero.orizuru

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Stops a bar that keeps failing from starting for ever. It shares its process with the home screen. */
object Restarts {
    const val LIMIT = 4
    const val WINDOW = 2 * 60_000L

    /** [starts] are the times of starts that had no clean end, in the past of [now]. */
    fun allowed(starts: List<Long>, now: Long) = starts.count { it in (now - WINDOW)..now } < LIMIT
}

/** Brings the bar back after a restart of the phone and after an update of Orizuru. The home screen does it too, when it is shown. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        BarService.forgetStarts(ctx)
        BarService.startIfWanted(ctx)
    }
}
