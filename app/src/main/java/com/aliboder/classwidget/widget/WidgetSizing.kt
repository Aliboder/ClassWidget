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
        /** 表头压缩比例（1=正常；小尺寸时压到 0.72 以多放一张卡） */
        val headerScale: Float,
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

        fun fit(hd: Int): Int {
            val avail = (h - pad * 2 - hd - (if (showFooter) footerH else 0)).toInt().coerceAtLeast(40)
            return (((avail + gap) / (cardH + gap)).coerceAtLeast(1)).coerceAtMost(MAX_ROWS)
        }

        var header = headerH
        var headerScale = 1f
        var outerPad = pad
        var rows = fit(header)

        // 小尺寸（典型 4×2，用户 2026-12-08 定稿）：段头压到 0.65 + 外留白压到 0.7，
        // 腾出来的空间优先换「第 2 张整卡」；换不到就不压（保持正常观感）。
        if (rows < 2) {
            val shrunkHeader = (headerH * 0.65f).toInt()
            val shrunkPad = (pad * 0.7f).toInt()
            val avail2 = (h - shrunkPad * 2 - shrunkHeader - (if (showFooter) footerH else 0)).toInt()
            val rows2 = (((avail2 + gap) / (cardH + gap)).coerceAtLeast(1)).coerceAtMost(MAX_ROWS)
            if (rows2 > rows) {
                header = shrunkHeader
                headerScale = 0.65f
                outerPad = shrunkPad
                rows = rows2
            }
        }
        return Plan(rows, k, WidgetSpec.CARD_MIN_H.toInt(), gap, outerPad, header, headerScale, showFooter)
    }
}
