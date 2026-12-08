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
 * 把状态填进 RemoteViews —— 不含业务判断。
 *
 * ★ 所有颜色都来自 [WidgetPalette]（代码算好的），不从资源限定符取：
 *   桌面进程按它自己的配置 inflate，values-night 不会跟随应用内选择。
 */
class WidgetBinder(private val appContext: Context) {

    fun bind(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews {
        val rv = RemoteViews(appContext.packageName, R.layout.widget_schedule)

        // 圆角 + 任意 ARGB：ImageView 的 shape 着色（SRC_ATOP 不透明 + 整层 alpha）
        rv.setImageViewResource(R.id.w_bg, Drawables.rootRound(appContext, style.rootRadiusDp()))
        rv.setInt(R.id.w_bg, "setColorFilter", palette.rootBg)
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100) / 100f)

        val s = state.fontScale
        val density = appContext.resources.displayMetrics.density
        val padPx = (state.padDp * density).toInt()
        val cardPadPx = (state.padDp * 0.66f * density).toInt()

        // 内距 / 间距都是「比例」推出来的，不是固定 dp —— 换机型/换比例才不会跑版
        rv.setViewPadding(R.id.w_body, padPx, padPx, padPx, padPx)

        // ---- 表头 ----
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, 16.5f * s)
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, 12.5f * s)
        rv.setTextColor(R.id.w_date, palette.text)
        rv.setTextColor(R.id.w_weekday, palette.textVariant)

        val cd = state.countdown
        if (cd != null) {
            rv.setViewVisibility(R.id.w_meta, View.GONE)
            rv.setViewVisibility(R.id.w_count, View.VISIBLE)
            rv.setTextViewText(R.id.w_count, cd.text)
            rv.setTextViewTextSize(R.id.w_count, TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setTextColor(R.id.w_count, if (cd.ongoing) palette.primary else palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_count, View.GONE)
            rv.setViewVisibility(R.id.w_meta, if (state.metaText.isEmpty()) View.GONE else View.VISIBLE)
            rv.setTextViewText(R.id.w_meta, state.metaText)
            rv.setTextViewTextSize(R.id.w_meta, TypedValue.COMPLEX_UNIT_SP, 11f * s)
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
            rv.setViewPadding(cardId, cardPadPx, cardPadPx, cardPadPx, cardPadPx)
            // Android 12+：卡片高度/间距按 plan 精确下发（官方 RemoteViews 布局动作），比例才准
            // 卡片高度交给内容（wrap_content）：真实高度由「行数/字号/内距」的比例控制，
            // 不用 setViewLayoutHeight 等分 —— 实测会把卡片撑满整块，反而失真。
            rv.setFloat(cardId, "setAlpha", if (row.dim && !row.live) 0.6f else 1f)

            // 时间胶囊：课程色淡底（深浅两档浓度）+ 开始时间；下面是结束时间
            // 开始时间：课程色**实底**胶囊 + 按对比度算出的字色（对齐小程序 .tm-pill--s）
            rv.setImageViewResource(CHIPS[i], R.drawable.w_time_chip)
            rv.setInt(CHIPS[i], "setColorFilter", row.barColor)
            rv.setTextViewText(STARTS[i], row.startText)
            rv.setTextViewTextSize(STARTS[i], TypedValue.COMPLEX_UNIT_SP, 12f * s)
            rv.setTextColor(STARTS[i], row.onColor)

            // 结束时间：中性胶囊（对齐 .tm-pill--e）
            val hasEnd = row.endText.isNotEmpty()
            rv.setViewVisibility(ENDS[i], if (hasEnd) View.VISIBLE else View.GONE)
            rv.setViewVisibility(DASHES[i], if (hasEnd) View.VISIBLE else View.GONE)
            rv.setTextViewText(ENDS[i], row.endText)
            rv.setTextViewTextSize(ENDS[i], TypedValue.COMPLEX_UNIT_SP, 10.5f * s)
            rv.setTextColor(ENDS[i], palette.textVariant)
            rv.setInt(ENDS[i], "setBackgroundResource",
                if (palette.dark) R.drawable.w_pill_neutral_dark else R.drawable.w_pill_neutral)
            rv.setViewPadding(ENDS[i], (6 * density).toInt(), (2 * density).toInt(),
                (6 * density).toInt(), (2 * density).toInt())

            // 课程色竖条
            rv.setImageViewResource(BARS[i], R.drawable.w_course_bar)
            rv.setInt(BARS[i], "setColorFilter", row.barColor)

            // 课名 + 身份标签
            rv.setTextViewText(TITLES[i], row.title)
            rv.setTextViewTextSize(TITLES[i], TypedValue.COMPLEX_UNIT_SP, 15f * s)
            rv.setTextColor(TITLES[i], palette.text)
            // 两个标：状态标（进行/结束）+ 来源标（课程/考试/日程），规格一致（对齐 .tg--st / .tg--src）
            val hasStatus = style.showKind && row.statusLabel.isNotEmpty()
            rv.setViewVisibility(KINDS[i], if (hasStatus) View.VISIBLE else View.GONE)
            rv.setViewPadding(KINDS[i], (9 * density).toInt(), 0, (9 * density).toInt(), 0)
            rv.setTextViewText(KINDS[i], row.statusLabel)
            rv.setTextViewTextSize(KINDS[i], TypedValue.COMPLEX_UNIT_SP, 10f * s)
            rv.setInt(KINDS[i], "setBackgroundResource", if (row.live) palette.pillLiveRes else palette.pillRes)
            rv.setTextColor(KINDS[i], if (row.live) palette.primary else palette.textVariant)

            val hasSrc = style.showKind && row.kindLabel.isNotEmpty()
            rv.setViewVisibility(SRCS[i], if (hasSrc) View.VISIBLE else View.GONE)
            rv.setViewPadding(SRCS[i], (9 * density).toInt(), 0, (9 * density).toInt(), 0)
            rv.setTextViewText(SRCS[i], row.kindLabel)
            rv.setTextViewTextSize(SRCS[i], TypedValue.COMPLEX_UNIT_SP, 10f * s)
            rv.setInt(SRCS[i], "setBackgroundResource", palette.pillRes)
            rv.setTextColor(SRCS[i], palette.textVariant)

            // 地点 / 教师（图标也统一染成次要色）
            val hasPlace = style.place && row.place.isNotEmpty()
            rv.setTextViewText(PLACES[i], row.place)
            rv.setTextViewTextSize(PLACES[i], TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setTextColor(PLACES[i], palette.textVariant)
            rv.setViewVisibility(PINS[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setViewVisibility(PLACES[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setInt(PINS[i], "setColorFilter", palette.textVariant)

            val hasTeacher = style.teacher && row.teacher.isNotEmpty()
            rv.setTextViewText(TEACHERS[i], row.teacher)
            rv.setTextViewTextSize(TEACHERS[i], TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setTextColor(TEACHERS[i], palette.textVariant)
            rv.setViewVisibility(PERSONS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setViewVisibility(TEACHERS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setInt(PERSONS[i], "setColorFilter", palette.textVariant)
        }

        // ---- 空态 ----
        if (state.isEmpty()) {
            rv.setViewVisibility(R.id.w_empty, View.VISIBLE)
            rv.setTextViewText(R.id.w_empty_t, state.emptyTitle)
            rv.setTextViewText(R.id.w_empty_s, state.emptySub)
            rv.setTextViewTextSize(R.id.w_empty_t, TypedValue.COMPLEX_UNIT_SP, 13f * s)
            rv.setTextViewTextSize(R.id.w_empty_s, TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setTextColor(R.id.w_empty_t, palette.text)
            rv.setTextColor(R.id.w_empty_s, palette.textVariant)
        } else {
            rv.setViewVisibility(R.id.w_empty, View.GONE)
        }

        // ---- 页脚 ----
        val foot = listOf(state.footerLeft, state.footerRight).filter { it.isNotEmpty() }.joinToString("   ·   ")
        if (state.showFooter && foot.isNotEmpty()) {
            rv.setViewVisibility(R.id.w_foot, View.VISIBLE)
            rv.setTextViewText(R.id.w_foot, foot)
            rv.setTextViewTextSize(R.id.w_foot, TypedValue.COMPLEX_UNIT_SP, 10f * s)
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
        val CARDS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
        val CHIPS = intArrayOf(R.id.w_chip1, R.id.w_chip2, R.id.w_chip3, R.id.w_chip4, R.id.w_chip5, R.id.w_chip6)
        val STARTS = intArrayOf(R.id.w_start1, R.id.w_start2, R.id.w_start3, R.id.w_start4, R.id.w_start5, R.id.w_start6)
        val ENDS = intArrayOf(R.id.w_end1, R.id.w_end2, R.id.w_end3, R.id.w_end4, R.id.w_end5, R.id.w_end6)
        val BARS = intArrayOf(R.id.w_bar1, R.id.w_bar2, R.id.w_bar3, R.id.w_bar4, R.id.w_bar5, R.id.w_bar6)
        val TITLES = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5, R.id.w_title6)
        val KINDS = intArrayOf(R.id.w_kind1, R.id.w_kind2, R.id.w_kind3, R.id.w_kind4, R.id.w_kind5, R.id.w_kind6)
        val DASHES = intArrayOf(R.id.w_dash1, R.id.w_dash2, R.id.w_dash3, R.id.w_dash4, R.id.w_dash5, R.id.w_dash6)
        val SRCS = intArrayOf(R.id.w_src1, R.id.w_src2, R.id.w_src3, R.id.w_src4, R.id.w_src5, R.id.w_src6)
        val PINS = intArrayOf(R.id.w_pin1, R.id.w_pin2, R.id.w_pin3, R.id.w_pin4, R.id.w_pin5, R.id.w_pin6)
        val PLACES = intArrayOf(R.id.w_place1, R.id.w_place2, R.id.w_place3, R.id.w_place4, R.id.w_place5, R.id.w_place6)
        val PERSONS = intArrayOf(R.id.w_person1, R.id.w_person2, R.id.w_person3, R.id.w_person4, R.id.w_person5, R.id.w_person6)
        val TEACHERS = intArrayOf(R.id.w_teacher1, R.id.w_teacher2, R.id.w_teacher3, R.id.w_teacher4, R.id.w_teacher5, R.id.w_teacher6)
    }
}
