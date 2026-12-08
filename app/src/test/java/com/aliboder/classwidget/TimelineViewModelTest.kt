package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.ui.timeline.TimelineUiState
import com.aliboder.classwidget.ui.timeline.TimelineViewModel
import org.junit.Assert.assertEquals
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
    fun `按天分组且首行是 Hero`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        assertTrue(state.rows[0] is TimelineUiState.Row.HeroRow)
        val days = state.rows.filterIsInstance<TimelineUiState.Row.Day>()
        assertEquals(2, days.size)
        assertEquals("今天", days[0].title)
        assertEquals("明天", days[1].title)
        assertEquals(3, days[0].count)
    }

    @Test
    fun `考试行用考试标签`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        val exam = state.rows.filterIsInstance<TimelineUiState.Row.Course>().first { it.title == "考试课" }
        assertEquals("考试", exam.tag)
        assertEquals(TimelineUiState.TagStyle.EXAM, exam.tagStyle)
        assertEquals("__exam__", exam.seed)
    }

    @Test
    fun `学期起点已知时给出第几周`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(2, 9, 0))
        assertEquals("第 1 周", state.subtitle)
    }
}