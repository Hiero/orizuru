package hiero.orizuru

import org.json.JSONException
import org.json.JSONObject

/** Numbers that can change color. [falling] ones are worse when low. [first] and [second] are the limits to start with. */
enum class Level(val label: Int, val unit: String, val min: Int, val max: Int, val first: Int, val second: Int, val falling: Boolean = false) {
    CHARGE(R.string.battery, "%", 0, 100, 30, 15, true),
    BATTERY_HEAT(R.string.battery_heat, "°", 25, 60, 40, 45),
    CPU(R.string.cpu, "%", 0, 100, 60, 85),
    GPU(R.string.gpu, "%", 0, 100, 60, 85),
    CPU_HEAT(R.string.cpu_heat, "°", 30, 110, 70, 85),
}

/** When the bar's numbers change color, and to which: one color from the first limit, another from the second. */
data class Levels(val on: Boolean = true, val colors: Pair<Int, Int> = YELLOW to RED, val limits: Map<Level, Pair<Int, Int>> = emptyMap()) {
    fun limits(l: Level) = limits[l] ?: (l.first to l.second)

    /** Null is the bar's normal color. */
    fun color(l: Level, value: Int): Int? {
        val (a, b) = limits(l)
        fun reached(limit: Int) = if (l.falling) value <= limit else value >= limit
        return if (!on) null else if (reached(b)) colors.second else if (reached(a)) colors.first else null
    }

    /** Changes one limit. The other one moves along when they would change places. */
    fun with(l: Level, second: Boolean, value: Int): Levels {
        val v = value.coerceIn(l.min, l.max)
        val (a, b) = limits(l)
        fun follow(other: Int, atLeast: Boolean) = if (atLeast) maxOf(other, v) else minOf(other, v)
        return copy(limits = limits + (l to if (second) follow(a, l.falling) to v else v to follow(b, !l.falling)))
    }

    fun json(): JSONObject = JSONObject().put("on", on).put("first", hex(colors.first)).put("second", hex(colors.second))
        .put("limits", JSONObject().apply { Level.entries.forEach { l -> put(l.name, JSONObject().put("first", limits(l).first).put("second", limits(l).second)) } })

    companion object {
        val YELLOW = 0xFFFFD34D.toInt()
        val RED = 0xFFFF6B6B.toInt()
        private fun hex(c: Int) = "#%06X".format(c and 0xFFFFFF)
        private fun color(s: String, default: Int) = if (s.matches(Regex("#[0-9A-Fa-f]{6}"))) s.drop(1).toInt(16) or (0xFF shl 24) else default

        /** What is missing or makes no sense gets its default. */
        fun of(o: JSONObject): Levels {
            var r = Levels(o.optBoolean("on", true), color(o.optString("first"), YELLOW) to color(o.optString("second"), RED))
            val limits = o.optJSONObject("limits") ?: return r
            for (l in Level.entries) limits.optJSONObject(l.name)?.let { r = r.with(l, false, it.optInt("first", l.first)).with(l, true, it.optInt("second", l.second)) }
            return r
        }

        fun parse(text: String?) = try { if (text == null) Levels() else of(JSONObject(text)) } catch (e: JSONException) { Levels() }
    }
}
