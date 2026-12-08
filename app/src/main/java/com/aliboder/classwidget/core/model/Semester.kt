package com.aliboder.classwidget.core.model

import com.aliboder.classwidget.core.time.Dates

/** 学期：起点 + 总周数 → 第几周推导（纯函数） */
data class Semester(val startDay: String = "", val weeks: Int = 20) {
    val known: Boolean get() = startDay.isNotEmpty()

    /** 某天是第几周（1 起；不在学期内 → 0） */
    fun weekOf(millis: Long): Int {
        if (!known) return 0
        val start = Dates.parseDay(startDay) ?: return 0
        val days = (Dates.startOfDay(millis) - Dates.startOfDay(start)) / Dates.DAY_MS
        if (days < 0) return 0
        val w = days.toInt() / 7 + 1
        return if (w > weeks) 0 else w
    }
}
