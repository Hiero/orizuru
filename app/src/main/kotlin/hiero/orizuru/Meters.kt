package hiero.orizuru

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.text.format.DateFormat
import java.util.Date
import java.util.Locale

/** Turns raw system text into numbers. Null means "not known"; nothing is estimated. */
object Parse {
    data class CpuTimes(val busy: Long, val total: Long)

    /** The "cpu ..." line of /proc/stat. Guest time is already part of user and nice, so only the first eight fields count. */
    fun cpu(line: String?): CpuTimes? {
        val f = line?.trim()?.split(Regex("\\s+")) ?: return null
        if (f.size < 9 || f[0] != "cpu") return null
        val n = f.subList(1, 9).map { it.toLongOrNull() ?: return null }
        return CpuTimes(n.sum() - n[3] - n[4], n.sum())
    }

    /** Percent between two samples. */
    fun cpuPercent(a: CpuTimes?, b: CpuTimes?): Int? {
        if (a == null || b == null || b.total <= a.total) return null
        return ((b.busy - a.busy) * 100 / (b.total - a.total)).toInt().coerceIn(0, 100)
    }

    /** "37 %" */
    fun gpuPercent(text: String?) = text?.substringBefore('%')?.trim()?.toIntOrNull()?.takeIf { it in 0..100 }

    fun degrees(thousandths: String?) = thousandths?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { it / 1000 }

    /** Short enough for the bar: "850K", "1.2M", "34M". */
    fun size(bytes: Long, locale: Locale = Locale.getDefault()): String {
        var v = bytes / 1000.0
        for (unit in listOf("K", "M", "G")) {
            if (v < 999.5 || unit == "G") return (if (v < 9.95 && unit != "K") "%.1f" else "%.0f").format(locale, v) + unit
            v /= 1000
        }
        error("unreachable")
    }
}

/** One line of a meter. With a [level] its color depends on [value]. */
data class Line(val text: String, val level: Level? = null, val value: Int = 0)

/** Reads the values of the bar's meters. One per opened bar, used from one thread. */
class Meters(private val ctx: Context, private val parts: Set<Part>) {
    private var cpu: Parse.CpuTimes? = null
    private var traffic: Triple<Long, Long, Long>? = null
    val usesHelper = parts.any { it.helper }

    /** Null is "not known". */
    fun read(): Map<Part, List<Line>?> {
        fun percent(v: Int?, l: Level) = v?.let { listOf(Line("$it%", l, it)) }
        fun plain(s: String) = listOf(Line(s))
        val raw = if (usesHelper) Helper.read() else null
        return parts.associateWith { p ->
            when (p) {
                Part.CLOCK -> listOf(Line(DateFormat.getTimeFormat(ctx).format(Date())), Line(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEd"), Date()).toString()))
                Part.BATTERY -> battery()
                Part.RAM -> ActivityManager.MemoryInfo().let { m ->
                    ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(m)
                    plain("${(m.totalMem - m.availMem) * 100 / m.totalMem}%")
                }
                Part.CPU -> Parse.cpu(raw?.get(0)).let { now -> percent(Parse.cpuPercent(cpu, now).also { cpu = now }, Level.CPU) }
                Part.GPU -> percent(Parse.gpuPercent(raw?.get(1)), Level.GPU)
                Part.HEAT -> Parse.degrees(raw?.get(2))?.let { listOf(Line("$it°", Level.CPU_HEAT, it)) }
                Part.NETWORK -> network()
                Part.STORAGE -> plain(Parse.size(StatFs(Environment.getDataDirectory().path).availableBytes))
                Part.NOTICES -> Notices.count(ctx)?.let { plain(Notices.text(it)) }
                else -> null
            }
        }
    }

    private fun battery(): List<Line>? {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val heat = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val percent = level * 100 / scale
        return listOfNotNull(Line("$percent%", Level.CHARGE, percent), if (heat > 0) Line("${heat / 10}°", Level.BATTERY_HEAT, heat / 10) else null)
    }

    private fun network(): List<Line>? {
        val now = Triple(SystemClock.elapsedRealtime(), TrafficStats.getTotalRxBytes(), TrafficStats.getTotalTxBytes())
        val old = traffic
        traffic = now
        if (old == null || now.first <= old.first || now.second < old.second || now.third < old.third) return null
        fun speed(bytes: Long) = Parse.size(bytes * 1000 / (now.first - old.first))
        return listOf(Line("↓${speed(now.second - old.second)}"), Line("↑${speed(now.third - old.third)}"))
    }
}
