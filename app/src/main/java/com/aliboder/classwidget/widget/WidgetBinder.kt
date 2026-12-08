package com.aliboder.classwidget.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.aliboder.classwidget.R
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Drawables
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.ui.timeline.TimelineActivity

/**
 * 把状态填进 RemoteViews。
 *
 * ⭐ 唯一缩放口径：所有尺寸 = [WidgetSpec] 的 dp × k（k 见 WidgetSizing.plan）。
 *   字号、内距、胶囊、色条、圆角全部乘同一个 k ⇒ 组件就是小程序时间线的等比缩放。
 * ⛔ 不要在这里写任何「为了让 X 好看一点」的独立数字。
 */
class WidgetBinder(private val appContext: Context) {

    fun bind(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews {
        val rv = RemoteViews(appContext.packageName, R.layout.widget_schedule)
        val density = appContext.resources.displayMetrics.density
        val k = state.fontScale
        val hk = state.fontScale * state.headerScale
        val api31 = android.os.Build.VERSION.SDK_INT >= 31

        fun dp(v: Float): Int = (v * k * density).toInt()
        // ⚠️ 带文字的盒子必须乘 scaledDensity（= density × 系统字体缩放），
        //    否则「字用 sp 会随系统字体放大、盒子用 dp 不变」→ 部分设备底部被裁（已踩）。
        val scaled = appContext.resources.displayMetrics.scaledDensity
        fun sdp(v: Float): Int = (v * k * scaled).toInt()
        fun sp(v: Float): Float = v * k

        // ---- 背景 ----
        rv.setImageViewResource(R.id.w_bg, Drawables.rootRound(appContext, style.rootRadiusDp()))
        rv.setInt(R.id.w_bg, "setColorFilter", palette.rootBg)
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100) / 100f)

        val pad = dp(12f)
        // 顶部内距单独收紧一档，给课程卡让位
        rv.setViewPadding(R.id.w_body, pad, dp(10f), pad, pad)

        // ---- 表头 ----
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.HEADER_DATE * state.headerScale))
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.HEADER_WEEK * state.headerScale))
        rv.setTextColor(R.id.w_date, palette.text)
        rv.setTextColor(R.id.w_weekday, palette.textVariant)

        val cd = state.countdown
        if (cd != null) {
            rv.setViewVisibility(R.id.w_meta, View.GONE)
            rv.setViewVisibility(R.id.w_count, View.VISIBLE)
            rv.setTextViewText(R.id.w_count, cd.text)
            rv.setTextViewTextSize(R.id.w_count, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.HEADER_COUNT * state.headerScale))
            rv.setTextColor(R.id.w_count, if (cd.ongoing) palette.primary else palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_count, View.GONE)
            rv.setViewVisibility(R.id.w_meta, if (state.metaText.isEmpty()) View.GONE else View.VISIBLE)
            rv.setTextViewText(R.id.w_meta, state.metaText)
            rv.setTextViewTextSize(R.id.w_meta, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.HEADER_COUNT * state.headerScale))
            rv.setTextColor(R.id.w_meta, palette.textVariant)
        }

        // ---- 课程卡 ----
        for (i in 0 until WidgetSizing.MAX_ROWS) {
            val row = state.rows.getOrNull(i)
            val cardId = CARDS[i]
            if (row == null) {
                rv.setViewVisibility(cardId, View.GONE)
                continue
            }
            rv.setViewVisibility(cardId, View.VISIBLE)
            rv.setInt(cardId, "setBackgroundResource", if (row.live) palette.cardLiveRes else palette.cardBgRes)
            // 卡高固定按 k 缩放（长宽比恒定）；空余空间不上缴给卡片，避免比例被拉伸
            rv.setViewLayoutHeight(cardId, (sdp(WidgetSpec.CARD_MIN_H) + dp(1f)).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            rv.setViewPadding(cardId, dp(WidgetSpec.CARD_PAD_V), dp(WidgetSpec.CARD_PAD_V),
                dp(WidgetSpec.CARD_PAD_R), dp(WidgetSpec.CARD_PAD_V))
            if (api31) {
                rv.setViewLayoutMargin(cardId, 3, dp(WidgetSpec.CARD_GAP).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }
            rv.setFloat(cardId, "setAlpha", if (row.dim && !row.live) 0.55f else 1f)

            // 开始时间：课程色**淡底** + 屏上文字色（对齐小程序 .tm-pill--s）
            // 时间列（父容器）与胶囊一起缩放 —— 只缩胶囊不缩父容器就会被裁成"8:3"
            if (api31) rv.setViewLayoutWidth(TCOLS[i], dp(WidgetSpec.CARD_TIME_W).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            // 时间胶囊整块按 k 缩放（容器 + 文字同步，避免"字变大、胶囊不变"）
            if (api31) {
                rv.setViewLayoutWidth(CHIPBOXES[i], dp(WidgetSpec.PILL_W).toFloat(), TypedValue.COMPLEX_UNIT_PX)
                rv.setViewLayoutHeight(CHIPBOXES[i], sdp(WidgetSpec.PILL_START_H).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }
            rv.setImageViewResource(CHIPS[i], R.drawable.w_time_chip)
            rv.setInt(CHIPS[i], "setColorFilter", Accent.mixOn(palette.cardBg, row.barColor, 0.18f))
            // 胶囊尺寸由布局 + 字号决定；⛔ 不要用 setViewLayoutWidth/Height 改（会把圆角撑成方框）
            rv.setTextViewText(STARTS[i], row.startText)
            rv.setTextViewTextSize(STARTS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.PILL_TEXT))
            rv.setTextColor(STARTS[i], Accent.pickOn(Accent.mixOn(palette.cardBg, row.barColor, 0.18f)))

            // 虚线（连接两张胶囊）
            rv.setViewVisibility(DASHES[i], if (row.endText.isEmpty()) View.GONE else View.VISIBLE)
            if (api31) {
                rv.setViewLayoutWidth(DASHES[i], dp(WidgetSpec.DASH_W).toFloat(), TypedValue.COMPLEX_UNIT_PX)
                rv.setViewLayoutHeight(DASHES[i], sdp(WidgetSpec.DASH_H).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }

            // 结束时间：中性胶囊（对齐 .tm-pill--e）
            val hasEnd = row.endText.isNotEmpty()
            rv.setViewVisibility(ENDS[i], if (hasEnd) View.VISIBLE else View.GONE)
            rv.setTextViewText(ENDS[i], row.endText)
            rv.setTextViewTextSize(ENDS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.PILL_TEXT - 1f))
            rv.setTextColor(ENDS[i], palette.textVariant)
            rv.setInt(ENDS[i], "setBackgroundResource",
                if (palette.dark) R.drawable.w_pill_neutral_dark else R.drawable.w_pill_neutral)
            // 两个胶囊等宽等高：不加内距（加了会把文字挤成"小一圈"，就是你看到的大小不一）
            rv.setViewPadding(ENDS[i], 0, 0, 0, 0)
            if (api31) {
                rv.setViewLayoutWidth(ENDS[i], dp(WidgetSpec.PILL_W).toFloat(), TypedValue.COMPLEX_UNIT_PX)
                rv.setViewLayoutHeight(ENDS[i], sdp(WidgetSpec.PILL_END_H).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            }

            // 课程色竖条
            rv.setImageViewResource(BARS[i], R.drawable.w_course_bar)
            rv.setInt(BARS[i], "setColorFilter", row.barColor)
            if (api31) rv.setViewLayoutWidth(BARS[i], dp(WidgetSpec.STRIP_W).toFloat(), TypedValue.COMPLEX_UNIT_PX)

            // 课名
            rv.setTextViewText(TITLES[i], row.title)
            rv.setTextViewTextSize(TITLES[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.TITLE))
            rv.setTextColor(TITLES[i], palette.text)

            // 状态标（进行 / 结束）
            val hasStatus = style.showKind && row.statusLabel.isNotEmpty()
            rv.setViewVisibility(KINDS[i], if (hasStatus) View.VISIBLE else View.GONE)
            rv.setViewPadding(KINDS[i], dp(WidgetSpec.TAG_PAD_H), 0, dp(WidgetSpec.TAG_PAD_H), 0)
            if (api31) rv.setViewLayoutHeight(KINDS[i], sdp(WidgetSpec.TAG_H).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            rv.setTextViewText(KINDS[i], row.statusLabel)
            rv.setTextViewTextSize(KINDS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.TAG_TEXT))
            rv.setInt(KINDS[i], "setBackgroundResource", if (row.live) palette.pillLiveRes else palette.pillRes)
            rv.setTextColor(KINDS[i], if (row.live) palette.primary else palette.textVariant)

            // 来源标（课程 / 考试 / 日程）：身份色描边 + 身份色字（对齐 .tg--course / --exam / --manual）
            val hasSrc = style.showKind && row.kindLabel.isNotEmpty()
            rv.setViewVisibility(SRCS[i], if (hasSrc) View.VISIBLE else View.GONE)
            rv.setViewPadding(SRCS[i], dp(WidgetSpec.TAG_PAD_H), 0, dp(WidgetSpec.TAG_PAD_H), 0)
            if (api31) rv.setViewLayoutHeight(SRCS[i], sdp(WidgetSpec.TAG_H).toFloat(), TypedValue.COMPLEX_UNIT_PX)
            rv.setTextViewText(SRCS[i], row.kindLabel)
            rv.setTextViewTextSize(SRCS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.TAG_TEXT))
            rv.setInt(SRCS[i], "setBackgroundResource", palette.pillRes)
            rv.setTextColor(SRCS[i], when (row.kindLabel) {
                "考试" -> palette.danger
                "日程" -> MANUAL
                else -> palette.primary
            })

            // 地点 / 教师
            val hasPlace = style.place && row.place.isNotEmpty()
            rv.setTextViewText(PLACES[i], row.place)
            rv.setTextViewTextSize(PLACES[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.META))
            rv.setTextColor(PLACES[i], palette.textVariant)
            rv.setViewVisibility(PINS[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setViewVisibility(PLACES[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setInt(PINS[i], "setColorFilter", palette.textVariant)
            if (api31) { rv.setViewLayoutWidth(PINS[i], dp(WidgetSpec.ICON).toFloat(), TypedValue.COMPLEX_UNIT_PX); rv.setViewLayoutHeight(PINS[i], dp(WidgetSpec.ICON).toFloat(), TypedValue.COMPLEX_UNIT_PX) }

            val hasTeacher = style.teacher && row.teacher.isNotEmpty()
            rv.setTextViewText(TEACHERS[i], row.teacher)
            rv.setTextViewTextSize(TEACHERS[i], TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.META))
            rv.setTextColor(TEACHERS[i], palette.textVariant)
            rv.setViewVisibility(PERSONS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setViewVisibility(TEACHERS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setInt(PERSONS[i], "setColorFilter", palette.textVariant)
            if (api31) { rv.setViewLayoutWidth(PERSONS[i], dp(WidgetSpec.ICON).toFloat(), TypedValue.COMPLEX_UNIT_PX); rv.setViewLayoutHeight(PERSONS[i], dp(WidgetSpec.ICON).toFloat(), TypedValue.COMPLEX_UNIT_PX) }
        }

        // ---- 空态 / 页脚 ----
        if (state.isEmpty()) {
            rv.setViewVisibility(R.id.w_empty, View.VISIBLE)
            rv.setTextViewText(R.id.w_empty_t, state.emptyTitle)
            rv.setTextViewText(R.id.w_empty_s, state.emptySub)
            rv.setTextViewTextSize(R.id.w_empty_t, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.META))
            rv.setTextViewTextSize(R.id.w_empty_s, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.FOOTER))
            rv.setTextColor(R.id.w_empty_t, palette.text)
            rv.setTextColor(R.id.w_empty_s, palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_empty, View.GONE)
        }

        val foot = listOf(state.footerLeft, state.footerRight).filter { it.isNotEmpty() }.joinToString("   ·   ")
        if (state.showFooter && foot.isNotEmpty()) {
            rv.setViewVisibility(R.id.w_foot, View.VISIBLE)
            rv.setTextViewText(R.id.w_foot, foot)
            rv.setTextViewTextSize(R.id.w_foot, TypedValue.COMPLEX_UNIT_SP, sp(WidgetSpec.FOOTER))
            rv.setTextColor(R.id.w_foot, palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_foot, View.GONE)
        }

        bindClick(rv)
        return rv
    }

    private fun bindClick(rv: RemoteViews) {
        val open = Intent(appContext, TimelineActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(appContext, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        rv.setOnClickPendingIntent(R.id.w_root, pi)
        rv.setOnClickPendingIntent(R.id.w_empty, pi)
    }

    private companion object {
        const val MANUAL = 0xFF7C52DB.toInt()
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
