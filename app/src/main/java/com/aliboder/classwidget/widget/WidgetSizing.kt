package com.aliboder.classwidget.widget

import com.aliboder.classwidget.data.Style

/**
 * 尺寸档：桌面格子高度 → 行数 / 字号 / 是否显示页脚。
 * ⚠️ 字号**只分三档**（不连续缩放）：不同 ROM 的格子高度不同，连续缩放会让「同一个 4×2」字不一样大。
 */
object WidgetSizing {
    const val MAX_ROWS = 6

    /** 表头 + 分隔 + 上下内边距的固定开销（dp） */
    private const val CHROME_DP = 40f
    /** 页脚占位（dp） */
    private const val FOOTER_DP = 20f
    /** 默认行高（dp） */
    private const val ROW_DP = 62f

    fun showFooter(heightDp: Int): Boolean = heightDp >= 300

    fun compact(heightDp: Int): Boolean = heightDp < 200

    fun rowsFor(heightDp: Int, style: Style): Int {
        if (heightDp <= 0) return 2
        val usable = heightDp - CHROME_DP - if (showFooter(heightDp)) FOOTER_DP else 0f
        val unit = if (style.cardHeight > 0) style.cardHeight.toFloat() else ROW_DP
        // 向下取整：宁可少显示一张，也不要让最后一张被裁掉
        return Math.floor((usable / unit).toDouble()).toInt().coerceIn(1, MAX_ROWS)
    }

    /** 字号倍数：三档 × 用户字号百分比 */
    fun fontScale(heightDp: Int, fontPercent: Int): Float {
        val bucket = when {
            heightDp < 200 -> 0.95f
            heightDp < 300 -> 1.0f
            heightDp < 420 -> 1.12f
            else -> 1.25f
        }
        return (bucket * (fontPercent.coerceIn(70, 150) / 100f)).coerceIn(0.8f, 1.7f)
    }

    /** 固定卡片高度模式下，每行实际高度（dp）；0 表示按内容自适应 */
    fun rowHeightDp(style: Style): Int = if (style.cardHeight > 0) style.cardHeight else 0
}
