package com.aliboder.classwidget.ics

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * RRULE 展开：只做 WEEKLY（含 BYDAY / INTERVAL / COUNT / UNTIL）。
 * 够用即止 —— 我们自己的导出是按具体日期展开的，这里只服务第三方 ICS。
 */
object Rrule {
    private const val MAX_OCCURRENCES = 500
    private const val HORIZON_MS = 400L * 24L * 3600L * 1000L

    /** @return 展开后的开始时刻列表（升序） */
    fun expand(start: Long, rule: String, line: String?): List<Long> {
        val map = HashMap<String, String>()
        for (part in rule.split(";")) {
            val eq = part.indexOf('=')
            if (eq > 0) map[part.substring(0, eq).trim().uppercase(Locale.US)] = part.substring(eq + 1).trim()
        }
        val freq = map["FREQ"]?.uppercase(Locale.US) ?: ""
        if (!freq.startsWith("WEEK")) return listOf(start)

        val interval = (map["INTERVAL"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
        val count = map["COUNT"]?.toIntOrNull() ?: -1
        val until = map["UNTIL"]?.let { IcsTime.parse(it, line) } ?: 0L
        var horizon = start + HORIZON_MS
        if (until in 1 until horizon) horizon = until

        val days = parseByDay(map["BYDAY"])
        val out = ArrayList<Long>()
        if (days.isEmpty()) {
            var t = start
            var n = 0
            while (t <= horizon && (count < 0 || n < count) && out.size < MAX_OCCURRENCES) {
                out.add(t)
                n++
                t += interval * 7L * IcsTime.DAY_MS
            }
            return out
        }

        val base = Calendar.getInstance(TimeZone.getDefault())
        base.timeInMillis = start
        val dow = base.get(Calendar.DAY_OF_WEEK)
        val toMonday = if (dow == Calendar.SUNDAY) 6 else dow - 2
        base.add(Calendar.DAY_OF_MONTH, -toMonday)
        base.set(Calendar.HOUR_OF_DAY, 0)
        base.set(Calendar.MINUTE, 0)
        base.set(Calendar.SECOND, 0)
        base.set(Calendar.MILLISECOND, 0)
        val monday = base.timeInMillis
        val timeOfDay = start - startOfDay(start)

        var n = 0
        var week = 0
        while (week < 70 && out.size < MAX_OCCURRENCES) {
            for (d in days.sorted()) {
                val t = monday + (week * interval.toLong() * 7L + d) * IcsTime.DAY_MS + timeOfDay
                if (t < start || t > horizon) continue
                out.add(t)
                n++
                if (count > 0 && n >= count) return out
            }
            week++
        }
        return out
    }

    /** BYDAY=MO,WE → [0,2]（0 = 周一） */
    private fun parseByDay(byday: String?): Set<Int> {
        if (byday.isNullOrEmpty()) return emptySet()
        val out = HashSet<Int>()
        for (raw in byday.split(",")) {
            val s = raw.trim().uppercase(Locale.US)
            if (s.length < 2) continue
            when (s.takeLast(2)) {
                "MO" -> out.add(0)
                "TU" -> out.add(1)
                "WE" -> out.add(2)
                "TH" -> out.add(3)
                "FR" -> out.add(4)
                "SA" -> out.add(5)
                "SU" -> out.add(6)
            }
        }
        return out
    }

    private fun startOfDay(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
}
