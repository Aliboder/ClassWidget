package com.aliboder.classwidget.widget

import com.aliboder.classwidget.data.Style

/**
 * 尺寸模型：等比缩放 + 三档高度预算。
 *
 * k 只由宽度决定（WidgetSpec.scale）；高度只决定「放得下几张整卡」。
 * 三档（用户 2026-12-08 定稿）：
 *   ① 正常：段头 1.0、留白 1.0、显示页脚
 *   ② 紧凑：段头 0.65、留白 0.7、仍显示页脚
 *   ③ 极紧凑：段头 0.65、留白 0.7、**隐藏页脚**（页脚占一行，优先换课程卡）
 * 取「能达到 2 张整卡」的最低档；达不到就保持 ①。
 */
object WidgetSizing {
    const val MAX_ROWS = 6

    data class Plan(
        val rows: Int,
        /** 全局缩放系数（字号/内距/胶囊都乘它） */
        val scale: Float,
        val cardHeightDp: Int,
        val gapDp: Int,
        val padDp: Int,
        val headerHeightDp: Int,
        /** 段头压缩比例（1=正常，0.65=紧凑） */
        val headerScale: Float,
        val showFooter: Boolean
    )

    fun plan(widthDp: Int, heightDp: Int, style: Style, textScale: Float = 1f): Plan {
        val k = WidgetSpec.scale(widthDp) * (style.fontPercent.coerceIn(80, 130) / 100f)
        val h = if (heightDp > 0) heightDp.toFloat() else 190f

        val pad = (12f * k).toInt().coerceIn(6, 24)
        val headerH = ((WidgetSpec.HEADER_DATE + WidgetSpec.HEADER_GAP + 5f) * k).toInt().coerceIn(18, 52)
        val footerH = ((WidgetSpec.FOOTER + 8f) * k).toInt()
        val gap = (WidgetSpec.CARD_GAP * k).toInt().coerceIn(3, 14)
        // 卡高按「文字缩放」算：字体放大后一张卡真的更高，行数必须相应减少
        // 预算用**精确卡高**：+4dp 是给卡片自身防裁的余量，不能算进「能放几张」，
        // 否则临界高度上会少算一张（实测差 1~2dp 就丢一格）。
        val cardH = (WidgetSpec.CARD_MIN_H * k * textScale.coerceIn(0.85f, 1.6f)).toInt().coerceIn(36, 200)

        fun rowsWith(hd: Int, padV: Int, footer: Boolean): Int {
            val avail = (h - padV * 2 - hd - (if (footer) footerH else 0)).toInt()
            return (((avail + gap) / (cardH + gap)).coerceAtLeast(1)).coerceAtMost(MAX_ROWS)
        }

        val compactHeader = (headerH * 0.65f).toInt()
        val compactPad = (pad * 0.7f).toInt()
        // 2026-12-08 用户要求：去掉底部小字（页脚）。固定不显示，全部高度让给课程卡。
        val wantFooter = false

        // ① 正常档
        var rows = rowsWith(headerH, pad, wantFooter)
        var header = headerH
        var headerScale = 1f
        var outerPad = pad
        var showFooter = wantFooter

        // ② 紧凑档（段头/留白缩小，页脚保留）
        if (rows < 2) {
            val r2 = rowsWith(compactHeader, compactPad, wantFooter)
            if (r2 > rows) {
                rows = r2; header = compactHeader; headerScale = 0.65f; outerPad = compactPad
            }
        }
        // ③ 极紧凑档（再把页脚让出来）
        if (rows < 2) {
            val r3 = rowsWith(compactHeader, compactPad, false)
            if (r3 > rows) {
                rows = r3; header = compactHeader; headerScale = 0.65f; outerPad = compactPad
                showFooter = false
            }
        }

        return Plan(rows, k, WidgetSpec.CARD_MIN_H.toInt(), gap, outerPad, header, headerScale, showFooter)
    }
}
