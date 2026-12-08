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
 * 状态不变量：
 *   · 已结束的课绝不出现（桌面只回答「接下来上什么」）；
 *   · 行数严格按 metrics 截断；
 *   · 课程色：十六进制优先，否则 CourseColors（18 色）；
 *   · 空态 / 段头文案与旧实现一致。
 */
class WidgetBuilderTest {

    private fun metrics(width: Int = 340, height: Int = 344): WidgetMetrics.Metrics =
        WidgetMetrics.compute(width, height, WidgetTokens, 1f, SizeOverrides())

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

        val byId = listOf(past, live, future).associateBy { it.id }
        assertTrue(state.rows.isNotEmpty())
        state.rows.forEach { row ->
            val session = byId.getValue(row.id)
            assertTrue("已结束的「" + session.title + "」不应出现（end=" + session.end + " now=" + now + "）", session.end > now)
        }
        assertTrue(state.rows.any { it.title == "进行中" })
        assertTrue(state.rows.any { it.title == "晚课" })
        assertFalse(state.rows.any { it.title == "早课" })
    }

    @Test
    fun `进行中给距下课倒计时`() {
        val live = TestFixtures.session("体育", 10, 0, 12, 0)
        val state = build(TestFixtures.at(0, 11, 0), listOf(live))
        val countdown = state.countdown
        assertNotNull(countdown)
        assertTrue(countdown!!.text.startsWith("距下课"))
        assertTrue(countdown.ongoing)
        assertEquals("进行", state.rows[0].statusLabel)
    }

    @Test
    fun `今天还有下一节给距上课倒计时`() {
        val next = TestFixtures.session("数据结构", 14, 0, 15, 40)
        val state = build(TestFixtures.at(0, 11, 0), listOf(next))
        val countdown = state.countdown
        assertNotNull(countdown)
        assertTrue(countdown!!.text.startsWith("距上课"))
        assertFalse(countdown.ongoing)
        assertEquals("", state.rows[0].statusLabel)
    }

    @Test
    fun `今天没课且关闭未来课程时进入空态`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = build(TestFixtures.at(0, 11, 0), listOf(tomorrow))
        assertTrue(state.isEmpty())
        assertNull(state.countdown)
        assertEquals("今天没有课", state.emptyTitle)
        assertTrue(state.emptySub.contains("明天"))
    }

    @Test
    fun `开启未来课程后今天没课也能列出明天`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = build(
            TestFixtures.at(0, 11, 0),
            listOf(tomorrow),
            style = Style(upcoming = true)
        )
        assertEquals(1, state.rows.size)
        assertTrue(state.rows[0].place.contains("明天"))
        assertTrue(state.rows[0].place.contains("教1-408"))
    }

    @Test
    fun `完全没数据时提示去导入`() {
        val state = build(TestFixtures.at(0, 11, 0), emptyList())
        assertTrue(state.isEmpty())
        assertEquals("还没有导入课表", state.emptyTitle)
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
    fun `考试身份原样进入状态由渲染层换成危险色`() {
        val exam = TestFixtures.session("高等数学", 14, 0, 16, 0, kind = Kind.EXAM)
        val state = build(TestFixtures.at(0, 13, 0), listOf(exam))
        assertEquals(Kind.EXAM, state.rows[0].kind)
        assertEquals("考试", state.rows[0].kind.label)
    }

    @Test
    fun `倒计时缺席时段头显示周次与今日节数`() {
        val done = TestFixtures.session("早课", 8, 0, 9, 0)
        val state = build(
            TestFixtures.at(0, 12, 0),
            listOf(done),
            semester = Semester("2026-12-01", 20)
        )
        assertTrue(state.isEmpty())
        assertNull(state.countdown)
        assertEquals("今天的课上完了", state.emptyTitle)
        assertTrue(state.metaText.startsWith("第 2 周"))
        assertTrue(state.metaText.contains("今天 1 节"))
    }
}
