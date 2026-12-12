package com.aliboder.classwidget.widget2.spec

/**
 * 组件设计令牌 —— **唯一基准是小程序时间线视图的 wxss**。
 *
 * 口径（2026-12-12 用户定稿：「时间线视图的等比例放缩」）：
 *   · 组件 = 小程序 `components/views/timeline` 的等比缩放，只有一个自由度 s = 组件宽 / 375；
 *   · 本表数值 = 小程序 rpx 值 ÷ 2（750rpx 宽屏 = 375dp），单位 dp；
 *   · 实际下发 = 本表数值 × s（文字再交给 SP 让系统字体缩放接管）。
 *
 * ⛔ 改任何一个数字，先回去看小程序对应的 wxss 行；注释里标了出处。
 * ⛔ 其它文件不许再写裸的 dp 数字：字号、内距、胶囊、圆角、色条、图标全部从这里取。
 */
object WidgetTokens {

    /** 小程序设计基准宽（750rpx → 375dp）。 */
    val BASE_WIDTH_DP = 375f

    /** 桌面没有上报尺寸时的兜底。 */
    val DEFAULT_WIDTH_DP = 340
    val DEFAULT_HEIGHT_DP = 190

    /** 布局里预置的课程卡数量上限。 */
    val MAX_ROWS = 6

    /** s 的允许区间。 */
    val MIN_SCALE = 0.25f
    val MAX_SCALE = 4f

    /** 编辑器字号百分比允许区间（只作用于字号）。 */
    val MIN_FONT_PERCENT = 85
    val MAX_FONT_PERCENT = 120
    val FONT_PERCENT_BASE = 100f

    /**
     * 系统字体缩放（scaledDensity / density）允许区间。
     * ⚠️ 这个上下限**必须覆盖系统真实取值**：SP 文字是按系统缩放渲染的，盒子的换算若被
     *    夹在更小的区间里，字就会比盒子高 —— 1.8 倍字体时卡片会被削掉一行（2026-12-12 实测）。
     *    Android 14 起系统最大给到 2.0，这里按 2.0 兜底。
     */
    val MIN_TEXT_SCALE = 0.8f
    val MAX_TEXT_SCALE = 2.0f

    val ALPHA_PERCENT_BASE = 100f

    // ---------- 页面 ----------
    /** 页面左右边距：--sp-4 = 32rpx。 */
    /**
     * 左右内距：小程序 `.cards / .timeline` 的 `--sp-4` = 32rpx = 16dp。
     * 上下**不是**同一个值：小程序顶部只有 `--sp-1` = 8rpx = 4dp，底部为 0。
     * （2026-12-12 用户反馈「手机上下边距变宽」——就是因为上下也用了 16dp。）
     */
    val PAGE_PAD = 16f
    val PAGE_PAD_TOP = 4f
    val PAGE_PAD_BOTTOM = 4f
    /** 段头 → 首卡：.cards 的 padding-top --sp-2 = 16rpx。 */
    val CARDS_PAD_TOP = 8f
    /** 卡片之间：.cardx 的 margin-bottom --sp-2 = 16rpx。 */
    val CARD_GAP = 8f

    // ---------- 段头（.sec-hd） ----------
    /** 日期：--fs-headline 34rpx。 */
    val HEAD_DATE = 17f
    /** 竖线：--fs-label 26rpx。 */
    val HEAD_SEP = 13f
    /** 周几：--fs-body 30rpx。 */
    val HEAD_WEEKDAY = 15f
    /** 第 N 周：25.5rpx（--fs-body × 0.85）。 */
    val HEAD_WEEK = 12.75f
    /** 段头行高：--lh-headline 1.35。 */
    val HEAD_LINE = 1.35f
    /** 日期 / 竖线 / 周几 之间：--sp-1 = 8rpx。 */
    val HEAD_GAP = 4f
    /** 周次右边距：8rpx（字形右侧留白矫正）。 */
    val HEAD_WEEK_MARGIN = 4f

    // ---------- 现在标线（.now） ----------
    /** 行高 = 倒计时胶囊高 36rpx。 */
    val NOW_H = 18f
    val NOW_DOT = 7f
    val NOW_RAIL = 1.5f
    /** 元素之间 gap：14rpx。 */
    val NOW_GAP = 7f
    /** 胶囊左右内边距：14rpx。 */
    val NOW_HINT_PAD = 7f
    /** 标线文字：--fs-caption 22rpx。 */
    val NOW_TEXT = 11f
    /** 标线底部留白：--sp-2 = 16rpx。 */
    val NOW_PAD_BOTTOM = 8f

    // ---------- 课程卡（.card / .cardx） ----------
    /** 设计卡高：内容 92.9rpx + 上下内边距 20rpx = 112.9rpx。 */
    val CARD_H = 56.45f
    /**
     * 上下内边距：设计值 10rpx = 5dp，但卡片现在由内容撑高，视觉上偏松 ——
     * 用户反馈「单个事件的上下宽度收窄一点」，按 7rpx ≈ 3.5dp 收。
     */
    val CARD_PAD_V = 3.5f
    /** 右内边距：18rpx。 */
    val CARD_PAD_R = 9f
    /** 卡片圆角：--r-3 = 24rpx。 */
    val CARD_RADIUS = 12f
    /** 渲染卡高 +1dp 防裁余量（不进行数预算）。 */
    val CARD_HEIGHT_EPSILON = 1f
    /** 课名行 → 地点行：10rpx。 */
    val CARD_CONTENT_GAP = 5f
    /** 课名：--fs-headline 34rpx。 */
    val CARD_TITLE = 17f
    /** 地点 / 教师：--fs-label 26rpx。 */
    val CARD_META = 13f
    /**
     * 地点行最小高度：设计 36rpx = 18dp，是为了「无地点时也占位、卡高恒定」。
     * 卡片改成内容撑高以后这个占位只会让卡变松，按 13sp 的实际行高收到 14dp。
     */
    val CARD_META_MIN_H = 14f
    /** 地点行元素间距：--sp-1 = 8rpx。 */
    val CARD_META_GAP = 4f
    /** 图标：26rpx。 */
    val ICON = 13f
    /** 图标与文字：6rpx。 */
    val ICON_GAP = 3f
    /** 课名与标签：--sp-2 = 16rpx。 */
    val TITLE_TAG_GAP = 8f
    /** 两个标签之间：8rpx。 */
    val TAG_GAP = 4f

    // ---------- 左时间列（.card__tm / .tm-pill / .tm-dash） ----------
    /** 时间列左距：14rpx。 */
    val TCOL_LEFT = 7f
    /** 时间列宽：78rpx。 */
    val TCOL_W = 39f
    /** 胶囊高：34rpx。 */
    val PILL_H = 17f
    /** 胶囊左右内边距：8rpx。 */
    val PILL_PAD = 4f
    /** 胶囊上下内边距：2rpx（原 2dp，为给「胶囊离卡边」腾地方收到 1dp）。 */
    val PILL_PAD_V = 1f
    /** 胶囊文字：--fs-caption 22rpx。 */
    val PILL_TEXT = 11f
    /** 连接线：3rpx 宽 × 8rpx 长，**一段**（原来是两段，看着像断开的两个点）。 */
    val DASH_W = 1.5f
    val DASH_H = 4f
    /**
     * 时间列上下内缩：胶囊不再顶到卡片内边。
     * 卡片高度 = max(文字列, 时间列) + 上下内距，时间列天生更高 ⇒ 不加这个胶囊就会贴着卡边。
     */
    val TCOL_INSET = 3f
    /** 虚线与上下胶囊：5rpx。 */
    val DASH_MARGIN = 2.5f
    /** 开始胶囊的课程色淡底比例（palette.fadeOf(col, 0.30)）。 */
    val PILL_TINT_ALPHA = 0.30f
    /** 进行中进度填充：palette.fadeOf(col, 0.38)。 */
    val FILL_ALPHA = 0.38f

    // ---------- 课程色条（.card__strip） ----------
    /** 时间列右缘 → 色条：8rpx。 */
    val STRIP_GAP_LEFT = 4f
    /** 色条宽：12rpx。 */
    val STRIP_W = 6f
    /** 色条上下内缩：12rpx。 */
    val STRIP_INSET = 6f
    /** 色条 → 内容区：8rpx。 */
    val STRIP_GAP_RIGHT = 4f
    /** 色条圆角：6rpx（= 宽度一半，视觉是胶囊）。 */
    val STRIP_RADIUS = 3f

    // ---------- 标签（.tg） ----------
    /** 标签高：38rpx。 */
    val TAG_H = 19f
    /** 标签左右内边距：18rpx。 */
    val TAG_PAD_H = 9f
    /** 标签文字：--fs-caption 22rpx。 */
    val TAG_TEXT = 11f

    // ---------- 卡面装饰 ----------
    /** 顶部高光条左右内缩：20rpx。 */
    val SHEEN_INSET = 10f
    /** 玻璃细边 / 进行中描边宽度：1px → 1dp。 */
    val EDGE_W = 1f
    /** 已结束卡片：色条 35% / 时间胶囊 55%（.card--past）。 */
    val PAST_STRIP_ALPHA = 0.35f
    val PAST_PILL_ALPHA = 0.55f
    /** 空态：上下内边距 --sp-2、左右 --sp-4（.empty）。 */
    val EMPTY_TEXT = 11f
    val EMPTY_PAD_V = 8f
    val EMPTY_PAD_H = 16f
    val EMPTY_LINE = 1.45f
}
