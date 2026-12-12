package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.ui.timeline.TimelineUiState
import com.aliboder.classwidget.ui.timeline.TimelineViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineViewModelTest {

    private fun timetable() = Timetable(
        name = "2026秋",
        semesterStart = "2026-12-08",
        weeks = 20,
        sessions = listOf(
            TestFixtures.session("数据结构", 8, 30, 10, 5),
            TestFixtures.session("体育", 10, 15, 12, 0),
            TestFixtures.session("考试课", 16, 0, 17, 40, kind = Kind.EXAM),
            TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        )
    )

    @Test
    fun `没有数据时进空态并给两个动作`() {
        val state = TimelineViewModel.build(Timetable(), TestFixtures.at(0, 9, 0))
        assertNotNull(state.empty)
        assertTrue(state.empty!!.actions)
        assertEquals("还没有导入课表", state.empty!!.title)
        assertTrue(state.rows.isEmpty())
    }

    @Test
    fun `进行中的课给出倒计时与进度`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 11, 0))
        assertEquals("分钟到下课", state.hero.unit)
        assertTrue(state.hero.progress in 0..100)
        assertTrue(state.hero.nextLine.startsWith("进行中"))
        assertNull(state.empty)
    }

    @Test
    fun `未开始时显示距上课并给出下一节`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        assertEquals("分钟到上课", state.hero.unit)
        assertTrue(state.hero.nextLine.contains("数据结构"))
    }

    @Test
    fun `按天分段且首行是 Hero`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        assertTrue(state.rows[0] is TimelineUiState.Row.HeroRow)
        val days = state.rows.filterIsInstance<TimelineUiState.Row.Day>()
        assertEquals(2, days.size)
        assertEquals("12月8日", days[0].dateLabel)
        assertEquals("周二", days[0].weekday)
        assertTrue("今天段头要走主色", days[0].isToday)
        assertEquals("12月9日", days[1].dateLabel)
        assertFalse(days[1].isToday)
        assertEquals(3, days[0].count)
    }

    @Test
    fun `今天段里有现在标线`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        val now = state.rows.filterIsInstance<TimelineUiState.Row.Now>()
        assertEquals(1, now.size)
        assertTrue(now[0].timeText.startsWith("现在 "))
        assertTrue(now[0].hint.startsWith("距下节课"))
        // 标线必须排在今天第一张卡之前
        val idxNow = state.rows.indexOfFirst { it is TimelineUiState.Row.Now }
        val idxCourse = state.rows.indexOfFirst { it is TimelineUiState.Row.Course }
        assertTrue(idxNow in 0 until idxCourse)
    }

    @Test
    fun `进行中时现在标线给距下课并加粗`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 11, 0))
        val now = state.rows.filterIsInstance<TimelineUiState.Row.Now>().first()
        assertTrue(now.hint.startsWith("距下课"))
        assertTrue(now.strong)
    }

    @Test
    fun `考试行带考试身份与来源标`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        val exam = state.rows.filterIsInstance<TimelineUiState.Row.Course>().first { it.title == "考试课" }
        assertTrue(exam.exam)
        assertEquals("考试", exam.sourceLabel)
        assertEquals("__exam__", exam.seed)
    }

    @Test
    fun `进行中的卡带状态标进行`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 11, 0))
        val live = state.rows.filterIsInstance<TimelineUiState.Row.Course>().first { it.title == "体育" }
        assertTrue(live.live)
        assertEquals("进行", live.statusLabel)
        assertTrue(live.progress in 0..100)
    }

    @Test
    fun `学期起点已知时给出第几周`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        assertEquals("第 1 周", state.subtitle)
        val today = state.rows.filterIsInstance<TimelineUiState.Row.Day>().first { it.isToday }
        assertEquals("第1周", today.week)
    }
}
