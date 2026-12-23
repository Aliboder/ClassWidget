package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.widget2.spec.FontPercents
import com.aliboder.classwidget.widget2.spec.SizeOverrides
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 尺寸不变量（锁死历史踩过的坑）：
 *   ① s = 宽/375 连续变化，卡高按 111.9rpx 等比（卡宽高比恒为 343 / 55.95）；
 *   ② 行数预算不越界（整卡 floor，绝不拉伸），且必须把段头 / 现在标线 / 段前留白算进去；
 *   ③ 系统字体放大后行数只能变少或不变；
 *   ④ 手动校准宽度是缩放基准；
 *   ⑤ 行数预算不能混入防裁余量（否则临界高度少算一张）；
 *   ⑥ 页面留白上下 != 左右（小程序上下各 4dp、左右 16dp），预算必须分开扣。
 */
class WidgetMetricsTest {

    private fun metrics(
        width: Int,
        height: Int = 600,
        textScale: Float = 1f,
        fontPercent: Int = 100,
        showNow: Boolean = true
    ): WidgetMetrics.Metrics = WidgetMetrics.compute(
        widthDp = width,
        heightDp = height,
        tokens = WidgetTokens,
        textScale = textScale,
        overrides = SizeOverrides(
            fonts = FontPercents(fontPercent, fontPercent, fontPercent, fontPercent, fontPercent)
        ),
        showNow = showNow
    )

    @Test
    fun `任意宽度下卡宽高比恒定且 s=宽除以375`() {
        val base = metrics(375)
        assertEquals("375dp 宽时 s 必须正好是 1", 1f, base.scale, 1e-5f)
        assertEquals(WidgetTokens.CARD_H, base.cardHeightDp, 1e-4f)
        // 小程序：页边距 32rpx×2，卡宽 = 375 - 32 = 343dp；卡高 111.9rpx = 55.95dp
        assertEquals(343f / 55.95f, base.cardWidthDp / base.cardHeightDp, 1e-3f)

        for (w in 200..640) {
            val m = metrics(w)
            assertEquals("scale 必须等于 宽/375（宽 " + w + "）", w / 375f, m.scale, 1e-5f)
            assertEquals(
                "卡高必须等于 55.95 × scale（宽 " + w + "）",
                WidgetTokens.CARD_H * m.scale,
                m.cardHeightDp,
                1e-4f
            )
            assertEquals(
                "卡宽高比必须与小程序一致（宽 " + w + "）",
                343f / 55.95f,
                m.cardWidthDp / m.cardHeightDp,
                1e-3f
            )
        }
    }

    @Test
    fun `行数预算不越界`() {
        val widths = intArrayOf(110, 160, 200, 250, 320, 340, 375, 480, 640)
        val heights = intArrayOf(110, 140, 152, 190, 250, 344, 420, 560, 800)
        for (w in widths) {
            for (h in heights) {
                for (showNow in booleanArrayOf(true, false)) {
                    val m = metrics(w, h, showNow = showNow)
                    // 退化尺寸（超宽 + 超扁）连页头都放不下时只能给 0 张，此时不校验总高
                    if (m.rows == 0) continue
                    val gaps = m.rows * m.gapDp
                    val used = m.rows * m.cardHeightDp + gaps + m.headerHeightDp +
                        m.cardsPadTopDp + m.nowHeightDp + m.padTopDp + m.padBottomDp
                    assertTrue(
                        "w=" + w + " h=" + h + " now=" + showNow + " rows=" + m.rows + " used=" + used + " 超过高度",
                        used <= h + 1e-2f
                    )
                }
            }
        }
    }

    @Test
    fun `系统字体放大后行数不增加`() {
        val widths = intArrayOf(110, 200, 250, 340, 375, 480, 640)
        val heights = intArrayOf(110, 152, 190, 250, 344, 420, 560)
        for (w in widths) {
            for (h in heights) {
                val normal = metrics(w, h, textScale = 1.0f)
                val large = metrics(w, h, textScale = 1.3f)
                assertTrue(
                    "w=" + w + " h=" + h + " normal=" + normal.rows + " large=" + large.rows,
                    large.rows <= normal.rows
                )
            }
        }
    }

    @Test
    fun `用户校准宽度作为缩放基准`() {
        val m = WidgetMetrics.compute(
            widthDp = 300,
            heightDp = 400,
            tokens = WidgetTokens,
            textScale = 1f,
            overrides = SizeOverrides(widthDp = 450, heightDp = 320)
        )
        assertEquals(450, m.widthDp)
        assertEquals(320, m.heightDp)
        assertEquals(450 / 375f, m.scale, 1e-5f)
        assertEquals(WidgetTokens.CARD_H * m.scale, m.cardHeightDp, 1e-4f)
    }

    @Test
    fun `行数预算不混入防裁余量`() {
        for (n in 1..4) {
            val m = metrics(340, 800)
            // 每张卡都带底部间距（布局里 layout_marginBottom），所以是 n 份
            val needed = m.padTopDp + m.padBottomDp + m.headerHeightDp + m.cardsPadTopDp + m.nowHeightDp +
                n * (m.cardHeightDp + m.gapDp)
            val exact = Math.ceil(needed.toDouble()).toInt() + 1
            assertEquals("刚好够 " + n + " 张时必须给 " + n + " 张", n, metrics(340, exact).rows)
            assertEquals("少 2dp 需重新计算容量，至少保留首卡", maxOf(1, n - 1), metrics(340, exact - 2).rows)
        }
    }

    @Test
    fun `默认宽度高度兜底`() {
        val m = WidgetMetrics.compute(0, 0, WidgetTokens, 1f, SizeOverrides())
        assertEquals(340, m.widthDp)
        assertEquals(190, m.heightDp)
    }

    @Test
    fun `启动器的竖屏和横屏都能显示整卡`() {
        assertEquals(2, metrics(360, 224).rows)
        val wide = metrics(625, 136)
        assertEquals(1, wide.rows)
        assertTrue(wide.contentHeightDp + 0.01f >= wide.cardHeightDp + wide.gapDp)
        assertEquals(1, metrics(324, 110, textScale = 1.8f).rows)
    }
}
