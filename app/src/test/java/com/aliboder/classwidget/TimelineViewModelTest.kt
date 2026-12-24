package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.time.Dates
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
        assertEquals("分钟后下课", state.hero.countdown)
        assertTrue(state.hero.progress in 0..100)
        assertEquals("体育", state.hero.title)
        assertEquals("60", state.hero.minutes)
        assertEquals("下场考试", state.hero.nextLabel)
        assertTrue(state.hero.nextTitle.startsWith("考试课"))
        assertNull(state.empty)
    }

    @Test
    fun `未开始时显示距上课并给出下一节`() {
        val state = TimelineViewModel.build(timetable(), TestFixtures.at(0, 7, 0))
        assertEquals("分钟后上课", state.hero.countdown)
        assertEquals("数据结构", state.hero.title)
        assertEquals("随后", state.hero.nextLabel)
        assertTrue(state.hero.nextTitle.startsWith("体育"))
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

    @Test
    fun `下课瞬间切到下一节且跨日时间带日期`() {
        val gap = TimelineViewModel.build(timetable(), TestFixtures.at(0, 10, 5)).hero
        assertEquals("体育", gap.title)
        assertEquals("10", gap.minutes)
        val exam = TimelineViewModel.build(timetable(), TestFixtures.at(0, 17, 39) + 1000).hero
        assertEquals("1", exam.minutes)
        assertEquals("分钟后结束", exam.countdown)
        assertEquals("明天 08:30", exam.nextTime)
        val night = TimelineViewModel.build(timetable(), TestFixtures.at(0, 17, 40)).hero
        assertEquals("", night.minutes)
        assertTrue(night.nextTitle.startsWith("运输组织学"))
        assertEquals("明天 08:30", night.nextTime)
    }

    @Test
    fun `全天日程不挡课且重叠时主卡与标线同步`() {
        val extra = listOf(TestFixtures.session("全天", 0, 0, 23, 59).copy(allDay = true),
            TestFixtures.session("短课", 9, 0, 9, 30))
        val state = TimelineViewModel.build(timetable().copy(sessions = extra + timetable().sessions), TestFixtures.at(0, 9, 15))
        val allDay = state.rows.filterIsInstance<TimelineUiState.Row.Course>().first { it.title == "全天" }
        assertFalse(allDay.live)
        assertEquals(-1, allDay.progress)
        assertEquals("短课", state.hero.title)
        assertEquals("15", state.hero.minutes)
        assertEquals("距下课 15 分钟", state.rows.filterIsInstance<TimelineUiState.Row.Now>().single().hint)
        val after = TimelineViewModel.build(timetable(), TestFixtures.at(2, 9, 0)).hero
        assertEquals("今天没有课", after.title)
        assertEquals("", after.nextTitle)
    }

    @Test
    fun `第17周有82个上课日时历史仍含115个自然日`() {
        val start = "2026-08-31"
        val now = Dates.parseDay("2026-12-24")!!
        val sessions = (0 until 115).filter { it % 7 < 5 && it != 0 }.map {
            val day = java.time.LocalDate.parse(start).plusDays(it.toLong())
            val time = day.atTime(8, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            TestFixtures.session("课程$it", 8, 30, 10, 5).copy(start = time, end = time + 95 * 60_000L)
        }
        assertEquals(82, sessions.size)
        val term = Timetable(semesterStart = start, sessions = sessions)
        val collapsed = TimelineViewModel.build(term, now)
        assertEquals("过去 115 天", collapsed.rows.filterIsInstance<TimelineUiState.Row.Past>().single().label)
        assertTrue(collapsed.rows.none { it is TimelineUiState.Row.Day })
        val expanded = TimelineViewModel.build(term, now, true)
        val dates = expanded.rows.filterIsInstance<TimelineUiState.Row.Day>()
        assertEquals(115, dates.size)
        assertEquals("20260831", dates.first().key)
        assertEquals("20261223", dates.last().key)
        assertEquals(33, dates.count { it.count == 0 })
        assertEquals(82, expanded.rows.filterIsInstance<TimelineUiState.Row.Course>().size)
    }

    @Test
    fun `无历史课也计入昨天并排除开学前及今天`() {
        val term = Timetable(semesterStart = "2026-12-08",
            sessions = listOf(TestFixtures.session("未来课程", 8, 30, 10, 5, dayOffset = 4)))
        fun past(day: Int) = TimelineViewModel.build(term, TestFixtures.at(day, 23, 59)).rows
            .filterIsInstance<TimelineUiState.Row.Past>().singleOrNull()
        assertNull(past(-1))
        assertNull(past(0))
        assertEquals(1, past(1)?.count)
        assertEquals(3, past(3)?.count)
    }
}
