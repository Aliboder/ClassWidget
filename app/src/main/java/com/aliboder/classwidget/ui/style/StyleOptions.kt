package com.aliboder.classwidget.ui.style

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.aliboder.classwidget.R
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.ui.common.dp
import com.aliboder.classwidget.ui.common.glass
import com.aliboder.classwidget.ui.common.pill
import com.aliboder.classwidget.widget2.spec.WidgetTokens

/** 每次只创建选中分组的控件。连续拖动时保留当前控件与焦点，只重绘预览。 */
internal class StyleOptions(
    private val panel: LinearLayout,
    private val p: WidgetPalette,
    private val draft: () -> StyleDraft,
    private val change: (StyleDraft, Boolean) -> Unit
) {
    private val ctx = panel.context
    private val style get() = draft().style
    private val accentNames = listOf("薄荷", "森林", "湖水", "青空", "靛青", "紫罗兰", "玫瑰", "琥珀")

    init { panel.removeAllViews() }

    fun tabs(bar: LinearLayout, selected: Int, pick: (Int) -> Unit) {
        bar.removeAllViews()
        bar.glass(p, 24)
        segments(bar, listOf("外观", "内容", "字号", "尺寸"), selected, pick)
    }

    fun appearance() {
        val theme = card()
        theme.addView(text("显示模式", bold = true))
        choice(theme, ctx.resources.getStringArray(R.array.se_modes).toList(), style.themeMode) {
            change(draft().withThemeMode(it), true)
        }
        divider(theme)
        val colors = row()
        colors.addView(text("主题色", bold = true), weighted())
        colors.addView(text(accentNames[style.accentIndex], 13, p.onPrimaryContainer, true))
        theme.addView(colors)
        val swatches = row()
        accentNames.forEachIndexed { i, name ->
            val selected = i == style.accentIndex
            val ink = WidgetPalette.of(p.dark, i).primary
            val holder = row().apply {
                gravity = Gravity.CENTER
                contentDescription = name
                isSelected = selected
                minimumHeight = ctx.dp(48)
                action { change(draft().withAccent(i), true) }
            }
            val mark = text(if (selected) "✓" else "", 15, Accent.pickOn(ink), true).apply {
                gravity = Gravity.CENTER
                background = ctx.pill(ink)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val diameter = ctx.dp(if (ctx.resources.configuration.screenWidthDp < 365) 25 else 30)
            holder.addView(mark, diameter, diameter)
            swatches.addView(holder, weighted())
        }
        theme.addView(swatches)
        val panel = card()
        slider(panel, "背景不透明度", style.alpha, 50, 100) { draft().withAlpha(it) }
    }

    fun content() {
        val list = card()
        toggle(list, "接续未来课程", "今天的安排排不满时，继续显示后几天的课。", style.upcoming) {
            draft().withUpcoming(it)
        }
        divider(list)
        toggle(list, "显示标签", "在课名旁标注进行状态和课程、考试或日程。", style.showKind) {
            draft().withShowKind(it)
        }
    }

    fun fonts() {
        val mode = card()
        mode.addView(text("调节方式", bold = true))
        choice(mode, listOf("统一字号", "分别调节"), if (style.fontFine) 1 else 0) {
            change(draft().withFontFine(it == 1), true)
        }
        val sizes = card()
        if (!style.fontFine) {
            slider(sizes, "全部文字", style.fontPercent) { draft().withFontUnified(it) }
            return
        }
        slider(sizes, "课程名称", style.fontCourse) { draft().withFontCourse(it) }
        slider(sizes, "上课时间", style.fontTime) { draft().withFontTime(it) }
        slider(sizes, "地点", style.fontPlace) { draft().withFontPlace(it) }
        slider(sizes, "教师", style.fontTeacher) { draft().withFontTeacher(it) }
        slider(sizes, "标签", style.fontTag) { draft().withFontTag(it) }
    }

    fun dimensions(w: Int, h: Int, measured: String, calibrate: () -> Unit) {
        val group = card()
        val manual = style.sizeOverrideW > 0 || style.sizeOverrideH > 0
        group.addView(text(if (manual) "手动校准" else "自动适配桌面", bold = true))
        val width = style.sizeOverrideW.takeIf { it > 0 } ?: w
        val height = style.sizeOverrideH.takeIf { it > 0 } ?: h
        group.addView(text("$width × $height dp", 24, p.onPrimaryContainer, true), spaced(8))
        val hint = when {
            manual -> "保存后所有组件都会使用这个尺寸。"
            measured.isBlank() -> "当前为模拟尺寸。在桌面添加并拉伸组件后，会自动读取实际尺寸。"
            else -> "当前使用桌面上报的尺寸。如果预览与桌面不一致，可以手动校准。"
        }
        group.addView(text(hint, 14, p.textVariant), spaced(8))
        val buttons = row()
        fun button(title: String, tap: () -> Unit) = text(title, 14, p.onPrimaryContainer, true).apply {
            gravity = Gravity.CENTER
            background = ctx.pill(Accent.alpha(p.primary, .13f))
            minimumHeight = ctx.dp(44)
            action(tap)
        }
        buttons.addView(button(if (manual) "修改尺寸" else "手动校准", calibrate), weighted())
        if (manual) {
            buttons.addView(button("恢复自动") { change(draft().withSize(0, 0), true) },
                weighted().apply { marginStart = ctx.dp(10) })
        }
        group.addView(buttons, spaced(16))
    }

    private fun choice(parent: LinearLayout, labels: List<String>, index: Int, pick: (Int) -> Unit) {
        val bar = row().apply {
            setPadding(ctx.dp(3), ctx.dp(3), ctx.dp(3), ctx.dp(3))
            background = ctx.pill(Accent.alpha(p.textVariant, .08f))
        }
        segments(bar, labels, index, pick)
        parent.addView(bar, spaced(10))
    }

    private fun segments(bar: LinearLayout, labels: List<String>, index: Int, pick: (Int) -> Unit) {
        labels.forEachIndexed { i, label ->
            val on = index == i
            val option = text(label, 14, if (on) p.onPrimaryContainer else p.textVariant, on).apply {
                gravity = Gravity.CENTER
                minimumHeight = ctx.dp(38)
                maxLines = 1
                setPadding(ctx.dp(4), 0, ctx.dp(4), 0)
                setAutoSizeTextTypeUniformWithConfiguration(ctx.dp(9), textSize.toInt().coerceAtLeast(ctx.dp(10)),
                    1, android.util.TypedValue.COMPLEX_UNIT_PX)
                isSelected = on
                if (on) background = ctx.pill(Accent.alpha(p.primary, .13f), p.primary)
                action { if (!on) pick(i) }
            }
            bar.addView(option, weighted())
        }
    }

    private fun slider(
        parent: LinearLayout, label: String, initial: Int,
        low: Int = WidgetTokens.MIN_FONT_PERCENT, high: Int = WidgetTokens.MAX_FONT_PERCENT,
        update: (Int) -> StyleDraft
    ) {
        val header = row()
        val value = text("", 14, p.onPrimaryContainer, true)
        header.addView(text(label, bold = true), weighted())
        header.addView(value)
        parent.addView(header, spaced(if (parent.childCount == 0) 0 else 6))
        val bar = SeekBar(ctx).apply {
            contentDescription = label
            min = low
            max = high
            progress = initial
            value.text = "$progress%"
            progressTintList = ColorStateList.valueOf(p.primary)
            progressBackgroundTintList = ColorStateList.valueOf(Accent.alpha(p.textVariant, .2f))
            thumbTintList = progressTintList
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, v: Int, fromUser: Boolean) {
                    value.text = "$v%"
                    if (fromUser) change(update(v), false)
                }
                override fun onStartTrackingTouch(sb: SeekBar) = Unit
                override fun onStopTrackingTouch(sb: SeekBar) = Unit
            })
        }
        parent.addView(bar, -1, ctx.dp(44))
    }

    private fun toggle(
        parent: LinearLayout, name: String, hint: String, checked: Boolean, update: (Boolean) -> StyleDraft
    ) {
        val toggle = Switch(ctx).apply {
            contentDescription = name
            isChecked = checked
            minimumHeight = ctx.dp(48)
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(p.primary, if (p.dark) p.textVariant else Color.WHITE))
            trackTintList = ColorStateList(states,
                intArrayOf(Accent.alpha(p.primary, .38f), Accent.alpha(p.textVariant, .36f)))
            setOnCheckedChangeListener { _, on -> change(update(on), false) }
        }
        val line = row()
        val copy = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(name, bold = true))
            addView(text(hint, 13, p.textVariant), spaced(5))
        }
        line.addView(copy, weighted().apply { marginEnd = ctx.dp(15) })
        line.addView(toggle)
        line.setOnClickListener { toggle.toggle() }
        parent.addView(line)
    }

    private fun View.action(tap: () -> Unit) {
        isFocusable = true
        foreground = RippleDrawable(ColorStateList.valueOf(Accent.alpha(p.primary, .14f)), null, ctx.pill(Color.WHITE))
        setOnClickListener { tap() }
    }

    private fun card() = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        glass(p)
        val pad = ctx.dp(16)
        setPadding(pad, pad, pad, pad)
        panel.addView(this, spaced(if (panel.childCount == 0) 0 else 12))
    }

    private fun divider(parent: LinearLayout) {
        val rule = View(ctx).apply { setBackgroundColor(Accent.alpha(p.textVariant, .16f)) }
        parent.addView(rule, LinearLayout.LayoutParams(-1, ctx.dp(1)).apply {
            topMargin = ctx.dp(10)
            bottomMargin = ctx.dp(14)
        })
    }

    private fun row() = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun weighted() = LinearLayout.LayoutParams(0, -2, 1f)
    private fun spaced(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(top) }

    private fun text(label: String, size: Int = 15, color: Int = p.text, bold: Boolean = false) =
        TextView(ctx).apply {
            text = label
            textSize = size.toFloat()
            includeFontPadding = false
            fontFeatureSettings = "tnum"
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
}
