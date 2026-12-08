package com.aliboder.classwidget.widget2.render

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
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
import com.aliboder.classwidget.widget2.spec.WidgetTokens

/**
 * (WidgetState, Style, WidgetPalette, context) → RemoteViews：**只做绑定**。
 *
 * 三条硬规则：
 *   · 所有尺寸从 [WidgetTokens] × state.metrics（不再出现裸 dp 数字）；
 *   · 带文字的盒子（卡高/胶囊/标签/内距）统一乘 state.metrics.textScale，字号用 SP 交给系统缩放；
 *   · 颜色只从 WidgetPalette 或 state.rows[].barColor（CourseColors 的结果）取，⛔ 不写魔法色值。
 */
class WidgetRenderer(private val context: Context) {

    fun render(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_schedule)
        val m = state.metrics
        val density = context.resources.displayMetrics.density
        val api31 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        /** 设计 dp → 下发 dp（含 s 与系统字体缩放） */
        fun dp(v: Float): Float = v * m.scale * m.textScale

        /** 下发 dp → 像素（RemoteViews 的内距接口只收 px） */
        fun px(v: Float): Int = Math.round(v * density)

        /** 设计字号 → 下发 sp（系统字体缩放由 SP 单位负责） */
        fun sp(v: Float): Float = v * m.scale

        // ---- 背景 ----
        rv.setImageViewResource(R.id.w_bg, Drawables.rootRound(context, style.rootRadiusDp()))
        rv.setInt(R.id.w_bg, "setColorFilter", palette.rootBg)
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100).toFloat() / WidgetTokens.ALPHA_PERCENT_BASE)

        // ---- 屏体内距（水平用 metrics.padDp，与行数预算同源）----
        rv.setViewPadding(
            R.id.w_body,
            px(m.padDp),
            px(m.padDp * WidgetTokens.BODY_TOP_RATIO),
            px(m.padDp),
            px(m.padDp)
        )

        // ---- 段头 ----
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEADER_DATE * m.headerScale))
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEADER_WEEK * m.headerScale))
        rv.setTextColor(R.id.w_date, palette.text)
        rv.setTextColor(R.id.w_weekday, palette.textVariant)

        val countdown = state.countdown
        if (countdown != null) {
            rv.setViewVisibility(R.id.w_meta, View.GONE)
            rv.setViewVisibility(R.id.w_count, View.VISIBLE)
            rv.setTextViewText(R.id.w_count, countdown.text)
            rv.setTextViewTextSize(R.id.w_count, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEADER_COUNT * m.headerScale))
            rv.setTextColor(R.id.w_count, if (countdown.ongoing) palette.primary else palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_count, View.GONE)
            rv.setViewVisibility(R.id.w_meta, if (state.metaText.isEmpty()) View.GONE else View.VISIBLE)
            rv.setTextViewText(R.id.w_meta, state.metaText)
            rv.setTextViewTextSize(R.id.w_meta, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.HEADER_COUNT * m.headerScale))
            rv.setTextColor(R.id.w_meta, palette.textVariant)
        }

        // ---- 课程卡 ----
        for (i in 0 until WidgetTokens.MAX_ROWS) {
            val row = state.rows.getOrNull(i)
            val cardId = CARDS[i]
            if (row == null) {
                rv.setViewVisibility(cardId, View.GONE)
                continue
            }
            rv.setViewVisibility(cardId, View.VISIBLE)
            // 考试用调色板的 danger；其余用 Session.color / CourseColors 的结果
            val barColor = if (row.kind == Kind.EXAM) palette.danger else row.barColor

            rv.setInt(cardId, "setBackgroundResource", if (row.live) palette.cardLiveRes else palette.cardBgRes)
            // 卡宽交还父容器（铺满，不留左右空档）；卡高只按 s 缩放，绝不拉伸
            rv.setViewLayoutHeight(cardId, m.cardRenderHeightDp, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewPadding(
                cardId,
                px(dp(WidgetTokens.CARD_PAD_V)),
                px(dp(WidgetTokens.CARD_PAD_V)),
                px(dp(WidgetTokens.CARD_PAD_R)),
                px(dp(WidgetTokens.CARD_PAD_V))
            )
            if (api31) {
                rv.setViewLayoutMargin(cardId, WidgetTokens.MARGIN_EDGE_BOTTOM, m.gapDp, TypedValue.COMPLEX_UNIT_DIP)
            }
            rv.setFloat(cardId, "setAlpha", if (row.dim && !row.live) WidgetTokens.CARD_ALPHA_DIM else 1f)

            // 时间列父容器与胶囊一起缩放 —— 只缩胶囊不缩父容器会被裁成「8:3」（历史教训）
            if (api31) rv.setViewLayoutWidth(TCOLS[i], dp(WidgetTokens.CARD_TIME_W), TypedValue.COMPLEX_UNIT_DIP)
            if (api31) {
                rv.setViewLayoutWidth(CHIPBOXES[i], dp(WidgetTokens.PILL_W), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutHeight(CHIPBOXES[i], dp(WidgetTokens.PILL_START_H), TypedValue.COMPLEX_UNIT_DIP)
            }
            val chipColor = Accent.mixOn(palette.cardBg, barColor, WidgetTokens.CHIP_TINT_ALPHA)
            rv.setImageViewResource(CHIPS[i], R.drawable.w_time_chip)
            rv.setInt(CHIPS[i], "setColorFilter", chipColor)
            rv.setTextViewText(STARTS[i], row.startText)
            rv.setTextViewTextSize(STARTS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT))
            rv.setTextColor(STARTS[i], Accent.pickOn(chipColor))

            // 虚线（连接开始 / 结束两张胶囊）
            rv.setViewVisibility(DASHES[i], if (row.endText.isEmpty()) View.GONE else View.VISIBLE)
            if (api31) {
                rv.setViewLayoutWidth(DASHES[i], dp(WidgetTokens.DASH_W), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutHeight(DASHES[i], dp(WidgetTokens.DASH_H), TypedValue.COMPLEX_UNIT_DIP)
            }

            // 结束时间：中性胶囊
            val hasEnd = row.endText.isNotEmpty()
            rv.setViewVisibility(ENDS[i], if (hasEnd) View.VISIBLE else View.GONE)
            rv.setTextViewText(ENDS[i], row.endText)
            rv.setTextViewTextSize(ENDS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.PILL_TEXT_END))
            rv.setTextColor(ENDS[i], palette.textVariant)
            rv.setInt(ENDS[i], "setBackgroundResource", if (palette.dark) R.drawable.w_pill_neutral_dark else R.drawable.w_pill_neutral)
            rv.setViewPadding(ENDS[i], 0, 0, 0, 0)
            if (api31) {
                rv.setViewLayoutWidth(ENDS[i], dp(WidgetTokens.PILL_W), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutHeight(ENDS[i], dp(WidgetTokens.PILL_END_H), TypedValue.COMPLEX_UNIT_DIP)
            }

            // 课程色竖条
            rv.setImageViewResource(BARS[i], R.drawable.w_course_bar)
            rv.setInt(BARS[i], "setColorFilter", barColor)
            if (api31) rv.setViewLayoutWidth(BARS[i], dp(WidgetTokens.STRIP_W), TypedValue.COMPLEX_UNIT_DIP)

            // 课名
            rv.setTextViewText(TITLES[i], row.title)
            rv.setTextViewTextSize(TITLES[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TITLE))
            rv.setTextColor(TITLES[i], palette.text)

            // 状态标（进行 / 结束）
            val hasStatus = style.showKind && row.statusLabel.isNotEmpty()
            rv.setViewVisibility(KINDS[i], if (hasStatus) View.VISIBLE else View.GONE)
            rv.setViewPadding(KINDS[i], px(dp(WidgetTokens.TAG_PAD_H)), 0, px(dp(WidgetTokens.TAG_PAD_H)), 0)
            if (api31) rv.setViewLayoutHeight(KINDS[i], dp(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(KINDS[i], row.statusLabel)
            rv.setTextViewTextSize(KINDS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT))
            rv.setInt(KINDS[i], "setBackgroundResource", if (row.live) palette.pillLiveRes else palette.pillRes)
            rv.setTextColor(KINDS[i], if (row.live) palette.primary else palette.textVariant)

            // 来源标（课程 / 考试 / 日程）：身份色字，底色统一
            rv.setViewVisibility(SRCS[i], if (style.showKind) View.VISIBLE else View.GONE)
            rv.setViewPadding(SRCS[i], px(dp(WidgetTokens.TAG_PAD_H)), 0, px(dp(WidgetTokens.TAG_PAD_H)), 0)
            if (api31) rv.setViewLayoutHeight(SRCS[i], dp(WidgetTokens.TAG_H), TypedValue.COMPLEX_UNIT_DIP)
            rv.setTextViewText(SRCS[i], row.kind.label)
            rv.setTextViewTextSize(SRCS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.TAG_TEXT))
            rv.setInt(SRCS[i], "setBackgroundResource", palette.pillRes)
            rv.setTextColor(SRCS[i], when (row.kind) {
                Kind.EXAM -> palette.danger
                Kind.SCHEDULE -> palette.schedule
                else -> palette.primary
            })

            // 地点 / 教师
            val hasPlace = style.place && row.place.isNotEmpty()
            rv.setTextViewText(PLACES[i], row.place)
            rv.setTextViewTextSize(PLACES[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.META))
            rv.setTextColor(PLACES[i], palette.textVariant)
            rv.setViewVisibility(PINS[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setViewVisibility(PLACES[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setInt(PINS[i], "setColorFilter", palette.textVariant)
            if (api31) {
                rv.setViewLayoutWidth(PINS[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutHeight(PINS[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            }

            val hasTeacher = style.teacher && row.teacher.isNotEmpty()
            rv.setTextViewText(TEACHERS[i], row.teacher)
            rv.setTextViewTextSize(TEACHERS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.META))
            rv.setTextColor(TEACHERS[i], palette.textVariant)
            rv.setViewVisibility(PERSONS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setViewVisibility(TEACHERS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setInt(PERSONS[i], "setColorFilter", palette.textVariant)
            if (api31) {
                rv.setViewLayoutWidth(PERSONS[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
                rv.setViewLayoutHeight(PERSONS[i], dp(WidgetTokens.ICON), TypedValue.COMPLEX_UNIT_DIP)
            }
        }

        // ---- 空态 / 页脚 ----
        if (state.isEmpty()) {
            rv.setViewVisibility(R.id.w_empty, View.VISIBLE)
            rv.setTextViewText(R.id.w_empty_t, state.emptyTitle)
            rv.setTextViewText(R.id.w_empty_s, state.emptySub)
            rv.setTextViewTextSize(R.id.w_empty_t, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.META))
            rv.setTextViewTextSize(R.id.w_empty_s, TypedValue.COMPLEX_UNIT_SP, sp(WidgetTokens.FOOTER))
            rv.setTextColor(R.id.w_empty_t, palette.text)
            rv.setTextColor(R.id.w_empty_s, palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_empty, View.GONE)
        }
        // 页脚自 2026-12-08 起停用：不占预算、不显示
        rv.setViewVisibility(R.id.w_foot, View.GONE)

        bindClick(rv)
        return rv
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
        val CARDS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
        val TCOLS = intArrayOf(R.id.w_tcol1, R.id.w_tcol2, R.id.w_tcol3, R.id.w_tcol4, R.id.w_tcol5, R.id.w_tcol6)
        val CHIPBOXES = intArrayOf(R.id.w_chipbox1, R.id.w_chipbox2, R.id.w_chipbox3, R.id.w_chipbox4, R.id.w_chipbox5, R.id.w_chipbox6)
        val CHIPS = intArrayOf(R.id.w_chip1, R.id.w_chip2, R.id.w_chip3, R.id.w_chip4, R.id.w_chip5, R.id.w_chip6)
        val STARTS = intArrayOf(R.id.w_start1, R.id.w_start2, R.id.w_start3, R.id.w_start4, R.id.w_start5, R.id.w_start6)
        val ENDS = intArrayOf(R.id.w_end1, R.id.w_end2, R.id.w_end3, R.id.w_end4, R.id.w_end5, R.id.w_end6)
        val DASHES = intArrayOf(R.id.w_dash1, R.id.w_dash2, R.id.w_dash3, R.id.w_dash4, R.id.w_dash5, R.id.w_dash6)
        val BARS = intArrayOf(R.id.w_bar1, R.id.w_bar2, R.id.w_bar3, R.id.w_bar4, R.id.w_bar5, R.id.w_bar6)
        val TITLES = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5, R.id.w_title6)
        val KINDS = intArrayOf(R.id.w_kind1, R.id.w_kind2, R.id.w_kind3, R.id.w_kind4, R.id.w_kind5, R.id.w_kind6)
        val SRCS = intArrayOf(R.id.w_src1, R.id.w_src2, R.id.w_src3, R.id.w_src4, R.id.w_src5, R.id.w_src6)
        val PINS = intArrayOf(R.id.w_pin1, R.id.w_pin2, R.id.w_pin3, R.id.w_pin4, R.id.w_pin5, R.id.w_pin6)
        val PLACES = intArrayOf(R.id.w_place1, R.id.w_place2, R.id.w_place3, R.id.w_place4, R.id.w_place5, R.id.w_place6)
        val PERSONS = intArrayOf(R.id.w_person1, R.id.w_person2, R.id.w_person3, R.id.w_person4, R.id.w_person5, R.id.w_person6)
        val TEACHERS = intArrayOf(R.id.w_teacher1, R.id.w_teacher2, R.id.w_teacher3, R.id.w_teacher4, R.id.w_teacher5, R.id.w_teacher6)
    }
}
