package com.aliboder.classwidget.widget2

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.widget2.model.WidgetBuilder
import com.aliboder.classwidget.widget2.model.WidgetState
import com.aliboder.classwidget.widget2.render.WidgetRenderer
import com.aliboder.classwidget.widget2.spec.FontPercents
import com.aliboder.classwidget.widget2.spec.SizeOverrides
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens

/**
 * 编排层：桌面 options → 选日期段 → metrics → state → render → updateAppWidget。
 *
 * 它只做「取数 / 拼装 / 下发」，不含任何布局判断：
 *   · 尺寸口径在 [WidgetMetrics]；
 *   · 显示哪一天、显示什么在 [WidgetBuilder]；
 *   · 怎么画在 [WidgetRenderer]。
 * 预览页（StyleEditorActivity）也走同一套方法，保证「所见即桌面所得」。
 */
class WidgetController(context: Context) {

    private val app = context.applicationContext
    private val timetableStore = TimetableStore(app)
    private val styleStore = StyleStore(app)
    private val renderer = WidgetRenderer(app)

    /** 重画一组实例：一个实例一份 metrics（高度不同 → 张数不同）。 */
    fun update(manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val timetable = timetableStore.load()
        val style = styleStore.load()
        val colors = palette(style)
        val semester = Semester(timetable.semesterStart, timetable.weeks)
        val now = System.currentTimeMillis()
        val textScale = textScaleOf(app)
        val day = WidgetBuilder.pickDay(timetable.sessions, now, style.upcoming)
        val showNow = day.isToday && day.cards.isNotEmpty()

        for (id in ids) {
            val requested = requestedSize(manager.getAppWidgetOptions(id))
            val metrics = metricsFor(requested.widthDp, requested.heightDp, style, textScale, showNow)
            styleStore.recordSize(metrics.widthDp, metrics.heightDp)
            val state = WidgetBuilder.build(timetable.sessions, now, metrics, style, semester, day)
            manager.updateAppWidget(id, renderer.render(state, style, colors))
            Log.d(
                TAG,
                "id=" + id + " size=" + metrics.widthDp + "x" + metrics.heightDp +
                    " rows=" + metrics.rows + " cardH=" + metrics.cardHeightDp +
                    " s=" + metrics.scale + " now=" + showNow
            )
        }
    }

    /** 预览：与桌面同一条 metrics → state → render 链路。 */
    fun previewState(
        timetable: Timetable,
        style: Style,
        widthDp: Int,
        heightDp: Int,
        now: Long,
        textScale: Float
    ): WidgetState {
        val day = WidgetBuilder.pickDay(timetable.sessions, now, style.upcoming)
        val metrics = metricsFor(widthDp, heightDp, style, textScale, day.isToday && day.cards.isNotEmpty())
        return WidgetBuilder.build(
            timetable.sessions,
            now,
            metrics,
            style,
            Semester(timetable.semesterStart, timetable.weeks),
            day
        )
    }

    /** 组件调色板：显式深浅色，不依赖 values-night。 */
    fun palette(style: Style): WidgetPalette =
        WidgetPalette.of(ThemeMode.isDark(app, style.themeMode), style.accentIndex)

    fun render(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews =
        renderer.render(state, style, palette)

    private fun metricsFor(
        widthDp: Int,
        heightDp: Int,
        style: Style,
        textScale: Float,
        showNow: Boolean
    ): WidgetMetrics.Metrics {
        // 卡高不能只按比例算：字体的实际行高因机而异，120% 字号下「课名 + 地点」两行可能
        // 比设计卡高还高，下沿就会被裁。这里用 Paint 量一遍真实行高，取大者。
        val effWidth = if (style.sizeOverrideW > 0) style.sizeOverrideW else widthDp
        val safeWidth = if (effWidth > 0) effWidth else WidgetTokens.DEFAULT_WIDTH_DP
        val scale = (safeWidth.toFloat() / WidgetTokens.BASE_WIDTH_DP)
            .coerceIn(WidgetTokens.MIN_SCALE, WidgetTokens.MAX_SCALE)
        return WidgetMetrics.compute(
            widthDp = widthDp,
            heightDp = heightDp,
            tokens = WidgetTokens,
            textScale = textScale,
            overrides = SizeOverrides(
                widthDp = style.sizeOverrideW,
                heightDp = style.sizeOverrideH,
                fonts = fontPercents(style),
                cardHeightDp = measuredCardHeight(scale, textScale, style)
            ),
            showNow = showNow
        )
    }

    /**
     * 实测卡高：上下内距 + 课名行 + 行距 + 地点/教师行，与时间列取高者。
     *
     * ⚠️ 返回值就是卡片的**实际高度**（布局里卡片是 wrap_content，没有 minHeight）。
     *    以前这里还跟设计卡高 CARD_H 取大者，卡片改成「跟着内容长」以后那个下限就变成了
     *    **高估**——行数预算按 56dp 算，实际卡片只有 45dp，结果组件底部空出一大截（7.30 手机上的问题）。
     */
    private fun measuredCardHeight(scale: Float, textScale: Float, style: Style): Float {
        val dm = app.resources.displayMetrics
        // 用默认字体量：与布局里没写 fontFamily 的 TextView 一致
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun lineHeightDp(sp: Float): Float {
            paint.textSize = sp * dm.scaledDensity
            val fm = paint.fontMetrics
            return (fm.descent - fm.ascent) / dm.density
        }
        val fp = fontPercents(style)
        fun factor(percent: Int): Float =
            percent.coerceIn(WidgetTokens.MIN_FONT_PERCENT, WidgetTokens.MAX_FONT_PERCENT).toFloat() /
                WidgetTokens.FONT_PERCENT_BASE
        // 内容列：课名行（与标签取高者）+ 行距 + 地点行
        // 标签是 wrap_content + 2dp 上下内距（不再固定 19dp；与渲染器里的 PILL_PAD_V 一致）
        val tagPad = WidgetTokens.PILL_PAD_V * 2f * scale * textScale
        val titleLine = lineHeightDp(WidgetTokens.CARD_TITLE * scale * factor(fp.course))
        val tagBox = lineHeightDp(WidgetTokens.TAG_TEXT * scale * factor(fp.tag)) + tagPad
        val metaLine = maxOf(
            lineHeightDp(WidgetTokens.CARD_META * scale * factor(fp.place)),
            lineHeightDp(WidgetTokens.CARD_META * scale * factor(fp.teacher)),
            WidgetTokens.CARD_META_MIN_H * scale * textScale
        )
        val contentCol = maxOf(titleLine, tagBox) +
            WidgetTokens.CARD_CONTENT_GAP * scale * textScale + metaLine
        // 时间列：两个胶囊（文字撑高 + 2dp 上下内距）+ 虚线
        val pillLine = lineHeightDp(WidgetTokens.PILL_TEXT * scale * factor(fp.time)) + tagPad
        // 时间列 = 上内缩 + 胶囊 + 连接线 + 胶囊 + 下内缩（内缩保证胶囊不贴卡边）
        val timeCol = pillLine * 2f +
            (WidgetTokens.DASH_H + WidgetTokens.DASH_MARGIN * 2f) * scale * textScale +
            WidgetTokens.TCOL_INSET * 2f * scale * textScale
        val inner = maxOf(contentCol, timeCol)
        return WidgetTokens.CARD_PAD_V * scale * textScale * 2f + inner + 0.5f
    }

    /** 统一模式：五项都取 fontPercent；精细模式：各自独立。 */
    private fun fontPercents(style: Style): FontPercents =
        if (style.fontFine) {
            FontPercents(style.fontCourse, style.fontTime, style.fontPlace, style.fontTeacher, style.fontTag)
        } else {
            FontPercents(style.fontPercent, style.fontPercent, style.fontPercent,
                style.fontPercent, style.fontPercent)
        }

    /**
     * 桌面 options → 渲染基准尺寸（手动校准由 [WidgetMetrics] 统一应用）。
     * 宽度取 min/max 的较大值（MIN 常被桌面少报）；高度优先 MAX（MIN 是「所有朝向下最小」）。
     */
    private fun requestedSize(opts: Bundle?): RequestedSize {
        val minW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val maxW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
        val minH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val maxH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0

        val width = when {
            maxW > 0 && minW > 0 -> Math.max(minW, maxW)
            minW > 0 -> minW
            maxW > 0 -> maxW
            else -> WidgetTokens.DEFAULT_WIDTH_DP
        }
        val height = when {
            maxH > 0 && maxH >= minH -> maxH
            minH > 0 -> minH
            else -> WidgetTokens.DEFAULT_HEIGHT_DP
        }
        return RequestedSize(width, height)
    }

    private data class RequestedSize(val widthDp: Int, val heightDp: Int)

    companion object {
        private const val TAG = "CWBIND"

        /** 系统字体缩放（scaledDensity / density）：文字与盒子同口径缩放的关键。 */
        fun textScaleOf(context: Context): Float {
            val metrics = context.resources.displayMetrics
            return if (metrics.density > 0f) metrics.scaledDensity / metrics.density else 1f
        }
    }
}
