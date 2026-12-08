package com.aliboder.classwidget.ics

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** ICS 时间字面量 → epoch millis（支持 TZID / 末尾 Z / VALUE=DATE）。 */
object IcsTime {
    const val DAY_MS = 24L * 3600L * 1000L

    fun parse(value: String?, line: String?): Long {
        if (value == null) return 0L
        var v = value.trim()
        if (v.isEmpty()) return 0L
        val utc = v.endsWith("Z") || v.endsWith("z")
        if (utc) v = v.dropLast(1)
        val tzid = IcsUnfold.paramOf(line, "TZID")
        val tz: TimeZone = when {
            utc -> TimeZone.getTimeZone("UTC")
            !tzid.isNullOrEmpty() -> TimeZone.getTimeZone(tzid)
            else -> TimeZone.getDefault()
        }
        return try {
            val c = Calendar.getInstance(tz, Locale.US)
            c.clear()
            if (v.length >= 15) {
                c.set(v.substring(0, 4).toInt(), v.substring(4, 6).toInt() - 1, v.substring(6, 8).toInt(),
                    v.substring(9, 11).toInt(), v.substring(11, 13).toInt(), v.substring(13, 15).toInt())
            } else if (v.length >= 8) {
                c.set(v.substring(0, 4).toInt(), v.substring(4, 6).toInt() - 1, v.substring(6, 8).toInt(), 0, 0, 0)
            } else {
                return 0L
            }
            c.timeInMillis
        } catch (e: Exception) {
            0L
        }
    }

    fun isAllDay(value: String?, line: String?): Boolean {
        val v = value?.trim() ?: return false
        if ("DATE".equals(IcsUnfold.paramOf(line, "VALUE"), ignoreCase = true)) return true
        return v.length == 8
    }

    /** DURATION：'PT45M' / 'P1D' 之类 → 毫秒；非法按一节课 45 分钟兜底 */
    fun duration(raw: String?): Long {
        val s = raw?.trim()?.uppercase(Locale.US) ?: return 45L * 60000L
        if (!s.startsWith("P")) return 45L * 60000L
        var total = 0L
        var inTime = false
        var i = 1
        val num = StringBuilder()
        while (i < s.length) {
            val c = s[i]
            if (c == 'T') { inTime = true; i++; continue }
            if (c.isDigit()) { num.append(c); i++; continue }
            val n = if (num.isEmpty()) 0L else num.toString().toLong()
            num.setLength(0)
            when (c) {
                'W' -> total += n * 7L * DAY_MS
                'D' -> total += n * DAY_MS
                'H' -> total += n * 3600000L
                'M' -> total += if (inTime) n * 60000L else n * 30L * DAY_MS
                'S' -> total += n * 1000L
            }
            i++
        }
        return if (total > 0) total else 45L * 60000L
    }
}
