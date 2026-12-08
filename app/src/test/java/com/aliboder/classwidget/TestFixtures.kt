package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Dates

/** 测试用固定时刻：2026-12-08（周二）这一天的第 N 分钟 */
object TestFixtures {
    val DAY: Long = Dates.parseDay("2026-12-08")!!

    fun at(dayOffset: Int, hour: Int, minute: Int): Long =
        DAY + dayOffset * Dates.DAY_MS + hour * 3600_000L + minute * 60_000L

    fun session(
        title: String,
        startHour: Int,
        startMin: Int,
        endHour: Int,
        endMin: Int,
        dayOffset: Int = 0,
        place: String = "教1-408",
        kind: Kind = Kind.COURSE
    ): Session = Session(
        id = title + startHour + ":" + startMin,
        title = title,
        place = place,
        teacher = "老师",
        kind = kind,
        start = at(dayOffset, startHour, startMin),
        end = at(dayOffset, endHour, endMin)
    )

    /** 测试里用的固定点色（不依赖 R.color） */
    val dotColors: (String) -> Int = { seed -> if (seed == "__exam__") 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
}
