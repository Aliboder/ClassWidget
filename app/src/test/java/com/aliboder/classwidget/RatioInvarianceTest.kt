package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.widget.WidgetSizing
import com.aliboder.classwidget.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 等比不变量（2026-12-08 用户定稿）：
 *   组件 = 小程序时间线整体缩放 ⇒ **卡片宽高比必须恒定**。
 *   卡片宽 = 组件宽 − 2×外留白；卡片高 = 卡高设计值 × s；s = 组件宽 / 375。
 *   只要 s 连续（不分档），比值就是常数。
 */
class RatioInvarianceTest {

    private fun ratio(widthDp: Int): Double {
        val plan = WidgetSizing.plan(widthDp, 400, Style())
        val cardW = widthDp - 2 * plan.padDp
        val cardH = WidgetSpec.CARD_MIN_H.toDouble() * plan.scale
        return cardW / cardH
    }

    @Test
    fun 任意宽度下卡片宽高比恒定() {
        val base = ratio(375)
        for (w in intArrayOf(200, 250, 300, 340, 375, 420, 480, 560, 640)) {
            val drift = Math.abs(ratio(w) - base) / base
            assertTrue("宽 " + w + "dp 比例漂移 " + drift + " 过大", drift < 0.06)
        }
    }

    @Test
    fun 缩放倍率随宽度连续增长() {
        assertTrue(WidgetSpec.scale(300) < WidgetSpec.scale(360))
        assertTrue(WidgetSpec.scale(360) < WidgetSpec.scale(420))
    }
}
