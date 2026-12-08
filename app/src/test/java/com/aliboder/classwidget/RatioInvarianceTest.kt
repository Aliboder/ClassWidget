package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.widget.WidgetSizing
import com.aliboder.classwidget.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 尺寸一致性（2026-12-08 改为档位制，对应官方 flexible layouts 口径）：
 *   · 同一宽度档位内，所有尺寸完全一致（同档设备长得一模一样）；
 *   · 跨档之间按固定比例（0.84 / 1.00 / 1.18 …），不会出现"半档"畸变。
 */
class RatioInvarianceTest {

    @Test
    fun 同一档位内缩放系数一致() {
        assertEquals(WidgetSpec.scale(340), WidgetSpec.scale(395), 0.0001f)
        assertEquals(WidgetSpec.scale(420), WidgetSpec.scale(470), 0.0001f)
    }

    @Test
    fun 跨档位按固定比例递增() {
        val s3 = WidgetSpec.scale(300)
        val s4 = WidgetSpec.scale(360)
        val s5 = WidgetSpec.scale(420)
        assertTrue("档位应递增", s3 < s4 && s4 < s5)
        assertTrue("档位间距约 18%", s5 / s4 < 1.25f)
    }

    @Test
    fun 同档位内布局参数完全相同() {
        val a = WidgetSizing.plan(340, 380, Style())
        val b = WidgetSizing.plan(395, 380, Style())
        assertEquals(a.scale, b.scale, 0.0001f)
        assertEquals(a.padDp, b.padDp)
        assertEquals(a.cardHeightDp, b.cardHeightDp)
    }
}
