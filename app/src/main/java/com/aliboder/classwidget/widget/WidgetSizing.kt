package com.aliboder.classwidget.widget

import com.aliboder.classwidget.data.Style

/**
 * 组件尺寸模型（第一性原理）：
 *
 * 桌面只告诉我们「占了几格」，不告诉真实像素：各 ROM 的格子是 60~80dp、内距 0~16dp，
 * 所以**不能**按固定 dp 猜高度，只能按「拿到的宽高」推导一套比例。
 *
 * 三条规则：
 *   ① 一个基准：设计稿按 4 列 × 2 行 ≈ 340 × 190dp；实际 width/height 与它相除得到 k；
 *   ② 一切都乘 k：字号、内距、间距、卡片最小高度（这样「大组件大字、小组件小字」永远成立）；
 *   ③ 行数由「可用高度 ÷ 最小可读卡片高」决定，卡片再等分剩余高度（不会半张卡被裁）。
 */
object WidgetSizing {
    /** ⚠️ 必须与 widget_schedule.xml 里实际生成的卡片数一致（6 张） */
    const val MAX_ROWS = 6
    const val REF_W = 340f
    const val REF_H = 190f

    data class Plan(
        /** 能放几张卡 */
        val rows: Int,
        /** 整体比例（字号 / 内距 / 间距都要乘它） */
        val scale: Float,
        /** 每张卡的目标高度（dp） */
        val cardHeightDp: Int,
        /** 卡片间距（dp） */
        val gapDp: Int,
        /** 组件内容内距（dp） */
        val padDp: Int,
        val headerHeightDp: Int,
        val showFooter: Boolean
    )

    fun plan(widthDp: Int, heightDp: Int, style: Style): Plan {
        val w = if (widthDp > 0) widthDp.toFloat() else REF_W
        val h = if (heightDp > 0) heightDp.toFloat() else REF_H

        // 宽高各自相对基准的比例，取小的那个：任何一个方向挤，整体就缩
        val kW = w / REF_W
        val kH = h / REF_H
        val base = minOf(kW, kH).coerceIn(0.82f, 1.5f)
        val user = style.fontPercent.coerceIn(70, 150) / 100f
        val scale = (base * user).coerceIn(0.75f, 1.7f)

        val pad = (12f * base).toInt().coerceIn(8, 22)
        val headerH = (30f * scale).toInt().coerceIn(24, 48)
        val sepGap = (10f * base).toInt().coerceIn(6, 16)
        val footerH = if (h >= 260f * base) (18f * base).toInt().coerceIn(14, 28) else 0
        val showFooter = footerH > 0

        val avail = (h - pad * 2 - headerH - sepGap - footerH).toInt().coerceAtLeast(40)
        val gap = (6f * base).toInt().coerceIn(4, 12)
        // 最小可读卡片高：正文字号 ~14sp、上下内距 ~8+8、副行 ~14 → 48sp 左右
        val cardMin = if (style.cardHeight > 0) {
            (style.cardHeight * user).toInt().coerceIn(56, 160)
        } else {
            (60f * scale).toInt().coerceIn(52, 160)
        }

        val rows = (((avail + gap) / (cardMin + gap)).coerceAtLeast(1)).coerceAtMost(MAX_ROWS)
        val cardH = ((avail - (rows - 1) * gap) / rows).coerceAtLeast(38)

        return Plan(rows, scale, cardH, gap, pad, headerH, showFooter)
    }
}
