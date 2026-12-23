package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.TestFixtures
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.CourseColors
import com.aliboder.classwidget.widget2.model.WidgetBuilder
import com.aliboder.classwidget.widget2.model.WidgetState
import com.aliboder.classwidget.widget2.spec.SizeOverrides
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 状态不变量（对齐小程序时间线的**一个日期段**）：
 *   · 已结束的课不出现（等于把时间线往下滚过它们）；
 *   · 段头 = 那一天的日期 / 周几 / 第 N 周，今天高亮；
 *   · 「现在」标线只在今天出现，倒计时胶囊挂在标线上（不是段头）；
 *   · 行数严格按 metrics 截断；
 *   · 课程色：十六进制优先，否则 CourseColors（18 色）。
 */
class WidgetBuilderTest {

    private fun metrics(width: Int = 340, height: Int = 344, showNow: Boolean = true): WidgetMetrics.Metrics =
        WidgetMetrics.compute(width, height, WidgetTokens, 1f, SizeOverrides(), showNow)

    private fun build(
        now: Long,
        sessions: List<Session>,
        width: Int = 340,
        height: Int = 344,
        style: Style = Style(),
        semester: Semester = Semester()
    ): WidgetState = WidgetBuilder.build(sessions, now, metrics(width, height), style, semester)

    @Test
    fun `已结束课程绝不出现在卡片里`() {
        val past = TestFixtures.session("早课", 8, 0, 9, 0)
        val live = TestFixtures.session("进行中", 10, 0, 12, 0)
        val future = TestFixtures.session("晚课", 14, 0, 16, 0)
        val now = TestFixtures.at(0, 11, 0)
        val state = build(now, listOf(past, live, future))

        assertTrue(state.rows.isNotEmpty())
        assertFalse("已结束的课不应出现", state.rows.any { it.title == "早课" })
        assertTrue(state.rows.any { it.title == "进行中" })
        assertTrue(state.rows.any { it.title == "晚课" })
    }

    @Test
    fun `进行中给距下课胶囊与进度`() {
        val live = TestFixtures.session("体育", 10, 0, 12, 0)
        val state = build(TestFixtures.at(0, 11, 0), listOf(live))
        val now = state.now
        assertNotNull(now)
        assertTrue(now!!.hint.startsWith("距下课"))
        assertTrue(now.ending)
        assertEquals("现在 11:00", now.timeText)
        assertEquals("进行", state.rows[0].statusLabel)
        assertTrue(state.rows[0].progressPct in 1..99)
    }

    @Test
    fun `今天还有下一节给距下节课胶囊`() {
        val next = TestFixtures.session("数据结构", 14, 0, 15, 40)
        val state = build(TestFixtures.at(0, 11, 0), listOf(next))
        val now = state.now
        assertNotNull(now)
        assertTrue(now!!.hint.startsWith("距下节课"))
        assertFalse(now.ending)
        assertEquals("", state.rows[0].statusLabel)
        assertEquals(-1, state.rows[0].progressPct)
    }

    @Test
    fun `今天没课且关闭未来课程时进入空态`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = build(TestFixtures.at(0, 11, 0), listOf(tomorrow))
        assertTrue(state.isEmpty())
        assertNull(state.now)
        assertEquals("今天没有课", state.emptyText)
        assertEquals("12月8日", state.dateText)
        assertTrue(state.isToday)
    }

    @Test
    fun `开启未来课程后段头换成那一天`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = build(
            TestFixtures.at(0, 11, 0),
            listOf(tomorrow),
            style = Style(upcoming = true)
        )
        assertEquals(1, state.rows.size)
        assertEquals("运输组织学", state.rows[0].title)
        assertEquals("12月9日", state.dateText)
        assertFalse(state.isToday)
        assertNull("不是今天就不画现在标线", state.now)
    }

    @Test
    fun `完全没数据时提示去导入`() {
        val state = build(TestFixtures.at(0, 11, 0), emptyList())
        assertTrue(state.isEmpty())
        assertTrue(state.emptyText.contains("还没有导入"))
        assertNull(state.now)
    }

    @Test
    fun `行数严格按预算截断`() {
        val sessions = (0 until 8).map { i -> TestFixtures.session("课" + i, 8 + i, 0, 8 + i, 45) }
        val state = build(TestFixtures.at(0, 6, 0), sessions)
        assertEquals(metrics().rows, state.rows.size)
        assertTrue(state.rows.size < sessions.size)
    }

    @Test
    fun `课程色十六进制优先否则回落课名哈希`() {
        val start = TestFixtures.at(0, 7, 0)
        val colored = Session(
            id = "colored",
            title = "物理",
            start = start,
            end = start + 3_600_000L,
            color = "#112233"
        )
        val hashed = Session(
            id = "hashed",
            title = "化学",
            start = start + 3_600_000L,
            end = start + 7_200_000L
        )
        val state = build(start - 60_000L, listOf(colored, hashed))
        assertEquals(0xFF112233.toInt(), state.rows.first { it.id == "colored" }.barColor)
        assertEquals(CourseColors.colorOfName("化学"), state.rows.first { it.id == "hashed" }.barColor)
    }

    @Test
    fun `考试带考试身份与来源标`() {
        val exam = TestFixtures.session("高等数学", 14, 0, 16, 0, kind = Kind.EXAM)
        val state = build(TestFixtures.at(0, 13, 0), listOf(exam))
        assertEquals(Kind.EXAM, state.rows[0].kind)
        assertTrue(state.rows[0].exam)
        assertEquals("考试", state.rows[0].sourceLabel)
    }

    @Test
    fun `开启未来课程后能连续接多天并补段头`() {
        val sessions = listOf(
            TestFixtures.session("今天一", 14, 0, 15, 40),
            TestFixtures.session("今天二", 16, 0, 17, 40),
            TestFixtures.session("明天一", 8, 0, 9, 40, dayOffset = 1),
            TestFixtures.session("明天二", 10, 0, 11, 40, dayOffset = 1),
            TestFixtures.session("后天一", 8, 0, 9, 40, dayOffset = 2),
            TestFixtures.session("后天二", 10, 0, 11, 40, dayOffset = 2)
        )
        val state = build(
            TestFixtures.at(0, 13, 0),
            sessions,
            height = 420,
            style = Style(upcoming = true),
            semester = Semester("2026-12-01", 20)
        )
        assertTrue("应跨越多天，实际 " + state.rows.size + " 张", state.rows.size >= 4)
        // 同一天的第一张之外不重复段头
        assertEquals("", state.rows[0].dayLabel)
        assertEquals("", state.rows[1].dayLabel)
        assertTrue("换天要有段头", state.rows[2].dayLabel.isNotEmpty())
        assertTrue("段头形如 12月13日 | 周日", state.rows[2].dayLabel.contains("|"))
        assertEquals("第2周", state.rows[2].dayWeek)
        assertEquals("12月8日", state.dateText)
        assertTrue("今天还有课，现在标线仍在", state.now != null)
    }

    @Test
    fun `高度只够一天时不会为了跨天挤掉今天的卡`() {
        val sessions = listOf(
            TestFixtures.session("今天一", 14, 0, 15, 40),
            TestFixtures.session("今天二", 16, 0, 17, 40),
            TestFixtures.session("明天一", 8, 0, 9, 40, dayOffset = 1)
        )
        val state = build(
            TestFixtures.at(0, 13, 0),
            sessions,
            height = 152,
            style = Style(upcoming = true)
        )
        assertTrue("矮组件里今天的卡优先", state.rows.all { !it.title.startsWith("明天") })
        assertTrue(state.rows.isNotEmpty())
    }

    @Test
    fun `段头显示第几周今天课上完进空态`() {
        val done = TestFixtures.session("早课", 8, 0, 9, 0)
        val state = build(
            TestFixtures.at(0, 12, 0),
            listOf(done),
            semester = Semester("2026-12-01", 20)
        )
        assertTrue(state.isEmpty())
        assertNull(state.now)
        assertEquals("今天的课上完了", state.emptyText)
        assertEquals("第2周", state.weekText)
        assertEquals("周二", state.weekdayText)
    }

    @Test
    fun `现在标线区分日程与课程`() {
        val liveManual = TestFixtures.session("自习", 10, 0, 12, 0, kind = Kind.SCHEDULE)
        val liveState = build(TestFixtures.at(0, 11, 0), listOf(liveManual))
        assertTrue(liveState.now!!.hint.startsWith("距结束"))
        assertTrue(liveState.now!!.ending)

        val nextManual = TestFixtures.session("自习", 14, 0, 16, 0, kind = Kind.SCHEDULE)
        val nextState = build(TestFixtures.at(0, 11, 0), listOf(nextManual))
        assertTrue(nextState.now!!.hint.startsWith("距下一项日程"))
        assertFalse(nextState.now!!.ending)

        val nextCourse = TestFixtures.session("数据结构", 14, 0, 16, 0)
        val courseState = build(TestFixtures.at(0, 11, 0), listOf(nextCourse))
        assertTrue(courseState.now!!.hint.startsWith("距下节课"))
    }

    @Test
    fun `全天事件不占倒计时和进度条，课程按当前分钟四舍五入`() {
        val allDay = TestFixtures.session("全天", 0, 0, 23, 59, kind = Kind.SCHEDULE).copy(allDay = true)
        val course = TestFixtures.session("实验", 10, 0, 11, 0)
        val state = build(TestFixtures.at(0, 10, 1) + 55000L, listOf(allDay, course))
        assertEquals(-1, state.rows.first().progressPct)
        assertEquals("", state.rows.first().statusLabel)
        assertEquals("", state.rows.first().endText)
        assertEquals(2, state.rows[1].progressPct)
        assertEquals("距下课 59 分钟", state.now!!.hint)
    }

    @Test
    fun `窄长组件的预览张数不超过桌面实际卡槽数`() {
        val sessions = (0 until 10).map { TestFixtures.session("课程$it", 7 + it, 0, 7 + it, 45) }
        val state = WidgetBuilder.build(sessions, TestFixtures.at(0, 6, 0), metrics(160, 520), Style())
        assertEquals(WidgetTokens.MAX_ROWS, state.rows.size)
    }
}
