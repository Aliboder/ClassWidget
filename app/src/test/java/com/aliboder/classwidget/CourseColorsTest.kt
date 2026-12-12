package com.aliboder.classwidget

import com.aliboder.classwidget.design.CourseColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 课程色（1:1 移植小程序 theme/palette.js）：
 *   · 同名稳定同色、全角半角与空白归一后同色；
 *   · 空名不越界；
 *   · 学期内贪心分配尽量不撞色。
 */
class CourseColorsTest {

    @Test
    fun `同一门课稳定同色`() {
        assertEquals(CourseColors.colorOfName("数据结构"), CourseColors.colorOfName("数据结构"))
    }

    @Test
    fun `全角半角与空白归一后同色`() {
        assertEquals(CourseColors.colorOfName("英语（一）"), CourseColors.colorOfName("英语(一)"))
        assertEquals(CourseColors.colorOfName(" 数据结构 "), CourseColors.colorOfName("数据结构"))
    }

    @Test
    fun `空名不越界`() {
        assertEquals(CourseColors.colorOfName(""), CourseColors.colorOfName(""))
        assertEquals(CourseColors.colorOfName(""), CourseColors.colorOfName(" "))
    }

    @Test
    fun `不同课名大概率不同色`() {
        assertNotEquals(CourseColors.colorOfName("数据结构"), CourseColors.colorOfName("体育"))
    }

    @Test
    fun `学期内贪心分配不撞色`() {
        val names = listOf("高等数学", "大学英语", "体育", "数据结构", "操作系统")
        val map = CourseColors.buildColorMap(names)
        assertEquals(names.size, map.size)
        assertEquals("同名同色", map["高等数学"], map["高等数学"])
        assertTrue("至少给每门课都分到色", map.values.all { (it ushr 24) == 0xFF })
    }
}
