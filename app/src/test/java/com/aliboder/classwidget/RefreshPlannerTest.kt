package com.aliboder.classwidget

import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.widget.RefreshPlanner
import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshPlannerTest {

    @Test
    fun `无课时下一次是次日零点`() {
        val now = TestFixtures.at(0, 11, 0)
        val next = RefreshPlanner.nextRefreshAt(emptyList(), now)
        assertEquals(Dates.startOfDay(now) + Dates.DAY_MS + 30_000L, next)
    }

    @Test
    fun `优先下一节课开始的时刻`() {
        val now = TestFixtures.at(0, 11, 0)
        val s = TestFixtures.session("数据结构", 14, 0, 15, 40)
        assertEquals(s.start, RefreshPlanner.nextRefreshAt(listOf(s), now))
    }

    @Test
    fun `进行中每分钟刷一次（下课那一刻由下一次 tick 收敛）`() {
        val now = TestFixtures.at(0, 11, 0)
        val s = TestFixtures.session("体育", 10, 15, 12, 0)
        assertEquals(now + 60_000L, RefreshPlanner.nextRefreshAt(listOf(s), now))
    }

    @Test
    fun `进行中时下一分钟就刷（倒计时文案靠它走）`() {
        val now = TestFixtures.at(0, 11, 0)
        val s = TestFixtures.session("体育", 10, 15, 12, 0)
        assertEquals(now + 60_000L, RefreshPlanner.nextRefreshAt(listOf(s), now))
    }

    @Test
    fun `过去的事件不再触发`() {
        val now = TestFixtures.at(0, 13, 0)
        val s = TestFixtures.session("早课", 8, 0, 9, 0)
        val next = RefreshPlanner.nextRefreshAt(listOf(s), now)
        assertEquals(Dates.startOfDay(now) + Dates.DAY_MS + 30_000L, next)
    }
}
