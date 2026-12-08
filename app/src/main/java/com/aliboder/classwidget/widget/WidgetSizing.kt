package com.aliboder.classwidget.widget

import com.aliboder.classwidget.data.Style

/**
 * 组件尺寸模型：**等比缩放 + 截断**。
 *
 *   k = 组件宽dp / 375（见 WidgetSpec.scale）—— 唯一缩放系数；
 *   高度只决定「放得下几张整卡」，放不下的部分自然被组件边界裁掉（用户定稿：不为了塞满而缩放）。
 */
object WidgetSizing {
    const val MAX_ROWS = 6

    data class Plan(
        val rows: Int,
        /** 全局缩放系数（字号/内距/胶囊/圆角都乘它） */
        val scale: Float,
        /** 卡片设计高度（未乘 k） */
        val cardHeightDp: Int,
        val gapDp: Int,
        val padDp: Int,
        val headerHeightDp: Int,
        val showFooter: Boolean
    )

    fun plan(widthDp: Int, heightDp: Int, style: Style): Plan {
        val k = WidgetSpec.scale(widthDp) * (style.fontPercent.coerceIn(80, 130) / 100f)
        val h = if (heightDp > 0) heightDp.toFloat() else 190f

        val pad = (12f * k).toInt().coerceIn(6, 24)
        val headerH = ((WidgetSpec.HEADER_DATE + WidgetSpec.HEADER_GAP + 8f) * k).toInt().coerceIn(20, 56)
        val footerH = ((WidgetSpec.FOOTER + 8f) * k).toInt()
        val showFooter = h >= (170f * k)
        val gap = (WidgetSpec.CARD_GAP * k).toInt().coerceIn(3, 14)
        val cardH = ((WidgetSpec.CARD_MIN_H + 4f) * k).toInt().coerceIn(40, 150)

        val avail = (h - pad * 2 - headerH - (if (showFooter) footerH else 0)).toInt().coerceAtLeast(40)
        // 只放整卡：放不下的部分由组件边界裁掉（比例不妥协）
        val rows = (((avail + gap) / (cardH + gap)).coerceAtLeast(1)).coerceAtMost(MAX_ROWS)

        return Plan(rows, k, WidgetSpec.CARD_MIN_H.toInt(), gap, pad, headerH, showFooter)
    }
}
