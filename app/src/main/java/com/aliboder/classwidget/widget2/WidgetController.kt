package com.aliboder.classwidget.widget2

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.SizeF
import android.util.Log
import android.widget.RemoteViews
import kotlin.math.abs
import kotlin.math.roundToInt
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
            val options = manager.getAppWidgetOptions(id)
            val current = requestedSize(options)
            val sizes = hostSizes(options)
            // 同一个桌面可能同时给出竖屏、横屏等多组尺寸。每组独立排版，由启动器选用。
            val variants = if (style.sizeOverrideW > 0 || style.sizeOverrideH > 0) emptyList() else sizes
            fun layout(width: Int, height: Int): RemoteViews {
                val m = metricsFor(width, height, style, textScale, showNow)
                val state = WidgetBuilder.build(timetable.sessions, now, m, style, semester, day)
                return renderer.render(state, style, colors, variants = variants.size.coerceAtLeast(1))
            }

            val closest = sizes.minByOrNull { abs(it.width - current.widthDp) + abs(it.height - current.heightDp) }
            val width = closest?.width?.roundToInt() ?: current.widthDp
            val height = closest?.height?.roundToInt() ?: current.heightDp
            val views = if (variants.size > 1) {
                RemoteViews(variants.associateWith { layout(it.width.roundToInt(), it.height.roundToInt()) })
            } else layout(width, height)
            manager.updateAppWidget(id, views)
            styleStore.recordSize(width, height)
            Log.d(TAG, "id=$id size=${width}x$height variants=$variants")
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

    fun renderPreview(state: WidgetState, style: Style, palette: WidgetPalette): RemoteViews =
        renderer.render(state, style, palette, preview = true)

    private fun metricsFor(
        widthDp: Int,
        heightDp: Int,
        style: Style,
        textScale: Float,
        showNow: Boolean
    ): WidgetMetrics.Metrics {
        return WidgetMetrics.compute(
            widthDp = widthDp,
            heightDp = heightDp,
            tokens = WidgetTokens,
            textScale = textScale,
            overrides = SizeOverrides(
                widthDp = style.sizeOverrideW,
                heightDp = style.sizeOverrideH,
                fonts = fontPercents(style)
            ),
            showNow = showNow
        )
    }

    /** 统一模式：五项都取 fontPercent；精细模式：各自独立。 */
    private fun fontPercents(style: Style): FontPercents =
        if (style.fontFine) {
            FontPercents(style.fontCourse, style.fontTime, style.fontPlace, style.fontTeacher, style.fontTag)
        } else {
            FontPercents(style.fontPercent, style.fontPercent, style.fontPercent,
                style.fontPercent, style.fontPercent)
        }

    @Suppress("DEPRECATION")
    private fun hostSizes(opts: Bundle): List<SizeF> =
        opts.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            .orEmpty().filter { it.width >= 1f && it.height >= 1f }.distinct().take(16)

    /** 旧启动器只给范围，竖屏取窄而高的组合，横屏取宽而矮的组合。 */
    private fun requestedSize(opts: Bundle): RequestedSize {
        val landscape = app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        fun extent(min: Int, max: Int, useMax: Boolean, fallback: Int): Int = when {
            min <= 0 && max <= 0 -> fallback
            min <= 0 || max <= 0 || useMax -> maxOf(min, max)
            else -> minOf(min, max)
        }
        return RequestedSize(
            extent(minW, maxW, landscape, WidgetTokens.DEFAULT_WIDTH_DP),
            extent(minH, maxH, !landscape, WidgetTokens.DEFAULT_HEIGHT_DP)
        )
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
