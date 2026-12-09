package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.widget2.spec.FontPercents
import com.aliboder.classwidget.widget2.spec.SizeOverrides
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 字号调节的不变量（2026-12-09 用户要求）：
 *   · 统一模式 = 五项同值（不是倍率叠加）；
 *   · 卡高、行数、间距完全不受字号影响（卡高固定）；
 *   · 百分比 clamp 到 85~120。
 */
class WidgetFontTest {

    private fun m(fonts: FontPercents, w: Int = 375, h: Int = 600): WidgetMetrics.Metrics =
        WidgetMetrics.compute(w, h, WidgetTokens, 1f, SizeOverrides(fonts = fonts))

    @Test
    fun `统一模式五项倍率相同`() {
        val r = m(FontPercents(110, 110, 110, 110, 110))
        assertEquals(1.10f, r.fonts.course, 1e-4f)
        assertEquals(1.10f, r.fonts.time, 1e-4f)
        assertEquals(1.10f, r.fonts.place, 1e-4f)
        assertEquals(1.10f, r.fonts.teacher, 1e-4f)
        assertEquals(1.10f, r.fonts.tag, 1e-4f)
    }

    @Test
    fun `精细模式五项各自独立`() {
        val r = m(FontPercents(120, 85, 100, 110, 95))
        assertEquals(1.20f, r.fonts.course, 1e-4f)
        assertEquals(0.85f, r.fonts.time, 1e-4f)
        assertEquals(1.00f, r.fonts.place, 1e-4f)
        assertEquals(1.10f, r.fonts.teacher, 1e-4f)
        assertEquals(0.95f, r.fonts.tag, 1e-4f)
    }

    @Test
    fun `字号不改变卡高与行数`() {
        val small = m(FontPercents(85, 85, 85, 85, 85))
        val big = m(FontPercents(120, 120, 120, 120, 120))
        assertEquals(small.cardHeightDp, big.cardHeightDp, 1e-4f)
        assertEquals(small.cardRenderHeightDp, big.cardRenderHeightDp, 1e-4f)
    }

    @Test
    fun `百分比越界被 clamp`() {
        val r = m(FontPercents(200, 10, 120, 85, 100))
        assertEquals(1.20f, r.fonts.course, 1e-4f)
        assertEquals(0.85f, r.fonts.time, 1e-4f)
        assertTrue(r.fonts.place <= 1.20f)
    }
}
