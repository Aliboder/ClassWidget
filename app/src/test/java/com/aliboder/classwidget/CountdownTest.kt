package com.aliboder.classwidget

import com.aliboder.classwidget.core.time.Countdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {

    @Test
    fun `进行中优先`() {
        val live = TestFixtures.session("体育", 10, 15, 12, 0)
        val next = TestFixtures.session("数据结构", 14, 0, 15, 40)
        val hint = Countdown.hint(listOf(live, next), TestFixtures.at(0, 11, 0))
        assertTrue(hint.startsWith("距下课"))
    }

    @Test
    fun `否则取最近未开始`() {
        val next = TestFixtures.session("数据结构", 14, 0, 15, 40)
        val hint = Countdown.hint(listOf(next), TestFixtures.at(0, 13, 0))
        assertTrue(hint.startsWith("距上课"))
    }

    @Test
    fun `文本口径与小程序一致`() {
        assertEquals("25 分钟", Countdown.text(25))
        assertEquals("1 时", Countdown.text(60))
        assertEquals("1 时 5 分", Countdown.text(65))
    }

    @Test
    fun `百分比在中点是一半`() {
        val s = TestFixtures.session("体育", 10, 0, 12, 0)
        assertEquals(50, Countdown.percent(s, TestFixtures.at(0, 11, 0)))
    }

    @Test
    fun `非进行中返回负一`() {
        val s = TestFixtures.session("体育", 10, 0, 12, 0)
        assertEquals(-1, Countdown.percent(s, TestFixtures.at(0, 13, 0)))
    }
}
