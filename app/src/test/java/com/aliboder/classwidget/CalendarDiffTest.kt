package com.aliboder.classwidget

import com.aliboder.classwidget.calendar.CalendarDiff
import com.aliboder.classwidget.calendar.SessionKey
import com.aliboder.classwidget.core.model.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 同步口径：以最新课表为准 —— 新增/更新/删除一次算清（含"课程消失要删掉"）。 */
class CalendarDiffTest {

    private fun s(title: String, start: Long) = Session(
        id = title + start, title = title, place = "教1-101", teacher = "张老师",
        start = start, end = start + 3600_000, allDay = false
    )

    @Test
    fun 首次写入全部是新增() {
        val sessions = listOf(s("高数", 1000), s("英语", 2000))
        val plan = CalendarDiff.plan(sessions, emptyList())
        assertEquals(2, plan.inserts.size)
        assertEquals(0, plan.updates.size)
        assertEquals(0, plan.deletes.size)
    }

    @Test
    fun 同表重写零变化() {
        val sessions = listOf(s("高数", 1000))
        val known = sessions.map { SessionKey.of(it) }
        val plan = CalendarDiff.plan(sessions, known)
        assertEquals(0, plan.inserts.size)
        assertEquals(1, plan.updates.size)
        assertEquals(0, plan.deletes.size)
    }

    @Test
    fun 新课表消失的课要删除() {
        val before = listOf(s("高数", 1000), s("英语", 2000))
        val known = before.map { SessionKey.of(it) }
        val after = listOf(s("高数", 1000))
        val plan = CalendarDiff.plan(after, known)
        assertEquals(0, plan.inserts.size)
        assertEquals(1, plan.updates.size)
        assertEquals(1, plan.deletes.size)
        assertEquals(SessionKey.of(s("英语", 2000)), plan.deletes[0])
    }

    @Test
    fun 换表后增删改同时发生() {
        val before = listOf(s("高数", 1000), s("英语", 2000))
        val known = before.map { SessionKey.of(it) }
        val after = listOf(s("高数", 1000), s("物理", 3000))
        val plan = CalendarDiff.plan(after, known)
        assertEquals(1, plan.inserts.size)
        assertEquals(1, plan.updates.size)
        assertEquals(1, plan.deletes.size)
    }
}
