package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.widget.WidgetSizing
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 比例不变量（用户 2026-12-08 要求）：不同宽度下，卡片长宽比必须一致。
 * 卡片宽 = 组件宽 − 2×外留白；卡片高 = 53dp × k；k = 宽/375。
 * 只要 k 不封顶，这个比值就是常数。
 */
class RatioInvarianceTest {

    private fun ratio(widthDp: Int): Double {
        val plan = WidgetSizing.plan(widthDp, 400, Style())
        val cardW = widthDp - 2 * plan.padDp
        val cardH = 57.0 * plan.scale
        return cardW / cardH
    }

    @Test
    fun 不同宽度下卡片长宽比一致() {
        val widths = intArrayOf(200, 250, 324, 375, 480, 600)
        val base = ratio(375)
        for (w in widths) {
            val r = ratio(w)
            val drift = Math.abs(r - base) / base
            assertTrue("宽 " + w + "dp 的比例漂移 " + drift + " 过大", drift < 0.06)
        }
    }
}
