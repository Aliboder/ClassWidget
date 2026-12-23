package com.aliboder.classwidget.widget2.render

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.aliboder.classwidget.R
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Drawables
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.ui.timeline.TimelineActivity
import com.aliboder.classwidget.widget2.model.WidgetState
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens

/**
 * (WidgetState, Style, WidgetPalette) → RemoteViews：**只做绑定**。
 *
 * 目标（2026-12-12 用户定稿）：组件 = 小程序时间线视图的**等比例放缩**。
 *   · 所有尺寸 = [WidgetTokens] × [WidgetMetrics.Metrics.scale]，文字用 SP 交给系统缩放；
 *   · 带文字的盒子（卡高 / 胶囊 / 标签 / 内距）再 × textScale，否则系统字体放大后会裁字；
 *   · 渐变、内亮边和进度交给 TimelineSurface，控件的单色着色只传不透明颜色。
 */
class WidgetRenderer(private val context: Context) {

    fun render(
        state: WidgetState, style: Style, palette: WidgetPalette,
        variants: Int = 1, preview: Boolean = false
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_schedule)
        val metrics = state.metrics
        val density = context.resources.displayMetrics.density

        /**
         * 设计 dp → 下发 dp：先换算成像素、四舍五入，再换回 dp。
         * ⚠️ 不这么做时尺寸会落在分数像素上（e.g. 56.45×1.07×2.75 = 166.1px），
         *    桌面上再被裁切/合成一次就容易出现「边缘发虚 / 锯齿」。
         */
        fun snap(v: Float): Float = Math.round(v * density) / density

        /** 设计 dp → 下发 dp（只含等比缩放） */
        fun dp(v: Float): Float = snap(v * metrics.scale)

        /** 设计 dp → 下发 dp（含系统字体缩放：装字的盒子） */
        fun box(v: Float): Float = snap(v * metrics.scale * metrics.textScale)

        /** 装「某一类文字」的盒子：等比 + 系统字体缩放 + 该类字号百分比（打字大、盒子也要大） */
        fun px(v: Float): Int = Math.round(v * density)

        /** 设计字号 → 下发 sp（系统字体缩放由 SP 单位负责） */
        fun sp(v: Float): Float = v * metrics.scale

        // ---------------- 外框 + 页面底色 ----------------
        // 透明度滑杆仍叠在整块外框背景上（setAlpha）。
        val surface = TimelineSurface(metrics, palette, context.resources.displayMetrics, variants)
        val rootRadius = Drawables.actualRootDp(context, style.rootRadiusDp()).toFloat()
        rv.setImageViewBitmap(R.id.w_bg, surface.page(rootRadius))
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100).toFloat() / WidgetTokens.ALPHA_PERCENT_BASE)
        // 上下留白与左右不同：小程序顶部只有 4dp、底部 4dp（左右 16dp）
        rv.setViewPadding(
            R.id.w_body,
            px(metrics.padDp), px(metrics.padTopDp),
            px(metrics.padDp), px(metrics.padBottomDp)
        )

        // ---------------- 段头：日期 | 周几 ……… 第N周 ----------------
        bindHeader(rv, metrics, palette, state.isToday, state.dateText, state.weekdayText, state.weekText)
        rv.setViewLayoutMargin(R.id.w_head, RemoteViews.MARGIN_BOTTOM, dp(WidgetTokens.CARDS_PAD_TOP), TypedValue.COMPLEX_UNIT_DIP)

        val now = state.now
        if (now == null) {
            rv.setViewVisibility(R.id.w_now, View.GONE)
        } else {
            rv.setViewVisibility(R.id.w_now, View.VISIBLE)
            rv.setViewPadding(R.id.w_now, 0, 0, 0, px(dp(WidgetTokens.NOW_PAD_BOTTOM)))

            rv.setImageViewResource(R.id.w_now_dot, Drawables.solidRound())
            rv.setInt(R.id.w_now_dot, "setColorFilter", palette.primary)
            rv.setViewLayoutWidth(R.id.w_now_dot, dp(WidgetTokens.NOW_DOT), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(R.id.w_now_dot, dp(WidgetTokens.NOW_DOT), TypedValue.COMPLEX_UNIT_DIP)

            rv.setImageViewResource(R.id.w_now_rail, Drawables.solidRound())
            rv.setInt(R.id.w_now_rail, "setColorFilter", palette.primary)
            rv.setViewLayoutHeight(R.id.w_now_rail, dp(WidgetTokens.NOW_RAIL), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(R.id.w_now_rail, RemoteViews.MARGIN_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)

            val hasHint = now.hint.isNotEmpty()
            rv.setViewVisibility(R.id.w_nowhintbox, if (hasHint) View.VISIBLE else View.GONE)
            if (hasHint) {
                rv.setImageViewResource(R.id.w_nowhintbg, Drawables.solidRound())
                rv.setInt(R.id.w_nowhintbg, "setColorFilter", palette.nowPill)
                rv.setFloat(R.id.w_nowhintbg, "setAlpha", palette.nowOpacity)
                rv.setTextViewText(R.id.w_nowhint, now.hint)
                rv.setTextViewTextSize(R.id.w_nowhint, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.NOW_TEXT))
                rv.setTextColor(R.id.w_nowhint, palette.onPrimaryContainer)
                rv.setViewLayoutHeight(R.id.w_nowhintbox, box(WidgetTokens.NOW_H), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewPadding(
                    R.id.w_nowhint,
                    px(dp(WidgetTokens.NOW_HINT_PAD)), 0,
                    px(dp(WidgetTokens.NOW_HINT_PAD)), px(dp(WidgetTokens.NOW_HINT_LIFT * 2))
                )
                rv.setViewLayoutMargin(R.id.w_nowhintbox, RemoteViews.MARGIN_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)
            }

            rv.setTextViewText(R.id.w_now_t, now.timeText)
            rv.setTextViewTextSize(R.id.w_now_t, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.NOW_TEXT))
            rv.setTextColor(R.id.w_now_t, palette.primary)
            rv.setViewLayoutMargin(R.id.w_now_t, RemoteViews.MARGIN_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // ---------------- 课程卡 ----------------
        for (i in 0 until WidgetTokens.MAX_ROWS) {
            bindRow(rv, i, state.rows.getOrNull(i), style, palette, metrics, surface,
                dp = ::dp, box = ::box, px = ::px, sp = ::sp)
        }

        // ---------------- 空态（一行居中灰字） ----------------
        val showEmpty = state.isEmpty() && state.emptyText.isNotEmpty()
        rv.setViewVisibility(R.id.w_empty, if (showEmpty) View.VISIBLE else View.GONE)
        if (showEmpty) {
            rv.setTextViewText(R.id.w_empty, state.emptyText)
            rv.setTextViewTextSize(R.id.w_empty, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.EMPTY_TEXT))
            rv.setTextColor(R.id.w_empty, palette.textVariant)
            rv.setViewPadding(
                R.id.w_empty,
                px(dp(WidgetTokens.EMPTY_PAD_H)), px(dp(WidgetTokens.EMPTY_PAD_V)),
                px(dp(WidgetTokens.EMPTY_PAD_H)), px(dp(WidgetTokens.EMPTY_PAD_V))
            )
        }

        if (!preview) bindClick(rv)
        return rv
    }

    /** 每一天的日期、分隔线、星期和周次都使用同一套 .sec-hd 样式。 */
    private fun bindHeader(
        rv: RemoteViews, m: WidgetMetrics.Metrics, p: WidgetPalette, today: Boolean,
        date: String, weekday: String, week: String, row: Int? = null
    ) {
        val root = row?.let { DAY_HEAD[it] } ?: R.id.w_head
        val dateId = row?.let { DAY[it] } ?: R.id.w_date
        val sepId = row?.let { DAY_SEP[it] } ?: R.id.w_sep
        val weekdayId = row?.let { DAY_WEEKDAY[it] } ?: R.id.w_weekday
        val weekId = row?.let { DAY_WEEK[it] } ?: R.id.w_week
        val secondary = if (today) p.primary else p.textVariant
        fun text(id: Int, value: String, size: Float, color: Int, alpha: Float = 1f) {
            rv.setTextViewText(id, value)
            rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size * m.scale)
            rv.setTextColor(id, color)
            rv.setFloat(id, "setAlpha", alpha)
        }
        rv.setViewLayoutHeight(root, m.headerHeightDp, TypedValue.COMPLEX_UNIT_DIP)
        text(dateId, date, WidgetTokens.HEAD_DATE, if (today) p.primary else p.text)
        text(sepId, "|", WidgetTokens.HEAD_SEP, secondary, if (today) 0.75f else 0.55f)
        text(weekdayId, weekday, WidgetTokens.HEAD_WEEKDAY, secondary, if (today) 0.75f else 1f)
        rv.setViewLayoutMargin(sepId, RemoteViews.MARGIN_LEFT, WidgetTokens.HEAD_GAP * m.scale, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(weekdayId, RemoteViews.MARGIN_LEFT, WidgetTokens.HEAD_GAP * m.scale, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewVisibility(weekId, if (week.isEmpty()) View.GONE else View.VISIBLE)
        text(weekId, week, WidgetTokens.HEAD_WEEK, secondary)
        rv.setViewLayoutMargin(weekId, RemoteViews.MARGIN_RIGHT, WidgetTokens.HEAD_WEEK_MARGIN * m.scale, TypedValue.COMPLEX_UNIT_DIP)
    }

    private fun bindRow(
        rv: RemoteViews,
        i: Int,
        row: WidgetState.Row?,
        style: Style,
        palette: WidgetPalette,
        metrics: WidgetMetrics.Metrics,
        surface: TimelineSurface,
        dp: (Float) -> Float,
        box: (Float) -> Float,
        px: (Float) -> Int,
        sp: (Float) -> Float
    ) {
        val card = CARDS[i]
        if (row == null) {
            rv.setViewVisibility(DAY_HEAD[i], View.GONE)
            rv.setViewVisibility(card, View.GONE)
            return
        }
        rv.setViewVisibility(card, View.VISIBLE)

        // 跨天段头（只有换天后的第一张卡带）：形态与顶部段头一致 .sec-hd
        val hasDayHead = row.dayLabel.isNotEmpty()
        rv.setViewVisibility(DAY_HEAD[i], if (hasDayHead) View.VISIBLE else View.GONE)
        if (hasDayHead) {
            bindHeader(rv, metrics, palette, false, row.dayLabel.substringBefore(" | "),
                row.dayLabel.substringAfter(" | "), row.dayWeek, i)
            rv.setViewLayoutMargin(DAY_HEAD[i], RemoteViews.MARGIN_BOTTOM, dp(WidgetTokens.CARDS_PAD_TOP), TypedValue.COMPLEX_UNIT_DIP)
        }

        rv.setViewLayoutHeight(card, metrics.cardHeightDp, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(card, RemoteViews.MARGIN_BOTTOM, dp(WidgetTokens.CARD_GAP), TypedValue.COMPLEX_UNIT_DIP)

        val exam = row.exam
        val live = row.progressPct >= 0
        val color = if (exam) WidgetPalette.EXAM else row.barColor
        rv.setImageViewBitmap(CARD_BG[i], surface.card(exam, color, row.progressPct))
        // 阴影伸出卡片，不挤占内容和卡间距。
        for (edge in RemoteViews.MARGIN_LEFT..RemoteViews.MARGIN_BOTTOM) {
            rv.setViewLayoutMargin(CARD_BG[i], edge, -surface.inset, TypedValue.COMPLEX_UNIT_DIP)
        }

        val timeFactor = metrics.fonts.time
        val tagFactor = metrics.fonts.tag
        val tagWidth = box(2 * WidgetTokens.TAG_TEXT * tagFactor) + 2 * dp(WidgetTokens.TAG_PAD_H)
        rv.setViewLayoutMargin(TCOL[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.TCOL_LEFT), TypedValue.COMPLEX_UNIT_DIP)
        val timeWidth = maxOf(dp(WidgetTokens.TCOL_W), box(WidgetTokens.TCOL_W * timeFactor))
        rv.setViewLayoutWidth(TCOL[i], timeWidth, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(START[i], box(WidgetTokens.PILL_H), TypedValue.COMPLEX_UNIT_DIP)
        rv.setImageViewResource(START_BG[i], Drawables.solidRound())
        rv.setInt(START_BG[i], "setColorFilter", color)
        rv.setFloat(START_BG[i], "setAlpha", WidgetTokens.PILL_TINT_ALPHA)

        rv.setTextViewText(START[i], row.startText)
        rv.setTextViewTextSize(START[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT * timeFactor))
        rv.setTextColor(START[i], if (exam) palette.onDanger else palette.text)
        val pillPad = px(dp(WidgetTokens.PILL_PAD / maxOf(1f, timeFactor)))
        rv.setViewPadding(START[i], pillPad, 0, pillPad, 0)

        val hasEnd = row.endText.isNotEmpty()
        rv.setViewVisibility(DASH[i], if (hasEnd) View.VISIBLE else View.GONE)
        rv.setImageViewResource(DASH[i], R.drawable.widget_time_dash)
        rv.setInt(DASH[i], "setColorFilter", if (exam) palette.tagExam else palette.textVariant)
        rv.setFloat(DASH[i], "setAlpha", 0.75f)
        rv.setViewLayoutWidth(DASH[i], dp(WidgetTokens.DASH_W), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(DASH[i], dp(WidgetTokens.DASH_H), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(DASH[i], RemoteViews.MARGIN_TOP, dp(WidgetTokens.DASH_MARGIN), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(DASH[i], RemoteViews.MARGIN_BOTTOM, dp(WidgetTokens.DASH_MARGIN), TypedValue.COMPLEX_UNIT_DIP)

        rv.setViewVisibility(END_BOX[i], if (hasEnd) View.VISIBLE else View.GONE)
        if (hasEnd) {
            rv.setViewLayoutHeight(END_BOX[i], box(WidgetTokens.PILL_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setImageViewBitmap(END_BG[i], surface.endTime)
            rv.setViewLayoutHeight(END[i], box(WidgetTokens.PILL_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(END[i], row.endText)
            rv.setTextViewTextSize(END[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT * timeFactor))
            rv.setTextColor(END[i], if (exam) palette.onDanger else palette.textVariant)
            rv.setViewPadding(END[i], pillPad, 0, pillPad, 0)
        }

        rv.setImageViewResource(BAR[i], Drawables.solidRound())
        rv.setInt(BAR[i], "setColorFilter", color)
        rv.setFloat(BAR[i], "setAlpha", if (row.past) WidgetTokens.PAST_STRIP_ALPHA else 1f)
        rv.setViewLayoutWidth(BAR[i], dp(WidgetTokens.STRIP_W), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.STRIP_GAP_LEFT), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], RemoteViews.MARGIN_TOP, dp(WidgetTokens.STRIP_INSET), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], RemoteViews.MARGIN_BOTTOM, dp(WidgetTokens.STRIP_INSET), TypedValue.COMPLEX_UNIT_DIP)

        // 内容区
        rv.setViewLayoutMargin(BD[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.STRIP_GAP_RIGHT), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewPadding(BD[i], 0, 0, px(dp(WidgetTokens.CARD_PAD_R)), 0)
        // 大字号优先使用上下内距，保留元信息的完整字高。
        val titleHeight = box(WidgetTokens.CARD_TITLE * WidgetTokens.HEAD_LINE * maxOf(1f, metrics.fonts.course))
        val metaHeight = box(WidgetTokens.CARD_META_MIN_H * maxOf(1f, metrics.fonts.place, metrics.fonts.teacher))
        rv.setViewLayoutHeight(TITLE[i], titleHeight, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(META[i], metaHeight, TypedValue.COMPLEX_UNIT_DIP)
        rv.setTextViewText(TITLE[i], row.title)
        rv.setTextViewTextSize(TITLE[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_TITLE * metrics.fonts.course))
        rv.setTextColor(
            TITLE[i],
            when {
                exam -> palette.onDanger
                row.past -> palette.textVariant
                else -> palette.text
            }
        )

        // 状态标（进行 / 结束）
        val hasStatus = style.showKind && row.statusLabel.isNotEmpty()
        rv.setViewVisibility(KIND_BOX[i], if (hasStatus) View.VISIBLE else View.GONE)
        if (hasStatus) {
            val statusColor = if (live) palette.primary else palette.textVariant
            rv.setViewLayoutWidth(KIND_BOX[i], tagWidth, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(KIND_BOX[i], box(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setImageViewBitmap(KIND_BG[i], surface.tag)
            rv.setViewLayoutHeight(KIND[i], box(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setImageViewResource(KIND_RING[i], Drawables.ringFull())
            rv.setInt(KIND_RING[i], "setColorFilter", statusColor)
            rv.setTextViewText(KIND[i], row.statusLabel)
            rv.setTextViewTextSize(KIND[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT * tagFactor))
            rv.setTextColor(KIND[i], if (live) palette.onPrimaryContainer else palette.textVariant)
            rv.setViewPadding(KIND[i], 0, 0, 0, 0)
            rv.setViewLayoutMargin(KIND_BOX[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.TITLE_TAG_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // 来源标（课程 / 考试 / 日程）
        rv.setViewVisibility(SRC_BOX[i], if (style.showKind) View.VISIBLE else View.GONE)
        if (style.showKind) {
            val sourceColor = when {
                exam -> palette.tagExam
                row.kind == Kind.SCHEDULE -> palette.tagManual
                else -> palette.tagCourse
            }
            rv.setViewLayoutWidth(SRC_BOX[i], tagWidth, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(SRC_BOX[i], box(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setImageViewBitmap(SRC_BG[i], surface.tag)
            rv.setViewLayoutHeight(SRC[i], box(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setImageViewResource(SRC_RING[i], Drawables.ringFull())
            rv.setInt(SRC_RING[i], "setColorFilter", sourceColor)
            rv.setTextViewText(SRC[i], row.sourceLabel)
            rv.setTextViewTextSize(SRC[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT * tagFactor))
            rv.setTextColor(SRC[i], sourceColor)
            rv.setViewPadding(SRC[i], 0, 0, 0, 0)
            rv.setViewLayoutMargin(SRC_BOX[i], RemoteViews.MARGIN_LEFT, dp(if (hasStatus) WidgetTokens.TAG_GAP else WidgetTokens.TITLE_TAG_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // 地点 / 教师（各带图标；教师靠右）
        rv.setViewLayoutMargin(META[i], RemoteViews.MARGIN_TOP, box(WidgetTokens.CARD_CONTENT_GAP / maxOf(1f, metrics.fonts.course)), TypedValue.COMPLEX_UNIT_DIP)

        val hasPlace = style.place && row.place.isNotEmpty()
        rv.setViewVisibility(PIN[i], if (hasPlace) View.VISIBLE else View.GONE)
        rv.setTextViewText(PLACE[i], if (hasPlace) row.place else "")
        if (hasPlace) {
            rv.setInt(PIN[i], "setColorFilter", palette.textVariant)
            rv.setViewLayoutWidth(PIN[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(PIN[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewTextSize(PLACE[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_META * metrics.fonts.place))
            rv.setTextColor(PLACE[i], if (exam) palette.onDanger else palette.textVariant)
            rv.setViewLayoutMargin(PLACE[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.ICON_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        val hasTeacher = style.teacher && row.teacher.isNotEmpty()
        rv.setViewVisibility(PERSON[i], if (hasTeacher) View.VISIBLE else View.GONE)
        rv.setViewVisibility(TEACHER[i], if (hasTeacher) View.VISIBLE else View.GONE)
        if (hasTeacher) {
            rv.setInt(PERSON[i], "setColorFilter", palette.textVariant)
            rv.setViewLayoutWidth(PERSON[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(PERSON[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(PERSON[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.CARD_META_GAP), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(TEACHER[i], row.teacher)
            rv.setTextViewTextSize(TEACHER[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_META * metrics.fonts.teacher))
            rv.setTextColor(TEACHER[i], palette.textVariant)
            rv.setViewLayoutMargin(TEACHER[i], RemoteViews.MARGIN_LEFT, dp(WidgetTokens.ICON_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    /** 编辑器字号：统一模式取 fontPercent，精细模式取各自那一项；范围 85%~120%。 */
    private fun bindClick(rv: RemoteViews) {
        val open = Intent(context, TimelineActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.w_root, pi)
        rv.setOnClickPendingIntent(R.id.w_empty, pi)
    }

    private companion object {
        val CARDS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
        val DAY_HEAD = intArrayOf(R.id.w_dayhead1, R.id.w_dayhead2, R.id.w_dayhead3, R.id.w_dayhead4, R.id.w_dayhead5, R.id.w_dayhead6)
        val DAY = intArrayOf(R.id.w_day1, R.id.w_day2, R.id.w_day3, R.id.w_day4, R.id.w_day5, R.id.w_day6)
        val DAY_SEP = intArrayOf(R.id.w_daysep1, R.id.w_daysep2, R.id.w_daysep3, R.id.w_daysep4, R.id.w_daysep5, R.id.w_daysep6)
        val DAY_WEEKDAY = intArrayOf(R.id.w_dayweekday1, R.id.w_dayweekday2, R.id.w_dayweekday3, R.id.w_dayweekday4, R.id.w_dayweekday5, R.id.w_dayweekday6)
        val DAY_WEEK = intArrayOf(R.id.w_dayweek1, R.id.w_dayweek2, R.id.w_dayweek3, R.id.w_dayweek4, R.id.w_dayweek5, R.id.w_dayweek6)
        val CARD_BG = intArrayOf(R.id.w_cardbg1, R.id.w_cardbg2, R.id.w_cardbg3, R.id.w_cardbg4, R.id.w_cardbg5, R.id.w_cardbg6)
        val TCOL = intArrayOf(R.id.w_tcol1, R.id.w_tcol2, R.id.w_tcol3, R.id.w_tcol4, R.id.w_tcol5, R.id.w_tcol6)
        val START_BG = intArrayOf(R.id.w_sbg1, R.id.w_sbg2, R.id.w_sbg3, R.id.w_sbg4, R.id.w_sbg5, R.id.w_sbg6)
        val START = intArrayOf(R.id.w_start1, R.id.w_start2, R.id.w_start3, R.id.w_start4, R.id.w_start5, R.id.w_start6)
        val DASH = intArrayOf(R.id.w_dash1, R.id.w_dash2, R.id.w_dash3, R.id.w_dash4, R.id.w_dash5, R.id.w_dash6)
        val END_BOX = intArrayOf(R.id.w_ebox1, R.id.w_ebox2, R.id.w_ebox3, R.id.w_ebox4, R.id.w_ebox5, R.id.w_ebox6)
        val END_BG = intArrayOf(R.id.w_ebg1, R.id.w_ebg2, R.id.w_ebg3, R.id.w_ebg4, R.id.w_ebg5, R.id.w_ebg6)
        val END = intArrayOf(R.id.w_end1, R.id.w_end2, R.id.w_end3, R.id.w_end4, R.id.w_end5, R.id.w_end6)
        val BAR = intArrayOf(R.id.w_bar1, R.id.w_bar2, R.id.w_bar3, R.id.w_bar4, R.id.w_bar5, R.id.w_bar6)
        val BD = intArrayOf(R.id.w_bd1, R.id.w_bd2, R.id.w_bd3, R.id.w_bd4, R.id.w_bd5, R.id.w_bd6)
        val TITLE = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5, R.id.w_title6)
        val META = intArrayOf(R.id.w_meta1, R.id.w_meta2, R.id.w_meta3, R.id.w_meta4, R.id.w_meta5, R.id.w_meta6)
        val KIND_BOX = intArrayOf(R.id.w_kbox1, R.id.w_kbox2, R.id.w_kbox3, R.id.w_kbox4, R.id.w_kbox5, R.id.w_kbox6)
        val KIND_BG = intArrayOf(R.id.w_kbg1, R.id.w_kbg2, R.id.w_kbg3, R.id.w_kbg4, R.id.w_kbg5, R.id.w_kbg6)
        val KIND = intArrayOf(R.id.w_kind1, R.id.w_kind2, R.id.w_kind3, R.id.w_kind4, R.id.w_kind5, R.id.w_kind6)
        val KIND_RING = intArrayOf(R.id.w_kring1, R.id.w_kring2, R.id.w_kring3, R.id.w_kring4, R.id.w_kring5, R.id.w_kring6)
        val SRC_BOX = intArrayOf(R.id.w_srcbox1, R.id.w_srcbox2, R.id.w_srcbox3, R.id.w_srcbox4, R.id.w_srcbox5, R.id.w_srcbox6)
        val SRC_BG = intArrayOf(R.id.w_srcbg1, R.id.w_srcbg2, R.id.w_srcbg3, R.id.w_srcbg4, R.id.w_srcbg5, R.id.w_srcbg6)
        val SRC = intArrayOf(R.id.w_src1, R.id.w_src2, R.id.w_src3, R.id.w_src4, R.id.w_src5, R.id.w_src6)
        val SRC_RING = intArrayOf(R.id.w_srcring1, R.id.w_srcring2, R.id.w_srcring3, R.id.w_srcring4, R.id.w_srcring5, R.id.w_srcring6)
        val PIN = intArrayOf(R.id.w_pin1, R.id.w_pin2, R.id.w_pin3, R.id.w_pin4, R.id.w_pin5, R.id.w_pin6)
        val PLACE = intArrayOf(R.id.w_place1, R.id.w_place2, R.id.w_place3, R.id.w_place4, R.id.w_place5, R.id.w_place6)
        val PERSON = intArrayOf(R.id.w_person1, R.id.w_person2, R.id.w_person3, R.id.w_person4, R.id.w_person5, R.id.w_person6)
        val TEACHER = intArrayOf(R.id.w_teacher1, R.id.w_teacher2, R.id.w_teacher3, R.id.w_teacher4, R.id.w_teacher5, R.id.w_teacher6)
    }
}