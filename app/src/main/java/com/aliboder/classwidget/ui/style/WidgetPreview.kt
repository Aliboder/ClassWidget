package com.aliboder.classwidget.ui.style

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.ui.common.dp
import com.aliboder.classwidget.widget2.WidgetController
import com.aliboder.classwidget.widget2.spec.WidgetTokens

/** 预览总是按桌面尺寸排版，只在绘制时缩小到固定可视区。 */
internal class WidgetPreview(
    private val stage: FrameLayout,
    private val caption: TextView,
    private val store: StyleStore,
    private val timetable: Timetable
) {
    private val context = stage.context
    private val controller = WidgetController(context)
    private var child: View? = null
    private var style = Style()
    private var sample = false
    private var pending = false
    private val frame = Runnable {
        pending = false
        render()
    }
    private val tick = Runnable { update(style, sample) }

    val width get() = store.lastW().takeIf { it > 0 } ?: WidgetTokens.DEFAULT_WIDTH_DP
    val height get() = store.lastH().takeIf { it > 0 } ?: WidgetTokens.DEFAULT_HEIGHT_DP

    init {
        stage.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fit() }
    }

    fun update(draft: Style, useSample: Boolean) {
        style = draft
        sample = useSample
        if (!pending) {
            pending = true
            stage.postOnAnimation(frame)
        }
    }

    fun pause() {
        stage.removeCallbacks(frame)
        stage.removeCallbacks(tick)
        pending = false
    }

    private fun render() {
        val clock = System.currentTimeMillis()
        // 示例始终在上课中，夜间和无课日也能看清具体调整。
        val now = if (sample) Dates.startOfDay(clock) + 9 * 3_600_000L + 15 * 60_000L else clock
        val data = if (sample) PreviewSamples.timetable(now) else timetable
        val state = controller.previewState(data, style, width, height, now, WidgetController.textScaleOf(context))
        val w = state.metrics.widthDp
        val h = state.metrics.heightDp
        val rv = controller.renderPreview(state, style, controller.palette(style))
        val params = FrameLayout.LayoutParams(context.dp(w), context.dp(h), Gravity.CENTER)
        val previous = child
        if (previous == null) {
            child = rv.apply(context, stage).also { stage.addView(it, params) }
        } else {
            // 同一个 widget_schedule 布局，拖动滑块时复用现有控件树。
            rv.reapply(context, previous)
            if (previous.layoutParams.width != params.width || previous.layoutParams.height != params.height) {
                previous.layoutParams = params
            }
        }
        fit()
        val kind = when {
            sample -> "示例"
            style.sizeOverrideW > 0 || style.sizeOverrideH > 0 -> "校准"
            store.lastW() > 0 && store.lastH() > 0 -> "桌面"
            else -> "模拟"
        }
        val count = if (stage.width < context.dp(315)) "" else "  ·  " + state.rows.size + " 张课卡"
        caption.text = "$kind $w × $h dp$count"
        stage.removeCallbacks(tick)
        if (!sample) stage.postDelayed(tick, 60_050L - clock % 60_000L)
    }

    private fun fit() {
        val v = child ?: return
        if (stage.width == 0 || stage.height == 0) return
        val scale = minOf(1f, (stage.width - context.dp(20)).toFloat() / v.layoutParams.width,
            (stage.height - context.dp(18)).toFloat() / v.layoutParams.height).coerceAtLeast(.01f)
        v.scaleX = scale
        v.scaleY = scale
    }
}
