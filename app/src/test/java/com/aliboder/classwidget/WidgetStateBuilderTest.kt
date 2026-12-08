package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.widget.WidgetStateBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateBuilderTest {

    private val style = Style()

    private fun buildAt(now: Long, sessions: List<com.aliboder.classwidget.core.model.Session>,
                        heightDp: Int = 344, sem: Semester = Semester()) =
        WidgetStateBuilder.build(sessions, now, 340, heightDp, style, sem, TestFixtures.dotColors)

    @Test
    fun `进行中的课给出倒计时和进度`() {
        val s = TestFixtures.session("体育", 10, 15, 12, 0)
        val now = TestFixtures.at(0, 11, 0)
        val state = buildAt(now, listOf(s))
        assertNotNull(state.countdown)
        assertTrue(state.countdown!!.text.startsWith("距下课"))
        assertTrue(state.countdown!!.ongoing)
        assertTrue(state.rows[0].live)
        assertTrue(state.rows[0].kindLabel.isNotEmpty())
    }

    @Test
    fun `今天还有下一节时给距上课`() {
        val s = TestFixtures.session("数据结构", 14, 0, 15, 40)
        val now = TestFixtures.at(0, 11, 0)
        val state = buildAt(now, listOf(s))
        assertNotNull(state.countdown)
        assertTrue(state.countdown!!.text.startsWith("距上课"))
        assertTrue(!state.countdown!!.ongoing)
    }

    @Test
    fun `今天没课但要显示明天预告`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = buildAt(TestFixtures.at(0, 11, 0), listOf(tomorrow), heightDp = 344)
        assertNull(state.countdown)
        assertTrue(state.isEmpty())
        assertEquals("今天没有课", state.emptyTitle)
        assertTrue(state.emptySub.contains("明天"))
    }

    @Test
    fun `开启未来课程后今天没课也能列出明天`() {
        val tomorrow = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = WidgetStateBuilder.build(
            listOf(tomorrow), TestFixtures.at(0, 11, 0), 340, 344,
            style.copy(upcoming = true), Semester(), TestFixtures.dotColors
        )
        assertEquals(1, state.rows.size)
        assertTrue(state.rows[0].place.contains("明天"))
    }

    @Test
    fun `完全没数据时提示去导入`() {
        val state = buildAt(TestFixtures.at(0, 11, 0), emptyList())
        assertTrue(state.isEmpty())
        assertEquals("还没有导入课表", state.emptyTitle)
    }

    @Test
    fun `今天的课上完后说上完了并给下一节`() {
        val done = TestFixtures.session("早课", 8, 0, 9, 0)
        val nextDay = TestFixtures.session("运输组织学", 8, 30, 10, 5, dayOffset = 1)
        val state = buildAt(TestFixtures.at(0, 12, 0), listOf(done, nextDay))
        assertEquals("今天的课上完了", state.emptyTitle)
        assertTrue(state.emptySub.contains("明天"))
    }

    @Test
    fun `行数按高度档位收敛`() {
        val list = (0 until 8).map { i -> TestFixtures.session("课" + i, 8 + i, 0, 8 + i, 45) }
        val small = buildAt(TestFixtures.at(0, 7, 0), list, heightDp = 152)
        val big = buildAt(TestFixtures.at(0, 7, 0), list, heightDp = 344)
        assertTrue(small.rows.size <= 2)
        assertTrue(big.rows.size >= 4)
    }

    @Test
    fun `考试用考试色并且副行标考试`() {
        val exam = TestFixtures.session("高等数学", 14, 0, 16, 0, kind = Kind.EXAM)
        val state = buildAt(TestFixtures.at(0, 13, 0), listOf(exam))
        assertEquals(0xFFFF0000.toInt(), state.rows[0].barColor)
        assertEquals("考试", state.rows[0].kindLabel)
    }

    @Test
    fun `周次从学期起点推导`() {
        val state = WidgetStateBuilder.build(
            listOf(TestFixtures.session("课", 8, 0, 9, 0)), TestFixtures.at(0, 7, 0), 340, 344,
            style, Semester("2026-12-01", 20), TestFixtures.dotColors
        )
        assertTrue(state.footerLeft.startsWith("第 2 周"))
    }
}
