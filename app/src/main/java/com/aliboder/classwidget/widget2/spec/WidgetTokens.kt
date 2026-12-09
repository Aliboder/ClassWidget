package com.aliboder.classwidget.widget2.spec

/**
 * 组件设计令牌（单位：dp / sp 基准）—— widget2 内所有尺寸的**唯一来源**。
 *
 * 口径（2026-12-08 定稿，不要改回分档）：
 *   · 只有一个自由度 s：s = 组件宽 / 375；
 *   · 高度不参与缩放，只决定「放得下几张整卡」；
 *   · 所有尺寸 = 本表数值 × s × 系统字体缩放（带文字的盒子必须乘 scaledDensity，否则字放大后会被裁）。
 * ⛔ 其它文件不许再写裸的 dp 数字：字号、内距、胶囊、圆角、色条、图标全部从这里取。
 */
object WidgetTokens {

    /** 小程序设计基准宽（750rpx 宽屏 → 375dp）。 */
    val BASE_WIDTH_DP = 375f

    /** 桌面没有上报尺寸时的兜底（与旧实现一致）。 */
    val DEFAULT_WIDTH_DP = 340
    val DEFAULT_HEIGHT_DP = 190

    /** 布局里预置的课程卡数量上限。 */
    val MAX_ROWS = 6

    /** s 的允许区间（连续缩放，禁止分档）。 */
    val MIN_SCALE = 0.5f
    val MAX_SCALE = 4f

    /** 编辑器字号百分比允许区间（统一/精细共用；卡高固定，所以上限压到 120%）。 */
    val MIN_FONT_PERCENT = 85
    val MAX_FONT_PERCENT = 120
    val FONT_PERCENT_BASE = 100f

    /** 系统字体缩放（scaledDensity / density）允许区间。 */
    val MIN_TEXT_SCALE = 0.85f
    val MAX_TEXT_SCALE = 1.6f

    /** 百分比 → 0..1 的换算基准。 */
    val ALPHA_PERCENT_BASE = 100f

    // ---- 外留白 ----
    val OUTER_PAD = 12f
    val BODY_PAD_TOP = 10f
    val BODY_TOP_RATIO = BODY_PAD_TOP / OUTER_PAD
    val MIN_OUTER_PAD = 6f
    val MAX_OUTER_PAD = 24f

    // ---- 段头（日期 / 周几 / 倒计时）----
    val HEADER_DATE = 15f
    val HEADER_WEEK = 11.5f
    val HEADER_COUNT = 10f
    val HEADER_GAP = 4f
    /** 段头一行除文字外的行高冗余（旧实现里的 +5dp）。 */
    val HEADER_SLACK = 5f
    /** 紧凑档：段头 × 0.65、外留白 × 0.7。 */
    val HEADER_COMPACT_SCALE = 0.65f
    val PAD_COMPACT_SCALE = 0.7f
    val MIN_HEADER = 18f
    val MAX_HEADER = 52f
    /** 少于这么多张整卡时，尝试紧凑档。 */
    val COMPACT_TRIGGER_ROWS = 2

    // ---- 课程卡 ----
    val CARD_PAD_V = 5f
    val CARD_PAD_R = 9f
    val CARD_TIME_W = 60f
    val CARD_RADIUS = 10f
    val CARD_GAP = 8f
    /** 设计卡高（106rpx = 53dp）；行数预算按它算，绝不拉伸。 */
    val CARD_MIN_H = 53f
    /** 渲染卡高时 +1dp 的防裁余量；⚠️ 不计入行数预算，否则临界高度会少算一张。 */
    val CARD_HEIGHT_EPSILON = 1f
    val MIN_CARD_GAP = 3f
    val MAX_CARD_GAP = 14f
    val CARD_ALPHA_DIM = 0.55f
    /** RemoteViews.setViewLayoutMargin 的 bottom 边序号。 */
    val MARGIN_EDGE_BOTTOM = 3

    // ---- 左时间列 ----
    val PILL_W = 56f
    val PILL_START_H = 20f
    val PILL_END_H = 18f
    val PILL_RADIUS = 6f
    val PILL_TEXT = 12f
    val PILL_TEXT_END = 11f
    val DASH_W = 1f
    val DASH_H = 5f
    val STRIP_W = 4f
    /** 开始胶囊的课程色淡底比例。 */
    val CHIP_TINT_ALPHA = 0.18f

    // ---- 内容区 ----
    val TITLE = 17f
    val META = 11.5f
    val ICON = 13f
    val META_GAP = 2f

    // ---- 标签 ----
    val TAG_H = 19f
    val TAG_PAD_H = 9f
    val TAG_TEXT = 10.5f

    // ---- 页脚（2026-12-08 起停用：腾出的高度全部给课程卡）----
    val FOOTER = 10.5f
    val FOOTER_GAP = 8f
    val SHOW_FOOTER = false
}
