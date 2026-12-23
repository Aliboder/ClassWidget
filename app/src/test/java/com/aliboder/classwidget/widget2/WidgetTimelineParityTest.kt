package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.widget2.spec.WidgetTokens
import org.junit.Assert.*
import org.junit.Test

/** 对齐小程序 theme/accent.js、styles/tokens.wxss 和 components/ui/glass。 */
class WidgetTimelineParityTest {
    @Test
    fun `未配置时使用青空，保留已保存的强调色索引`() {
        assertEquals(3, Style().accentIndex)
        assertEquals(0xFF2D68FC.toInt(), WidgetPalette.of(false).primary)
        assertEquals(0xFF6E99FF.toInt(), WidgetPalette.of(true).primary)
        assertEquals(0xFF17A884.toInt(), WidgetPalette.of(false, 0).primary)
        assertEquals(0xFF3FD3AC.toInt(), WidgetPalette.of(true, 0).primary)
        for (index in Accent.PRESETS.indices) {
            val light = WidgetPalette.of(false, index)
            val dark = WidgetPalette.of(true, index)
            assertEquals(light.primary, dark.nowPill)
            for (p in listOf(light, dark)) {
                assertEquals(p.tagCourse, p.onPrimaryContainer)
                for (color in listOf(p.primary, p.nowPill, p.textVariant, p.tagExam, p.tagManual, p.tagCourse)) {
                    assertEquals("着色器只接收实色", 255, color ushr 24)
                }
            }
        }
    }

    @Test
    fun `深浅玻璃使用独立的透明度、内亮边和危险色衬底`() {
        val light = WidgetPalette.of(false)
        val dark = WidgetPalette.of(true)
        assertArrayEquals(intArrayOf(0xADFFFFFF.toInt(), 0x7AF7FAFF), light.glass)
        assertArrayEquals(intArrayOf(0x94282E39.toInt(), 0x7012161E), dark.glass)
        assertEquals(0xCCFFFFFF.toInt(), light.rim)
        assertEquals(0x29FFFFFF, dark.rim)
        assertEquals(0x7AD93025, light.dangerGlass)
        assertEquals(0xB8FF8A80.toInt(), dark.dangerGlass)
        assertEquals(0xFFB91C1C.toInt(), WidgetPalette.EXAM)
        assertNotEquals(WidgetPalette.EXAM, dark.tagExam)
        assertEquals(0.38f, WidgetTokens.FILL_ALPHA, 1e-4f)
        assertEquals(0.30f, WidgetTokens.PILL_TINT_ALPHA, 1e-4f)
        assertEquals(0.16f, light.nowOpacity, 1e-4f)
        assertEquals(0.22f, dark.nowOpacity, 1e-4f)
    }
}
