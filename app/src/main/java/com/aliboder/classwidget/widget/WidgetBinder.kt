package com.aliboder.classwidget.widget

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.aliboder.classwidget.ui.timeline.TimelineActivity
import com.aliboder.classwidget.R
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Drawables
import com.aliboder.classwidget.design.Theme

/**
 * 只做「把状态填进 RemoteViews」—— 不含任何业务判断。
 * ★ 必须用 [Theme.wrap] 之后的 context：否则用户选的浅色/深色对桌面组件不生效（旧版的老毛病）。
 */
class WidgetBinder(private val appContext: Context, private val themeModeOverride: Int? = null) {

    fun bind(state: WidgetState, style: Style): RemoteViews {
        val ctx = if (themeModeOverride == null) Theme.wrap(appContext) else Theme.wrap(appContext, themeModeOverride)
        val dark = Theme.isDark(ctx)
        val accent = Accent.forDark(Accent.color(style.accentIndex), dark)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_schedule)

        // 圆角 + 任意 ARGB：换 ImageView 的 shape 资源再着色（RemoteViews 只有这条路）
        rv.setImageViewResource(R.id.w_bg, Drawables.round(style.rootRadiusDp()))
        // ⚠️ ImageView.setColorFilter(int) 用的是 SRC_ATOP：源图不透明 ⇒ 结果也不透明（半透明色会变成灰板）。
        //    所以「着色用不透明色 + 整层 alpha」两步走。
        rv.setInt(R.id.w_bg, "setColorFilter", if (dark) 0xFF171B20.toInt() else 0xFFFFFFFF.toInt())
        rv.setFloat(R.id.w_bg, "setAlpha", style.alpha.coerceIn(0, 100) / 100f)

        // ---- 表头 ----
        val s = state.fontScale
        rv.setTextViewText(R.id.w_date, state.dateText)
        rv.setTextViewText(R.id.w_weekday, state.weekdayText)
        rv.setTextViewTextSize(R.id.w_date, TypedValue.COMPLEX_UNIT_SP, 15f * s)
        rv.setTextViewTextSize(R.id.w_weekday, TypedValue.COMPLEX_UNIT_SP, 11f * s)

        val cd = state.countdown
        if (cd != null) {
            rv.setViewVisibility(R.id.w_meta, View.GONE)
            rv.setViewVisibility(R.id.w_count, View.VISIBLE)
            rv.setTextViewTextSize(R.id.w_count, TypedValue.COMPLEX_UNIT_SP, 10.5f * s)
            rv.setTextColor(R.id.w_count, if (cd.ongoing) accent else ctx.getColor(R.color.cw_on_surface_variant))
            rv.setChronometer(R.id.w_count, cd.base, cd.format, true)
            rv.setChronometerCountDown(R.id.w_count, true)
        } else {
            rv.setViewVisibility(R.id.w_count, View.GONE)
            if (state.metaText.isEmpty()) {
                rv.setViewVisibility(R.id.w_meta, View.GONE)
            } else {
                rv.setViewVisibility(R.id.w_meta, View.VISIBLE)
                rv.setTextViewText(R.id.w_meta, state.metaText)
                rv.setTextViewTextSize(R.id.w_meta, TypedValue.COMPLEX_UNIT_SP, 10.5f * s)
            }
        }

        // ---- 课程行 ----
        val rowH = WidgetSizing.rowHeightDp(style)
        for (i in 0 until WidgetSizing.MAX_ROWS) {
            val row = state.rows.getOrNull(i)
            val rowId = ROWS[i]
            if (row == null) {
                rv.setViewVisibility(rowId, View.GONE)
                continue
            }
            rv.setViewVisibility(rowId, View.VISIBLE)
            rv.setInt(rowId, "setBackgroundResource", if (row.live) R.drawable.w_row_live else R.drawable.w_row_plain)
            rv.setFloat(rowId, "setAlpha", if (row.dim && !row.live) 0.45f else 1f)
            if (rowH > 0) rv.setInt(rowId, "setMinimumHeight", dp(rowH))

            rv.setInt(DOTS[i], "setColorFilter", row.dotColor)
            rv.setTextViewText(STARTS[i], row.startText)
            rv.setTextViewText(ENDS[i], row.endText)
            rv.setTextViewTextSize(STARTS[i], TypedValue.COMPLEX_UNIT_SP, 11.5f * s)
            rv.setTextViewTextSize(ENDS[i], TypedValue.COMPLEX_UNIT_SP, 10f * s)

            rv.setTextViewText(TITLES[i], row.title)
            rv.setTextViewTextSize(TITLES[i], TypedValue.COMPLEX_UNIT_SP, 13.5f * s)
            if (row.sub.isEmpty()) {
                rv.setViewVisibility(SUBS[i], View.GONE)
            } else {
                rv.setViewVisibility(SUBS[i], View.VISIBLE)
                rv.setTextViewText(SUBS[i], row.sub)
                rv.setTextViewTextSize(SUBS[i], TypedValue.COMPLEX_UNIT_SP, 10.5f * s)
            }

            if (row.progress >= 0) {
                rv.setViewVisibility(BARS[i], View.VISIBLE)
                rv.setProgressBar(BARS[i], 100, row.progress, false)
            } else {
                rv.setViewVisibility(BARS[i], View.GONE)
            }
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
        if (state.showFooter) {
            rv.setViewVisibility(R.id.w_foot, View.VISIBLE)
            rv.setTextViewText(R.id.w_foot_l, state.footerLeft)
            rv.setTextViewText(R.id.w_foot_r, state.footerRight)
            rv.setTextViewTextSize(R.id.w_foot_l, TypedValue.COMPLEX_UNIT_SP, 10f * s)
            rv.setTextViewTextSize(R.id.w_foot_r, TypedValue.COMPLEX_UNIT_SP, 10f * s)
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

    /** 组件底色：深色比页面底亮一档；透明度由用户在编辑器里调 */
    private fun widgetBg(alpha: Int, dark: Boolean): Int {
        val a = Math.round(alpha.coerceIn(0, 100) * 255f / 100f)
        return if (dark) Color.argb(a, 0x17, 0x1B, 0x20) else Color.argb(a, 0xFF, 0xFF, 0xFF)
    }

    private fun dp(v: Int): Int =
        Math.round(v * appContext.resources.displayMetrics.density)

    private companion object {
        val ROWS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
        val DOTS = intArrayOf(R.id.w_dot1, R.id.w_dot2, R.id.w_dot3, R.id.w_dot4, R.id.w_dot5, R.id.w_dot6)
        val STARTS = intArrayOf(R.id.w_start1, R.id.w_start2, R.id.w_start3, R.id.w_start4, R.id.w_start5, R.id.w_start6)
        val ENDS = intArrayOf(R.id.w_end1, R.id.w_end2, R.id.w_end3, R.id.w_end4, R.id.w_end5, R.id.w_end6)
        val TITLES = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5, R.id.w_title6)
        val SUBS = intArrayOf(R.id.w_sub1, R.id.w_sub2, R.id.w_sub3, R.id.w_sub4, R.id.w_sub5, R.id.w_sub6)
        val BARS = intArrayOf(R.id.w_bar1, R.id.w_bar2, R.id.w_bar3, R.id.w_bar4, R.id.w_bar5, R.id.w_bar6)
    }
}
