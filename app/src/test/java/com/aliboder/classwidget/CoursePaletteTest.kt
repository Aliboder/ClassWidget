package com.aliboder.classwidget

import com.aliboder.classwidget.design.CoursePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoursePaletteTest {

    @Test
    fun `同一门课稳定同色`() {
        assertEquals(CoursePalette.indexOf("数据结构"), CoursePalette.indexOf("数据结构"))
    }

    @Test
    fun `全角半角与空白归一后同色`() {
        assertEquals(CoursePalette.indexOf("英语（一）"), CoursePalette.indexOf("英语(一)"))
    }

    @Test
    fun `空名不越界`() {
        val i = CoursePalette.indexOf(null)
        assertTrue(i in 0..17)
        val j = CoursePalette.indexOf("")
        assertTrue(j in 0..17)
    }

    @Test
    fun `不同课名大概率不同色`() {
        assertNotEquals(CoursePalette.indexOf("数据结构"), CoursePalette.indexOf("体育"))
    }
}
