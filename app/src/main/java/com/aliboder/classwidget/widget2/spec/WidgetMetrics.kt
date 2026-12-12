package com.aliboder.classwidget.widget2.spec

/**
 * 用户手动校准的尺寸 / 字号（来自 Style）。
 * widthDp / heightDp 为 0 表示「用桌面实际上报值」。
 */
data class SizeOverrides(
    val widthDp: Int = 0,
    val heightDp: Int = 0,
    /** 五类文字各自的百分比（统一模式时由上层填成同一个值） */
    val fonts: FontPercents = FontPercents(),
    /**
     * 实测出来的卡高（dp）；0 = 用设计值 112.9rpx。
     * ⚠️ 为什么要有它：设计卡高是「按小程序比例」算的，但**字体的实际行高因机而异**（中文字体
     * 上行/下行比 Roboto 大）。120% 字号 + 行高大的机型上，课名 + 地点两行会比卡高还高 ⇒ 下沿被裁。
     * 所以由上层用 Paint 量出「两行字 + 内距」的真实高度，取大者。
     */
    val cardHeightDp: Float = 0f
)

/** 五类字号的百分比（85~120）。统一模式 = 五项同值；精细模式 = 各自独立。 */
data class FontPercents(
    val course: Int = 100,
    val time: Int = 100,
    val place: Int = 100,
    val teacher: Int = 100,
    val tag: Int = 100
)

/** 五类文字最终倍率（0.85~1.20），渲染层直接乘到字号上。 */
data class FontFactors(
    val course: Float = 1f,
    val time: Float = 1f,
    val place: Float = 1f,
    val teacher: Float = 1f,
    val tag: Float = 1f
)

/**
 * 纯函数尺寸模型：宽 → 缩放倍率 s → 卡高 / 间距 / 行数。
 *
 * ⛔ 不引用任何 android.*，「比例、预算、字体缩放」都能在 JVM 单测里锁死。
 *
 * 口径（与小程序时间线一致）：
 *   · s = 组件宽 / 375（750rpx 宽屏 → 375dp），所有尺寸 = 令牌 × s；
 *   · 卡高 = 56.45 × s × 系统字体缩放（文字用 SP 会随系统放大，盒子必须同口径，否则被裁）；
 *   · 行数 = 把整卡一张张放进剩余高度的 floor，**绝不拉伸**；
 *   · 字号百分比（编辑器）只作用于字号，不参与卡高/行数。
 */
object WidgetMetrics {

    data class Metrics(
        val widthDp: Int,
        val heightDp: Int,
        /** 视觉缩放 s（= 宽 / 375） */
        val scale: Float,
        /** 系统字体缩放（clamped） */
        val textScale: Float,
        /** 页面左右留白（dp） */
        val padDp: Float,
        /** 页面顶部留白（dp，只有左右留白的 1/4：小程序 --sp-1） */
        val padTopDp: Float,
        /** 页面底部留白（dp） */
        val padBottomDp: Float,
        /** 段头高度（dp） */
        val headerHeightDp: Float,
        /** 「现在」标线高度（dp，含底部留白）；不显示时为 0 */
        val nowHeightDp: Float,
        /** 段头 → 首卡留白（dp） */
        val cardsPadTopDp: Float,
        /** 卡片间距（dp） */
        val gapDp: Float,
        /** 设计卡高（dp，含系统字体缩放） */
        val cardHeightDp: Float,
        /** 下发卡高（设计卡高 + 1dp 防裁余量） */
        val cardRenderHeightDp: Float,
        /** 卡片圆角（dp，未量化；渲染层按台阶取资源） */
        val cardRadiusDp: Float,
        /** 卡片可用宽度（dp） */
        val cardWidthDp: Float,
        /** 卡片堆的可用高度（已扣页面留白 / 段头 / 现在标线 / 段前留白） */
        val contentHeightDp: Float,
        /** 跨天段头的额外开销（段头行高 + 它到首卡的留白） */
        val dayHeaderHeightDp: Float,
        /** 能放下的整卡张数（不含跨天段头） */
        val rows: Int,
        /** 是否显示「现在」标线 */
        val showNow: Boolean,
        /** 五类文字倍率：只作用于字号 */
        val fonts: FontFactors = FontFactors()
    )

    fun compute(
        widthDp: Int,
        heightDp: Int,
        tokens: WidgetTokens = WidgetTokens,
        textScale: Float = 1f,
        overrides: SizeOverrides = SizeOverrides(),
        showNow: Boolean = true
    ): Metrics {
        val w = if (overrides.widthDp > 0) overrides.widthDp else widthDp
        val h = if (overrides.heightDp > 0) overrides.heightDp else heightDp
        val safeW = if (w > 0) w else tokens.DEFAULT_WIDTH_DP
        val safeH = if (h > 0) h else tokens.DEFAULT_HEIGHT_DP

        fun factor(percent: Int): Float = percent
            .coerceIn(tokens.MIN_FONT_PERCENT, tokens.MAX_FONT_PERCENT).toFloat() / tokens.FONT_PERCENT_BASE
        val fonts = FontFactors(
            course = factor(overrides.fonts.course),
            time = factor(overrides.fonts.time),
            place = factor(overrides.fonts.place),
            teacher = factor(overrides.fonts.teacher),
            tag = factor(overrides.fonts.tag)
        )

        val scale = (safeW.toFloat() / tokens.BASE_WIDTH_DP).coerceIn(tokens.MIN_SCALE, tokens.MAX_SCALE)
        val fontRatio = textScale.coerceIn(tokens.MIN_TEXT_SCALE, tokens.MAX_TEXT_SCALE)

        val pad = tokens.PAGE_PAD * scale
        val padTop = tokens.PAGE_PAD_TOP * scale
        val padBottom = tokens.PAGE_PAD_BOTTOM * scale
        val gap = tokens.CARD_GAP * scale
        val cardsTop = tokens.CARDS_PAD_TOP * scale
        val header = tokens.HEAD_DATE * tokens.HEAD_LINE * scale * fontRatio
        val nowH = if (showNow) (tokens.NOW_H + tokens.NOW_PAD_BOTTOM) * scale * fontRatio else 0f
        val cardH = if (overrides.cardHeightDp > 0f) overrides.cardHeightDp
        else tokens.CARD_H * scale * fontRatio

        val content = (safeH.toFloat() - padTop - padBottom - header - cardsTop - nowH).coerceAtLeast(0f)
        val dayHeader = tokens.HEAD_DATE * tokens.HEAD_LINE * scale * fontRatio + cardsTop
        // ⚠️ 每张卡都带一个「底部间距」（布局里 layout_marginBottom = CARD_GAP），
        //    所以一张卡实际占 cardH + gap。以前只算 (n-1) 个间距，临界情况下会多排一张、
        //    最后一张被组件底边切掉半截（2026-12-12 手机实测）。
        val rows = if (content < cardH + gap) 0 else {
            ((content / (cardH + gap)).toInt()).coerceIn(0, tokens.MAX_ROWS)
        }

        return Metrics(
            widthDp = safeW,
            heightDp = safeH,
            scale = scale,
            textScale = fontRatio,
            padDp = pad,
            padTopDp = padTop,
            padBottomDp = padBottom,
            headerHeightDp = header,
            nowHeightDp = nowH,
            cardsPadTopDp = cardsTop,
            gapDp = gap,
            cardHeightDp = cardH,
            cardRenderHeightDp = cardH + tokens.CARD_HEIGHT_EPSILON,
            cardRadiusDp = tokens.CARD_RADIUS * scale,
            cardWidthDp = (safeW - pad * 2f).coerceAtLeast(0f),
            contentHeightDp = content,
            dayHeaderHeightDp = dayHeader,
            rows = rows,
            showNow = showNow,
            fonts = fonts
        )
    }
}
