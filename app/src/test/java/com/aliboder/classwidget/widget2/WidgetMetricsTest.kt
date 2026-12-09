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
 *   ① 任意宽度下卡片比例恒定（分档缩放会漂 → 必须连续 s=宽/375）；
 *   ② 行数预算不越界（剩余高度只放整卡，绝不拉伸/压扁）；
 *   ③ 系统字体放大后行数只能变少或不变；
 *   ④ 手动校准宽度是缩放基准；
 *   ⑤ 行数预算不能混入防裁余量（否则临界高度少算一张）。
 */
class WidgetMetricsTest {

    private fun metrics(
        width: Int,
        height: Int = 600,
        textScale: Float = 1f,
        fontPercent: Int = 100
    ): WidgetMetrics.Metrics = WidgetMetrics.compute(
        widthDp = width,
        heightDp = height,
        tokens = WidgetTokens,
        textScale = textScale,
        overrides = SizeOverrides(
            fonts = FontPercents(fontPercent, fontPercent, fontPercent, fontPercent, fontPercent)
        )
    )

    @Test
    fun `任意宽度下卡片比例恒定且 s=宽除以375`() {
        val base = metrics(375)
        val baseRatio = base.cardWidthDp / base.cardHeightDp
        for (w in 200..640) {
            val m = metrics(w)
            val ratio = m.cardWidthDp / m.cardHeightDp
            val drift = Math.abs(ratio - baseRatio) / baseRatio
            assertTrue("宽 " + w + "dp 比例漂移 " + drift + "（应 < 1%）", drift < 0.01)
            assertEquals("scale 必须等于 宽/375（宽 " + w + "）", w / 375f, m.scale, 1e-5f)
            assertEquals(
                "卡高必须等于 53 × scale（宽 " + w + "）",
                WidgetTokens.CARD_MIN_H * m.scale,
                m.cardHeightDp,
                1e-4f
            )
        }
    }

    @Test
    fun `行数预算不越界`() {
        val widths = intArrayOf(110, 160, 200, 250, 320, 340, 375, 480, 640)
        val heights = intArrayOf(110, 140, 152, 190, 250, 344, 420, 560, 800)
        for (w in widths) {
            for (h in heights) {
                val m = metrics(w, h)
                val gaps = if (m.rows > 1) (m.rows - 1) * m.gapDp else 0f
                val used = m.rows * m.cardHeightDp + gaps + m.headerHeightDp + 2f * m.padDp
                assertTrue(
                    "w=" + w + " h=" + h + " rows=" + m.rows + " used=" + used + " 超过高度",
                    used <= h + 1e-2f
                )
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
        assertEquals(WidgetTokens.CARD_MIN_H * m.scale, m.cardHeightDp, 1e-4f)
    }

    @Test
    fun `行数预算不混入防裁余量`() {
        val tall = metrics(340, 800)
        assertEquals(6, tall.rows)
        val needed = 4f * tall.cardHeightDp + 3f * tall.gapDp + tall.headerHeightDp + 2f * tall.padDp
        val exactHeight = Math.ceil(needed.toDouble()).toInt() + 1
        val at = metrics(340, exactHeight)
        assertEquals("刚好够 4 张时必须给 4 张", 4, at.rows)
        val below = metrics(340, exactHeight - 2)
        assertEquals("少 2dp 时必须只给 3 张（不能靠余量硬塞）", 3, below.rows)
    }

    @Test
    fun `默认宽度高度兜底与旧实现一致`() {
        val m = WidgetMetrics.compute(0, 0, WidgetTokens, 1f, SizeOverrides())
        assertEquals(340, m.widthDp)
        assertEquals(190, m.heightDp)
    }
}
