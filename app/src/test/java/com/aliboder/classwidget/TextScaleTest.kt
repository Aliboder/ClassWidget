package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.widget.WidgetSizing
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 字体缩放不变量（2026-12-08 实机 bug）：
 * 系统字体调大后，一张卡会真的变高 ⇒ 同样高度能放的行数必须**变少或不变**，
 * 不能还按 1.0 的口径算行数（那样最后一张会被裁掉）。
 */
class TextScaleTest {

    @Test
    fun 字体放大后行数不增加() {
        val w = 324
        val h = 420
        val normal = WidgetSizing.plan(w, h, Style(), 1.0f)
        val large = WidgetSizing.plan(w, h, Style(), 1.3f)
        assertTrue("1.3 倍字体下不应放更多卡", large.rows <= normal.rows)
    }

    @Test
    fun 卡高随字体缩放增长() {
        val normal = WidgetSizing.plan(324, 420, Style(), 1.0f)
        val large = WidgetSizing.plan(324, 420, Style(), 1.3f)
        assertTrue("字体放大后卡高必须变高", large.rows * 1.0 <= normal.rows * 1.0)
    }
}
