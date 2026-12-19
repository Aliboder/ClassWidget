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
import com.aliboder.classwidget.design.Accent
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
 *   · 所有尺寸 = [WidgetTokens] × s（s = 宽/375），文字用 SP 交给系统缩放；
 *   · 带文字的盒子（卡高 / 胶囊 / 标签 / 内距）再 × textScale，否则系统字体放大后会裁字；
 *   · 颜色只从 [WidgetPalette] 或行数据取，非透明角色一律**预混成实色**下发
 *     （RemoteViews 的 setColorFilter 是 SRC_ATOP，带 alpha 的源图会被染成灰板）。
 */
class WidgetRenderer(private val context: Context) {

    fun render(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews {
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
        fun sized(v: Float, factor: Float): Float = snap(v * metrics.scale * metrics.textScale * factor)

        /** 下发 dp → 像素 */
        fun px(v: Float): Int = Math.round(v * density)

        /** 设计字号 → 下发 sp（系统字体缩放由 SP 单位负责） */
        fun sp(v: Float): Float = v * metrics.scale

        // ---------------- 外框 + 页面底色 ----------------
        // 2026-12-19 玻璃：外框走半透明渐变 + 1dp 亮边（不再 setColorFilter，否则 alpha 渐变会被 SRC_ATOP 染实）。
        // 透明度滑杆仍只叠在整块外框玻璃上（setAlpha 与 drawable 自身的 alpha 相乘）。
        rv.setImageViewResource(R.id.w_bg, Drawables.rootGlass(context, style.rootRadiusDp(), palette.dark))
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100).toFloat() / WidgetTokens.ALPHA_PERCENT_BASE)
        // 上下留白与左右不同：小程序顶部只有 4dp、底部 4dp（左右 16dp）
        rv.setViewPadding(
            R.id.w_body,
            px(metrics.padDp), px(metrics.padTopDp),
            px(metrics.padDp), px(metrics.padBottomDp)
        )

        // ---------------- 段头：日期 | 周几 ……… 第N周 ----------------
        val todayColor = if (state.isToday) palette.primary else palette.text
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_DATE))
        rv.setTextColor(R.id.w_date, todayColor)

        rv.setTextViewTextSize(R.id.w_sep, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_SEP))
        rv.setTextColor(R.id.w_sep, if (state.isToday) palette.primary else palette.textVariant)
        rv.setFloat(R.id.w_sep, "setAlpha", if (state.isToday) 0.75f else 0.55f)
        rv.setViewLayoutMargin(R.id.w_sep, EDGE_LEFT, dp(WidgetTokens.HEAD_GAP), TypedValue.COMPLEX_UNIT_DIP)

        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_WEEKDAY))
        rv.setTextColor(R.id.w_weekday, if (state.isToday) palette.primary else palette.textVariant)
        rv.setFloat(R.id.w_weekday, "setAlpha", if (state.isToday) 0.75f else 1f)
        rv.setViewLayoutMargin(R.id.w_weekday, EDGE_LEFT, dp(WidgetTokens.HEAD_GAP), TypedValue.COMPLEX_UNIT_DIP)

        // 段头 → 内容：--sp-2（.cards 的 padding-top）
        rv.setViewLayoutMargin(R.id.w_head, EDGE_BOTTOM, dp(WidgetTokens.CARDS_PAD_TOP), TypedValue.COMPLEX_UNIT_DIP)

        val hasWeek = state.weekText.isNotEmpty()
        rv.setViewVisibility(R.id.w_week, if (hasWeek) View.VISIBLE else View.GONE)
        if (hasWeek) {
            rv.setTextViewText(R.id.w_week, state.weekText)
            rv.setTextViewTextSize(R.id.w_week, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_WEEK))
            rv.setTextColor(R.id.w_week, todayColor)
            rv.setViewLayoutMargin(R.id.w_week, EDGE_RIGHT, dp(WidgetTokens.HEAD_WEEK_MARGIN), TypedValue.COMPLEX_UNIT_DIP)
        }

        // ---------------- 现在标线：● ── [距下课 23 分钟] 现在 7:51 ----------------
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
            rv.setViewLayoutMargin(R.id.w_now_rail, EDGE_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)

            val hasHint = now.hint.isNotEmpty()
            rv.setViewVisibility(R.id.w_nowhintbox, if (hasHint) View.VISIBLE else View.GONE)
            if (hasHint) {
                rv.setImageViewResource(R.id.w_nowhintbg, Drawables.solidRound())
                rv.setInt(R.id.w_nowhintbg, "setColorFilter", palette.nowPill)
                rv.setTextViewText(R.id.w_nowhint, now.hint)
                rv.setTextViewTextSize(R.id.w_nowhint, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.NOW_TEXT))
                rv.setTextColor(R.id.w_nowhint, palette.onPrimaryContainer)
                rv.setViewLayoutHeight(R.id.w_nowhint, box(WidgetTokens.NOW_H), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewPadding(
                    R.id.w_nowhint,
                    px(dp(WidgetTokens.NOW_HINT_PAD)), 0,
                    px(dp(WidgetTokens.NOW_HINT_PAD)), 0
                )
                rv.setViewLayoutMargin(R.id.w_nowhintbox, EDGE_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)
            }

            rv.setTextViewText(R.id.w_now_t, now.timeText)
            rv.setTextViewTextSize(R.id.w_now_t, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.NOW_TEXT))
            rv.setTextColor(R.id.w_now_t, palette.primary)
            rv.setViewLayoutMargin(R.id.w_now_t, EDGE_LEFT, dp(WidgetTokens.NOW_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // ---------------- 课程卡 ----------------
        val radius = Drawables.radiusIndex(metrics.cardRadiusDp)
        for (i in 0 until WidgetTokens.MAX_ROWS) {
            bindRow(rv, i, state.rows.getOrNull(i), style, palette, metrics, radius,
                dp = ::dp, box = ::box, sized = ::sized, px = ::px, sp = ::sp)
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

        bindClick(rv)
        return rv
    }

    private fun bindRow(
        rv: RemoteViews,
        i: Int,
        row: WidgetState.Row?,
        style: Style,
        palette: WidgetPalette,
        metrics: WidgetMetrics.Metrics,
        radius: Int,
        dp: (Float) -> Float,
        box: (Float) -> Float,
        sized: (Float, Float) -> Float,
        px: (Float) -> Int,
        sp: (Float) -> Float
    ) {
        val card = CARDS[i]
        if (row == null) {
            rv.setViewVisibility(card, View.GONE)
            return
        }
        rv.setViewVisibility(card, View.VISIBLE)

        // 跨天段头（只有换天后的第一张卡带）：形态与顶部段头一致 .sec-hd
        val hasDayHead = row.dayLabel.isNotEmpty()
        rv.setViewVisibility(DAY_HEAD[i], if (hasDayHead) View.VISIBLE else View.GONE)
        if (hasDayHead) {
            rv.setTextViewText(DAY[i], row.dayLabel)
            rv.setTextViewTextSize(DAY[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_DATE))
            rv.setTextColor(DAY[i], palette.text)
            rv.setViewPadding(DAY_HEAD[i], 0, 0, 0, px(dp(WidgetTokens.CARDS_PAD_TOP)))

            val hasWeek = row.dayWeek.isNotEmpty()
            rv.setViewVisibility(DAY_WEEK[i], if (hasWeek) View.VISIBLE else View.GONE)
            if (hasWeek) {
                rv.setTextViewText(DAY_WEEK[i], row.dayWeek)
                rv.setTextViewTextSize(DAY_WEEK[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEAD_WEEK))
                rv.setTextColor(DAY_WEEK[i], palette.textVariant)
                rv.setViewLayoutMargin(DAY_WEEK[i], EDGE_RIGHT, dp(WidgetTokens.HEAD_WEEK_MARGIN), TypedValue.COMPLEX_UNIT_DIP)
            }
        }

        // 卡高：**完全交给内容**（XML 里是 wrap_content），这里一个高度都不下发。
        // ⚠️ 三条都别再犯：
        //   ① 不能下发固定高度 —— 桌面用宿主自己的字体渲染，字可能更高，会被裁；
        //   ② 不能下发 setMinimumHeight（px）—— px 是按**谁**的密度算的都说不准，宿主密度不同就撑高；
        //   ③ 设计卡高本来就是「内容 + 内边距」算出来的（92.9rpx + 20rpx），内容撑开就是它。
        rv.setViewLayoutMargin(card, EDGE_BOTTOM, dp(WidgetTokens.CARD_GAP), TypedValue.COMPLEX_UNIT_DIP)

        val exam = row.exam
        val live = row.progressPct >= 0
        val color = if (exam) palette.danger else row.barColor

        // 卡面：考试 = danger-container 淡红；其余 = 玻璃渐变（与 .cardx 同源）
        if (exam) {
            rv.setImageViewResource(CARD_BG[i], Drawables.solid(radius))
            rv.setInt(CARD_BG[i], "setColorFilter", palette.dangerCard)
        } else {
            rv.setImageViewResource(CARD_BG[i], Drawables.glass(radius, palette.dark))
        }

        // 进行中：左侧进度填充（宽度 = 卡宽 × pct）+ 主色描边
        if (live) {
            rv.setViewVisibility(FILL[i], View.VISIBLE)
            rv.setImageViewResource(FILL[i], Drawables.fillLeft(radius))
            rv.setInt(FILL[i], "setColorFilter", Accent.mixOn(palette.cardBase, color, WidgetTokens.FILL_ALPHA))
            rv.setViewLayoutWidth(FILL[i], metrics.cardWidthDp * (row.progressPct / 100f), TypedValue.COMPLEX_UNIT_DIP)
        } else {
            rv.setViewVisibility(FILL[i], View.GONE)
        }

        // 1px 玻璃细边；进行中换成主色（.card__ring）
        // ⚠️ 描边用的是「透明 solid + stroke」的 shape：只有 stroke 的 shape 一旦被 setColorFilter
        //    （SRC_ATOP），整块会被填成实心，把卡片内容全盖住（2026-12-12 实测踩过）。
        rv.setImageViewResource(RING[i], Drawables.ring(radius))
        rv.setInt(RING[i], "setColorFilter", if (live) palette.primary else palette.edge)

        // 顶部高光条（.sheen）
        rv.setImageViewResource(SHEEN[i], Drawables.sheen(palette.dark))
        rv.setViewLayoutMargin(SHEEN[i], EDGE_LEFT, dp(WidgetTokens.SHEEN_INSET), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(SHEEN[i], EDGE_RIGHT, dp(WidgetTokens.SHEEN_INSET), TypedValue.COMPLEX_UNIT_DIP)

        // 左时间列：宽度由胶囊自己撑（wrap_content），这里只给左距
        val timeFactor = fontFactor(style, style.fontTime, style.fontTime)
        val tagFactor = fontFactor(style, style.fontTag, style.fontTag)
        rv.setViewLayoutMargin(TCOL[i], EDGE_LEFT, dp(WidgetTokens.TCOL_LEFT), TypedValue.COMPLEX_UNIT_DIP)

        // 开始胶囊：课程色淡底（预混 30%）+ 正文色字
        val pillTint = Accent.mixOn(palette.cardBase, color, WidgetTokens.PILL_TINT_ALPHA)
        val pillW = sized(WidgetTokens.TCOL_W, timeFactor)
        val pillH = sized(WidgetTokens.PILL_H, timeFactor)
        rv.setImageViewResource(START_BG[i], Drawables.solidRound())
        rv.setInt(START_BG[i], "setColorFilter", pillTint)
        // ⚠️ 必须显式给尺寸：FrameLayout 里「只有一个 match_parent 子节点」时，
        //    wrap_content 的父容器不会回填尺寸，ImageView 会被量成 0 高（胶囊底就整块消失）。

        rv.setTextViewText(START[i], row.startText)
        rv.setTextViewTextSize(START[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT * timeFactor))
        rv.setTextColor(START[i], if (exam) palette.onDanger else palette.text)
        // ⚠️ 不设固定高度：胶囊由文字撑开（宿主字更大时不会把字切头切脚）
        rv.setViewPadding(
            START[i],
            px(dp(WidgetTokens.PILL_PAD)), px(dp(WidgetTokens.PILL_PAD_V * metrics.textScale)),
            px(dp(WidgetTokens.PILL_PAD)), px(dp(WidgetTokens.PILL_PAD_V * metrics.textScale))
        )
        // 胶囊离卡片内边至少 TCOL_INSET（dp 单位，宿主自己换算密度）
        rv.setViewLayoutMargin(
            START_BOX[i], EDGE_TOP,
            dp(WidgetTokens.TCOL_INSET * metrics.textScale), TypedValue.COMPLEX_UNIT_DIP
        )

        // 竖直虚线 + 结束胶囊（玻璃底，中性字）
        val hasEnd = row.endText.isNotEmpty()
        rv.setViewVisibility(DASH[i], if (hasEnd) View.VISIBLE else View.GONE)
        rv.setImageViewResource(DASH[i], Drawables.dash(palette.dark))
        rv.setViewLayoutWidth(DASH[i], dp(WidgetTokens.DASH_W), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(DASH[i], dp(WidgetTokens.DASH_H), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(DASH[i], EDGE_TOP, dp(WidgetTokens.DASH_MARGIN), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(DASH[i], EDGE_BOTTOM, dp(WidgetTokens.DASH_MARGIN), TypedValue.COMPLEX_UNIT_DIP)

        rv.setViewVisibility(END_BOX[i], if (hasEnd) View.VISIBLE else View.GONE)
        if (hasEnd) {
            rv.setImageViewResource(END_BG[i], Drawables.tagGlass(palette.dark))

            rv.setTextViewText(END[i], row.endText)
            rv.setTextViewTextSize(END[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT * timeFactor))
            rv.setTextColor(END[i], if (exam) palette.onDanger else palette.textVariant)
            rv.setViewPadding(
                END[i],
                px(dp(WidgetTokens.PILL_PAD)), px(dp(WidgetTokens.PILL_PAD_V * metrics.textScale)),
                px(dp(WidgetTokens.PILL_PAD)), px(dp(WidgetTokens.PILL_PAD_V * metrics.textScale))
            )
            rv.setViewLayoutMargin(
                END_BOX[i], EDGE_BOTTOM,
                dp(WidgetTokens.TCOL_INSET * metrics.textScale), TypedValue.COMPLEX_UNIT_DIP
            )
        }

        // 课程色条（已结束褪到 35%）
        rv.setImageViewResource(BAR[i], Drawables.solidRound())
        rv.setInt(BAR[i], "setColorFilter", color)
        rv.setFloat(BAR[i], "setAlpha", if (row.past) WidgetTokens.PAST_STRIP_ALPHA else 1f)
        rv.setViewLayoutWidth(BAR[i], dp(WidgetTokens.STRIP_W), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], EDGE_LEFT, dp(WidgetTokens.STRIP_GAP_LEFT), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], EDGE_TOP, dp(WidgetTokens.STRIP_INSET), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(BAR[i], EDGE_BOTTOM, dp(WidgetTokens.STRIP_INSET), TypedValue.COMPLEX_UNIT_DIP)

        // 内容区
        rv.setViewLayoutMargin(BD[i], EDGE_LEFT, dp(WidgetTokens.STRIP_GAP_RIGHT), TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewPadding(
            BD[i],
            0, px(box(WidgetTokens.CARD_PAD_V)),
            px(dp(WidgetTokens.CARD_PAD_R)), px(box(WidgetTokens.CARD_PAD_V))
        )

        // 课名
        rv.setTextViewText(TITLE[i], row.title)
        rv.setTextViewTextSize(TITLE[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_TITLE * fontFactor(style, style.fontCourse, style.fontCourse)))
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
            rv.setImageViewResource(KIND_BG[i], Drawables.tagGlass(palette.dark))
            rv.setImageViewResource(KIND_RING[i], Drawables.ringFull())
            rv.setInt(KIND_RING[i], "setColorFilter", statusColor)
            rv.setTextViewText(KIND[i], row.statusLabel)
            rv.setTextViewTextSize(KIND[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT * tagFactor))
            rv.setTextColor(KIND[i], if (live) palette.onPrimaryContainer else palette.textVariant)
            rv.setViewPadding(KIND[i], px(dp(WidgetTokens.TAG_PAD_H)), px(dp(2f)), px(dp(WidgetTokens.TAG_PAD_H)), px(dp(2f)))
            rv.setViewLayoutMargin(KIND_BOX[i], EDGE_LEFT, dp(WidgetTokens.TITLE_TAG_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // 来源标（课程 / 考试 / 日程）
        rv.setViewVisibility(SRC_BOX[i], if (style.showKind) View.VISIBLE else View.GONE)
        if (style.showKind) {
            val sourceColor = when {
                exam -> palette.tagExam
                row.kind == Kind.SCHEDULE -> palette.tagManual
                else -> palette.tagCourse
            }
            rv.setImageViewResource(SRC_BG[i], Drawables.tagGlass(palette.dark))
            rv.setImageViewResource(SRC_RING[i], Drawables.ringFull())
            rv.setInt(SRC_RING[i], "setColorFilter", sourceColor)
            rv.setTextViewText(SRC[i], row.sourceLabel)
            rv.setTextViewTextSize(SRC[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT * tagFactor))
            rv.setTextColor(SRC[i], sourceColor)
            rv.setViewPadding(SRC[i], px(dp(WidgetTokens.TAG_PAD_H)), px(dp(2f)), px(dp(WidgetTokens.TAG_PAD_H)), px(dp(2f)))
            rv.setViewLayoutMargin(SRC_BOX[i], EDGE_LEFT, dp(WidgetTokens.TAG_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        // 地点 / 教师（各带图标；教师靠右）
        rv.setViewLayoutMargin(META[i], EDGE_TOP, box(WidgetTokens.CARD_CONTENT_GAP), TypedValue.COMPLEX_UNIT_DIP)

        val hasPlace = style.place && row.place.isNotEmpty()
        rv.setViewVisibility(PIN[i], if (hasPlace) View.VISIBLE else View.GONE)
        rv.setViewVisibility(PLACE[i], if (hasPlace) View.VISIBLE else View.GONE)
        if (hasPlace) {
            rv.setInt(PIN[i], "setColorFilter", palette.textVariant)
            rv.setViewLayoutWidth(PIN[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(PIN[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(PLACE[i], row.place)
            rv.setTextViewTextSize(PLACE[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_META * fontFactor(style, style.fontPlace, style.fontPlace)))
            rv.setTextColor(PLACE[i], if (exam) palette.onDanger else palette.textVariant)
            rv.setViewLayoutMargin(PLACE[i], EDGE_LEFT, dp(WidgetTokens.ICON_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }

        val hasTeacher = style.teacher && row.teacher.isNotEmpty()
        rv.setViewVisibility(PERSON[i], if (hasTeacher) View.VISIBLE else View.GONE)
        rv.setViewVisibility(TEACHER[i], if (hasTeacher) View.VISIBLE else View.GONE)
        if (hasTeacher) {
            rv.setInt(PERSON[i], "setColorFilter", palette.textVariant)
            rv.setViewLayoutWidth(PERSON[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(PERSON[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(PERSON[i], EDGE_LEFT, dp(WidgetTokens.CARD_META_GAP), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(TEACHER[i], row.teacher)
            rv.setTextViewTextSize(TEACHER[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.CARD_META * fontFactor(style, style.fontTeacher, style.fontTeacher)))
            rv.setTextColor(TEACHER[i], if (exam) palette.onDanger else palette.textVariant)
            rv.setViewLayoutMargin(TEACHER[i], EDGE_LEFT, dp(WidgetTokens.ICON_GAP), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    /** 编辑器字号：统一模式取 fontPercent，精细模式取各自那一项；范围 85%~120%。 */
    private fun fontFactor(style: Style, fineValue: Int, unified: Int): Float {
        val p = if (style.fontFine) fineValue else unified
        return p.coerceIn(WidgetTokens.MIN_FONT_PERCENT, WidgetTokens.MAX_FONT_PERCENT).toFloat() /
            WidgetTokens.FONT_PERCENT_BASE
    }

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
        const val EDGE_LEFT = 0
        const val EDGE_TOP = 1
        const val EDGE_RIGHT = 2
        const val EDGE_BOTTOM = 3

        val CARDS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
        val DAY_HEAD = intArrayOf(R.id.w_dayhead1, R.id.w_dayhead2, R.id.w_dayhead3, R.id.w_dayhead4, R.id.w_dayhead5, R.id.w_dayhead6)
        val DAY = intArrayOf(R.id.w_day1, R.id.w_day2, R.id.w_day3, R.id.w_day4, R.id.w_day5, R.id.w_day6)
        val DAY_WEEK = intArrayOf(R.id.w_dayweek1, R.id.w_dayweek2, R.id.w_dayweek3, R.id.w_dayweek4, R.id.w_dayweek5, R.id.w_dayweek6)
        val CARD_BG = intArrayOf(R.id.w_cardbg1, R.id.w_cardbg2, R.id.w_cardbg3, R.id.w_cardbg4, R.id.w_cardbg5, R.id.w_cardbg6)
        val FILL = intArrayOf(R.id.w_fill1, R.id.w_fill2, R.id.w_fill3, R.id.w_fill4, R.id.w_fill5, R.id.w_fill6)
        val TCOL = intArrayOf(R.id.w_tcol1, R.id.w_tcol2, R.id.w_tcol3, R.id.w_tcol4, R.id.w_tcol5, R.id.w_tcol6)
        val START_BOX = intArrayOf(R.id.w_sbox1, R.id.w_sbox2, R.id.w_sbox3, R.id.w_sbox4, R.id.w_sbox5, R.id.w_sbox6)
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
        val RING = intArrayOf(R.id.w_ring1, R.id.w_ring2, R.id.w_ring3, R.id.w_ring4, R.id.w_ring5, R.id.w_ring6)
        val SHEEN = intArrayOf(R.id.w_sheen1, R.id.w_sheen2, R.id.w_sheen3, R.id.w_sheen4, R.id.w_sheen5, R.id.w_sheen6)
    }
}
