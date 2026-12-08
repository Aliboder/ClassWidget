package com.aliboder.classwidget.ui.style

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Dates

/** 没有真实课表时，预览用一份虚构样本（只在本机内存里，不落盘） */
object PreviewSamples {

    fun timetable(now: Long): Timetable {
        val day = Dates.startOfDay(now)
        fun at(h: Int, m: Int) = day + h * 3600_000L + m * 60_000L
        fun s(title: String, place: String, teacher: String, sh: Int, sm: Int, eh: Int, em: Int,
              kind: Kind = Kind.COURSE) = Session(
            id = title + sh,
            title = title,
            place = place,
            teacher = teacher,
            kind = kind,
            start = at(sh, sm),
            end = at(eh, em)
        )
        return Timetable(
            name = "预览样本",
            semesterStart = Dates.dayIso(day),
            weeks = 20,
            source = "preview",
            sessions = listOf(
                s("数据结构", "实验楼 302", "张明", 8, 30, 10, 5),
                s("体育", "东区操场", "李伟", 10, 15, 12, 0),
                s("交通运输法规", "教1-408", "王小霞", 14, 0, 15, 40),
                s("马克思主义基本原理", "教2-201", "陈静", 16, 0, 17, 40, Kind.EXAM),
                s("创新创业基础", "创客空间 A", "黄磊", 19, 0, 20, 40)
            )
        )
    }
}
