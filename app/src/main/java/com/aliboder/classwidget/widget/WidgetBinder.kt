package com.aliboder.classwidget.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.aliboder.classwidget.R
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Drawables
import com.aliboder.classwidget.design.Theme
import com.aliboder.classwidget.ui.timeline.TimelineActivity

/**
 * 只做「把状态填进 RemoteViews」——不含任何业务判断。
 * 排版对齐小程序时间线：时间胶囊（课程色淡底）+ 课程色竖条 + 课名/标签 + 地点·教师（带图标）。
 * ★ 必须用 [Theme.wrap] 之后的 context：否则用户选的浅色/深色对桌面组件不生效。
 */
class WidgetBinder(private val appContext: Context, private val themeModeOverride: Int? = null) {

    fun bind(state: WidgetState, style: Style): RemoteViews {
        val ctx = if (themeModeOverride == null) Theme.wrap(appContext)
                  else Theme.wrap(appContext, themeModeOverride)
        val dark = Theme.isDark(ctx)
        val accent = Accent.forDark(Accent.color(style.accentIndex), dark)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_schedule)

        // 圆角 + 任意 ARGB：ImageView 的 shape 着色（SRC_ATOP 不透明 + 整层 alpha）
        rv.setImageViewResource(R.id.w_bg, Drawables.round(style.rootRadiusDp()))
        rv.setInt(R.id.w_bg, "setColorFilter", if (dark) 0xFF171B20.toInt() else 0xFFFFFFFF.toInt())
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100) / 100f)

        val s = state.fontScale
        val onSurface = ctx.getColor(R.color.cw_on_surface)
        val variant = ctx.getColor(R.color.cw_on_surface_variant)

        // ---- 表头 ----
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, 17f * s)
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, 12f * s)

        val cd = state.countdown
        if (cd != null) {
            rv.setViewVisibility(R.id.w_meta, View.GONE)
            rv.setViewVisibility(R.id.w_count, View.VISIBLE)
            rv.setTextViewText(R.id.w_count, cd.text)
            rv.setTextViewTextSize(R.id.w_count, TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setTextColor(R.id.w_count, if (cd.ongoing) accent else variant)
        } else {
            rv.setViewVisibility(R.id.w_count, View.GONE)
            rv.setViewVisibility(R.id.w_meta, if (state.metaText.isEmpty()) View.GONE else View.VISIBLE)
            rv.setTextViewText(R.id.w_meta, state.metaText)
            rv.setTextViewTextSize(R.id.w_meta, TypedValue.COMPLEX_UNIT_SP, 11f * s)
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
            rv.setInt(cardId, "setBackgroundResource",
                if (row.live) R.drawable.card_session_live_tl else R.drawable.card_session_tl)
            rv.setFloat(cardId, "setAlpha", if (row.dim && !row.live) 0.62f else 1f)

            // 时间胶囊：课程色 16% 淡底；上=开始，下=结束
            rv.setImageViewResource(CHIPS[i], R.drawable.w_time_chip)
            rv.setInt(CHIPS[i], "setColorFilter", Accent.alpha(row.barColor, 0.16f))
            rv.setTextViewText(STARTS[i], row.startText)
            rv.setTextViewTextSize(STARTS[i], TypedValue.COMPLEX_UNIT_SP, 11.5f * s)
            rv.setTextColor(STARTS[i], onSurface)
            rv.setTextViewText(ENDS[i], row.endText)
            rv.setTextViewTextSize(ENDS[i], TypedValue.COMPLEX_UNIT_SP, 10.5f * s)
            rv.setViewVisibility(ENDS[i], if (row.endText.isEmpty()) View.GONE else View.VISIBLE)

            // 课程色竖条
            rv.setImageViewResource(BARS[i], R.drawable.w_course_bar)
            rv.setInt(BARS[i], "setColorFilter", row.barColor)

            // 课名 + 身份标签
            rv.setTextViewText(TITLES[i], row.title)
            rv.setTextViewTextSize(TITLES[i], TypedValue.COMPLEX_UNIT_SP, 15f * s)
            val kindText = if (row.live) "进行中" else row.kindLabel
            rv.setTextViewText(KINDS[i], kindText)
            rv.setTextViewTextSize(KINDS[i], TypedValue.COMPLEX_UNIT_SP, 10f * s)
            rv.setInt(KINDS[i], "setBackgroundResource",
                if (row.live) R.drawable.w_kind_pill else R.drawable.w_kind_pill_mute)
            rv.setTextColor(KINDS[i], if (row.live) accent else variant)

            // 地点 / 教师（各带图标）
            val hasPlace = row.place.isNotEmpty()
            rv.setTextViewText(PLACES[i], row.place)
            rv.setTextViewTextSize(PLACES[i], TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setViewVisibility(PINS[i], if (hasPlace) View.VISIBLE else View.GONE)
            rv.setViewVisibility(PLACES[i], if (hasPlace) View.VISIBLE else View.GONE)

            val hasTeacher = row.teacher.isNotEmpty()
            rv.setTextViewText(TEACHERS[i], row.teacher)
            rv.setTextViewTextSize(TEACHERS[i], TypedValue.COMPLEX_UNIT_SP, 11f * s)
            rv.setViewVisibility(PERSONS[i], if (hasTeacher) View.VISIBLE else View.GONE)
            rv.setViewVisibility(TEACHERS[i], if (hasTeacher) View.VISIBLE else View.GONE)
        }

        // ---- 空态 ----
        if (state.isEmpty()) {
            rv.setViewVisibility(R.id.w_empty, View.VISIBLE)
            rv.setTextViewText(R.id.w_empty_t, state.emptyTitle)
            rv.setTextViewText(R.id.w_empty_s, state.emptySub)
            rv.setTextViewTextSize(R.id.w_empty_t, TypedValue.COMPLEX_UNIT_SP, 13f * s)
            rv.setTextViewTextSize(R.id.w_empty_s, TypedValue.COMPLEX_UNIT_SP, 11f * s)
        } else {
            rv.setViewVisibility(R.id.w_empty, View.GONE)
        }

        // ---- 页脚 ----
        val foot = listOf(state.footerLeft, state.footerRight).filter { it.isNotEmpty() }.joinToString("   ·   ")
        if (state.showFooter && foot.isNotEmpty()) {
            rv.setViewVisibility(R.id.w_foot, View.VISIBLE)
            rv.setTextViewText(R.id.w_foot, foot)
            rv.setTextViewTextSize(R.id.w_foot, TypedValue.COMPLEX_UNIT_SP, 10f * s)
        } else {
            rv.setViewVisibility(R.id.w_foot, View.GONE)
        }

        bindClick(ctx, rv)
        return rv
    }

    private fun bindClick(ctx: Context, rv: RemoteViews) {
        val open = Intent(ctx, TimelineActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(ctx, 0, open,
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
        val PINS = intArrayOf(R.id.w_pin1, R.id.w_pin2, R.id.w_pin3, R.id.w_pin4, R.id.w_pin5, R.id.w_pin6)
        val PLACES = intArrayOf(R.id.w_place1, R.id.w_place2, R.id.w_place3, R.id.w_place4, R.id.w_place5, R.id.w_place6)
        val PERSONS = intArrayOf(R.id.w_person1, R.id.w_person2, R.id.w_person3, R.id.w_person4, R.id.w_person5, R.id.w_person6)
        val TEACHERS = intArrayOf(R.id.w_teacher1, R.id.w_teacher2, R.id.w_teacher3, R.id.w_teacher4, R.id.w_teacher5, R.id.w_teacher6)
    }
}
