package com.aliboder.classwidget.widget

/**
 * 组件设计规格（唯一真相）—— 逐项抄自小程序 timeline 的 wxss，按 1rpx = 0.5dp 换算。
 *
 * 硬规则：组件里**所有**尺寸 = 本表数值 × k，k = 组件宽dp / 375。
 *   · 只有一个自由度 k；
 *   · 高度不参与计算；高度只决定「放得下几张整卡」，放不下的部分被裁掉（用户 2026-12-08 定稿）。
 * ⛔ 不许在别处再写魔法数字：字号、内距、胶囊、圆角、色条、图标全部从这里取。
 */
object WidgetSpec {
    /** 小程序设计基准宽（750rpx 宽屏 → 375dp） */
    const val BASE_WIDTH_DP = 375f

    // ---- 段头 ----
    const val HEADER_DATE = 15f      // 收紧：17 → 15
    const val HEADER_WEEK = 11.5f    // 收紧：13 → 11.5
    const val HEADER_COUNT = 10f     // 收紧：11 → 10
    const val HEADER_GAP = 4f        // 收紧：6 → 4

    // ---- 卡片 ----
    const val CARD_PAD_V = 5f        // 10rpx
    const val CARD_PAD_R = 9f        // 18rpx
    const val CARD_TIME_W = 60f      // 120rpx（时间列让位）
    const val CARD_RADIUS = 10f      // 20rpx
    const val CARD_GAP = 8f          // 16rpx
    const val CARD_MIN_H = 53f       // 106rpx

    // ---- 左时间列 ----
    const val PILL_W = 56f           // 112rpx
    const val PILL_START_H = 20f     // 40rpx
    const val PILL_END_H = 18f       // 36rpx
    const val PILL_RADIUS = 6f       // 12rpx
    const val PILL_TEXT = 12f        // 24rpx
    const val PILL_TEXT_SMALL = 10.5f
    const val DASH_W = 1f            // 2rpx
    const val DASH_H = 5f            // 10rpx
    const val STRIP_W = 4f           // 8rpx

    // ---- 内容区 ----
    const val TITLE = 17f            // 34rpx
    const val META = 11.5f           // 23rpx
    const val ICON = 13f             // 26rpx
    const val META_GAP = 2f

    // ---- 标签 ----
    const val TAG_H = 19f            // 38rpx
    const val TAG_PAD_H = 9f         // 18rpx
    const val TAG_TEXT = 10.5f       // 21rpx

    // ---- 页脚 ----
    const val FOOTER = 10.5f

    /**
     * 缩放档位（官方 flexible layouts 口径：widget 按尺寸档位设计，而不是连续等比）。
     * 同一档位内所有尺寸完全相同 ⇒ 同档设备长得一模一样，跨档也只差一档。
     * 分档依据：宽度（dp），阈值取自常见格子宽度（70dp/格）。
     */
    fun scale(widthDp: Int): Float {
        val w = if (widthDp > 0) widthDp.toFloat() else 340f
        return when {
            w < 250f -> 0.66f   // 2 列
            w < 320f -> 0.84f   // 3 列
            w < 400f -> 1.00f   // 4 列（基准）
            w < 480f -> 1.18f   // 5 列
            w < 560f -> 1.36f   // 6 列
            else -> 1.54f       // 平板/更宽
        }
    }
}
