package com.aliboder.classwidget.widget2.spec

/**
 * 用户手动校准的尺寸 / 字号（来自 Style）。
 * widthDp / heightDp 为 0 表示「用桌面实际上报值」。
 */
data class SizeOverrides(
    val widthDp: Int = 0,
    val heightDp: Int = 0,
    /** 五类文字各自的百分比（统一模式时由上层填成同一个值） */
    val fonts: FontPercents = FontPercents()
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
 * 纯函数尺寸模型：宽度 → 缩放倍率 s → 卡片尺寸 / 间距 / 行数。
 *
 * ⛔ 这里不引用任何 android.*，所以「比例、预算、字体缩放」都能在 JVM 单测里锁死。
 *
 * 关键决定：
 *   · 卡宽交给父容器（不钉死），本类只算「预期卡宽」用于比例自检；
 *   · 卡高 = 53 × s × 系统字体缩放，绝不被高度拉伸；
 *   · 行数 = 把整卡一张张放进剩余高度的 floor，不含任何防裁余量；
 *   · 只有 < 2 张时才尝试紧凑段头/留白，且不改变 s。
 */
object WidgetMetrics {

    data class Metrics(
        /** 生效宽度（已应用手动校准） */
        val widthDp: Int,
        /** 生效高度（已应用手动校准） */
        val heightDp: Int,
        /** 视觉缩放 s（含编辑器字号百分比） */
        val scale: Float,
        /** 系统字体缩放（clamped） */
        val textScale: Float,
        /** 外留白 / 卡片间距（dp，已缩放） */
        val padDp: Float,
        val gapDp: Float,
        /** 段头预算高度（dp，已缩放） */
        val headerHeightDp: Float,
        /** 段头压缩比例：1=正常，0.65=紧凑 */
        val headerScale: Float,
        /** 预期卡宽（dp）—— 仅用于比例自检，渲染时卡宽仍由父容器决定 */
        val cardWidthDp: Float,
        /** 设计卡高（dp，仅 s 与字体缩放） */
        val cardHeightDp: Float,
        /** 下发卡高（dp，设计卡高 + 1dp 防裁余量） */
        val cardRenderHeightDp: Float,
        /** 能放下的整卡张数 */
        val rows: Int,
        /** 是否启用了紧凑段头 */
        val compact: Boolean,
        /** 页脚已停用（保留字段，明确「不占预算」） */
        val showFooter: Boolean,
        /** 五类文字倍率：只作用于字号，绝不参与卡高/行数 */
        val fonts: FontFactors = FontFactors()
    )

    fun compute(
        widthDp: Int,
        heightDp: Int,
        tokens: WidgetTokens = WidgetTokens,
        textScale: Float = 1f,
        overrides: SizeOverrides = SizeOverrides()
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
        // ⚠️ 字号倍率**不进** scale：卡高、间距、行数完全不受字号影响（用户明确要求）
        val scale = (safeW.toFloat() / tokens.BASE_WIDTH_DP)
            .coerceIn(tokens.MIN_SCALE, tokens.MAX_SCALE)
        val fontRatio = textScale.coerceIn(tokens.MIN_TEXT_SCALE, tokens.MAX_TEXT_SCALE)

        val pad = (tokens.OUTER_PAD * scale * fontRatio)
            .coerceIn(tokens.MIN_OUTER_PAD, tokens.MAX_OUTER_PAD)
        val gap = (tokens.CARD_GAP * scale * fontRatio)
            .coerceIn(tokens.MIN_CARD_GAP, tokens.MAX_CARD_GAP)
        val header = ((tokens.HEADER_DATE + tokens.HEADER_GAP + tokens.HEADER_SLACK) * scale * fontRatio)
            .coerceIn(tokens.MIN_HEADER, tokens.MAX_HEADER)
        val cardH = tokens.CARD_MIN_H * scale * fontRatio

        var rows = fitRows(safeH, pad, header, cardH, gap, tokens)
        var usedPad = pad
        var usedHeader = header
        var headerScale = 1f
        var compact = false

        if (rows < tokens.COMPACT_TRIGGER_ROWS) {
            val compactPad = pad * tokens.PAD_COMPACT_SCALE
            val compactHeader = header * tokens.HEADER_COMPACT_SCALE
            val compactRows = fitRows(safeH, compactPad, compactHeader, cardH, gap, tokens)
            if (compactRows > rows) {
                rows = compactRows
                usedPad = compactPad
                usedHeader = compactHeader
                headerScale = tokens.HEADER_COMPACT_SCALE
                compact = true
            }
        }

        return Metrics(
            widthDp = safeW,
            heightDp = safeH,
            scale = scale,
            textScale = fontRatio,
            padDp = usedPad,
            gapDp = gap,
            headerHeightDp = usedHeader,
            headerScale = headerScale,
            cardWidthDp = (safeW - usedPad * 2f).coerceAtLeast(0f),
            cardHeightDp = cardH,
            cardRenderHeightDp = cardH + tokens.CARD_HEIGHT_EPSILON,
            rows = rows,
            compact = compact,
            showFooter = tokens.SHOW_FOOTER,
            fonts = fonts
        )
    }

    /**
     * 剩余高度能放几张整卡（floor）。
     * 推导：rows 张卡 + rows-1 个间距 <= 可用高度 ⇒ rows <= (可用高度+间距)/(卡高+间距)。
     * ⚠️ 不把防裁余量算进来：那是「渲染时多给 1dp」，不是「预算里少算一张」的理由。
     */
    private fun fitRows(
        heightDp: Int,
        padDp: Float,
        headerDp: Float,
        cardHeightDp: Float,
        gapDp: Float,
        tokens: WidgetTokens
    ): Int {
        val available = heightDp.toFloat() - padDp * 2f - headerDp
        if (available < cardHeightDp) return 0
        return (((available + gapDp) / (cardHeightDp + gapDp)).toInt())
            .coerceIn(0, tokens.MAX_ROWS)
    }
}
