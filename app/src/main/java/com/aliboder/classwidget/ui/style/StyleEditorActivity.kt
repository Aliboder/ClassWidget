package com.aliboder.classwidget.ui.style

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.aliboder.classwidget.R
import com.aliboder.classwidget.ScheduleWidgetProvider
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.CoursePalette
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.Colors
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.widget.WidgetSizing
import com.aliboder.classwidget.ui.common.AppDialog
import com.aliboder.classwidget.widget.WidgetBinder
import com.aliboder.classwidget.widget.WidgetStateBuilder

/**
 * 样式编辑器：四分区 + 真实 RemoteViews 预览。
 * 改动只进草稿（[StyleDraft]），保存才落盘并刷新桌面组件。
 */
class StyleEditorActivity : Activity() {

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.aliboder.classwidget.design.ThemeMode.wrap(base))
    }

    private lateinit var styleStore: StyleStore
    private lateinit var timetableStore: TimetableStore
    private lateinit var stage: FrameLayout

    private lateinit var originalStyle: Style
    private var originalThemeMode: Int = ThemeMode.AUTO
    private lateinit var draft: StyleDraft
    private var timetable: Timetable = Timetable()

    private lateinit var modeBar: LinearLayout
    private lateinit var accentBar: LinearLayout
    private lateinit var switches: Map<ImageView, Boolean>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_style_editor)

        styleStore = StyleStore(this)
        timetableStore = TimetableStore(this)
        stage = findViewById(R.id.se_stage)
        // 开发/验收用：长按预览区 → 直接把这枚组件钉到桌面（真实启动器渲染 RemoteViews）
        stage.setOnLongClickListener {
            AppDialog.menu(this, listOf("钉到桌面", "校准组件尺寸")) { idx ->
                if (idx == 0) pinWidgetToHome() else askCalibrate()
            }
            true
        }

        originalStyle = styleStore.load()
        originalThemeMode = originalStyle.themeMode
        draft = StyleDraft(originalStyle)
        timetable = timetableStore.load()

        modeBar = findViewById(R.id.se_mode)
        accentBar = findViewById(R.id.se_accents)

        switches = linkedMapOf(
            findViewById<ImageView>(R.id.se_upcoming) to true,
            findViewById<ImageView>(R.id.se_kind) to true
        )

        buildBars()
        buildAccents()
        bindSwitches()

        findViewById<View>(R.id.se_reset).setOnClickListener { reset() }
        findViewById<View>(R.id.se_save).setOnClickListener { save() }

        renderAll()
    }

    /* ---------------- 分区控件 ---------------- */

    private fun buildBars() {
        bindBar(modeBar, resources.getStringArray(R.array.se_modes)) { update { d -> d.withThemeMode(it) } }
    }

    private fun bindBar(bar: LinearLayout, labels: Array<String>, onPick: (Int) -> Unit) {
        bar.removeAllViews()
        labels.forEachIndexed { index, label ->
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                if (index != labels.lastIndex) {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(6)
                }
                setOnClickListener { onPick(index) }
            }
            bar.addView(tv)
        }
    }

    private fun paintBar(bar: LinearLayout, selected: Int) {
        for (i in 0 until bar.childCount) {
            val tv = bar.getChildAt(i) as TextView
            val on = i == selected
            tv.setBackgroundResource(if (on) R.drawable.seg_on_tl else R.drawable.pill_mute_tl)
            tv.setTextColor(getColor(if (on) R.color.cw_on_primary else R.color.cw_on_surface_variant))
            tv.setTypeface(null, if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun buildAccents() {
        accentBar.removeAllViews()
        for (i in Accent.PRESETS.indices) {
            val cell = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).also { it.marginEnd = dp(8) }
                setBackgroundResource(R.drawable.bg_icon_btn_tl)
            }
            val dot = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20)).also { it.gravity = Gravity.CENTER }
                setBackgroundResource(R.drawable.shape_dot)
                background.setTint(Accent.color(i))
            }
            cell.addView(dot)
            cell.setOnClickListener { update { d -> d.withAccent(i) } }
            accentBar.addView(cell)
        }
    }

    private fun paintAccents(selected: Int) {
        for (i in 0 until accentBar.childCount) {
            val cell = accentBar.getChildAt(i) as FrameLayout
            cell.setBackgroundResource(
                if (i == selected) R.drawable.cell_pair_on_tl else R.drawable.bg_icon_btn_tl
            )
        }
    }

    private fun bindSwitches() {
        val keys = listOf(R.id.se_upcoming, R.id.se_kind)
        keys.forEach { id ->
            findViewById<ImageView>(id).setOnClickListener { v ->
                val iv = v as ImageView
                when (id) {
                            R.id.se_upcoming -> update { d -> d.withUpcoming(!d.style.upcoming) }
                    else -> update { d -> d.withShowKind(!d.style.showKind) }
                }
            }
        }
    }

    private fun paintSwitch(iv: ImageView, on: Boolean) {
        iv.setBackgroundResource(if (on) R.drawable.tgl_on_tl else R.drawable.tgl_off_tl)
        iv.contentDescription = if (on) "已开启" else "已关闭"
    }

    /* ---------------- 状态 ---------------- */

    private fun update(block: (StyleDraft) -> StyleDraft) {
        draft = block(draft)
        renderAll()
    }


    private fun renderAll() {
        paintBar(modeBar, draft.style.themeMode)
        val alphaBarView = findViewById<android.widget.SeekBar>(R.id.se_alpha_bar)
        val alphaVal = findViewById<android.widget.TextView>(R.id.se_alpha_val)
        alphaBarView.progress = draft.style.alpha
        alphaVal.text = draft.style.alpha.toString() + "%"
        alphaBarView.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar, v: Int, fromUser: Boolean) {
                alphaVal.text = v.toString() + "%"
                if (fromUser) update { d -> d.withAlpha(v) }
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar) = Unit
            override fun onStopTrackingTouch(sb: android.widget.SeekBar) = Unit
        })
        paintAccents(draft.style.accentIndex)
        paintSwitch(findViewById(R.id.se_upcoming), draft.style.upcoming)
        paintSwitch(findViewById(R.id.se_kind), draft.style.showKind)
        renderPreview()
    }

    /** 预览：走组件同一条渲染链路（WidgetStateBuilder + WidgetBinder），所以所见即所得 */
    private fun renderPreview() {
        val now = System.currentTimeMillis()
        val data = if (timetable.sessions.isEmpty()) PreviewSamples.timetable(now) else timetable
        val semester = Semester(data.semesterStart, data.weeks)
        // 优先用桌面实测尺寸（同一份 RemoteViews 在真实尺寸下渲染，才和桌面对得上）
        val measuredW = styleStore.lastW()
        val measuredH = styleStore.lastH()
        // 优先级：手动校准 > 桌面实测 > 兜底（三者都走同一套渲染，改哪个都能立刻看到）
        val overrideW = draft.style.sizeOverrideW
        val overrideH = draft.style.sizeOverrideH
        val widthDp = when {
            overrideW > 0 -> overrideW
            measuredW > 0 -> measuredW
            else -> PREVIEW_WIDTH_DP
        }
        val heightDp = when {
            overrideH > 0 -> overrideH
            measuredH > 0 -> measuredH
            else -> 190
        }
        val examColor = getColor(R.color.cw_danger)

        val state = WidgetStateBuilder.build(
            sessions = data.sessions,
            nowWall = now,
            widthDp = widthDp,
            heightDp = heightDp,
            style = draft.style,
            semester = semester,
            dotColors = { seed -> Colors.resolve(this, seed, examColor) },
            // 预览也用系统字体缩放，才能提前暴露「字体放大后被裁」的问题
            textScale = resources.displayMetrics.scaledDensity / resources.displayMetrics.density
        )

        // 预览与桌面走同一条链路：调色板由草稿里的主题选择算出来
        val palette = WidgetPalette.of(ThemeMode.isDark(this, draft.style.themeMode), draft.style.accentIndex)
        val rv = WidgetBinder(this).bind(state, draft.style, palette)
        val host = FrameLayout(this)
        val view = rv.apply(this, host)

        val wPx = dp(widthDp)
        val hPx = dp(heightDp)
        stage.removeAllViews()

        val availW = (stage.width - stage.paddingLeft - stage.paddingRight).let {
            if (it > 0) it else resources.displayMetrics.widthPixels - dp(32 + 36)
        }
        val fit = Math.min(1f, availW / wPx.toFloat())
        val holder = FrameLayout(this)
        holder.layoutParams = FrameLayout.LayoutParams((wPx * fit).toInt(), (hPx * fit).toInt())
        holder.addView(view, FrameLayout.LayoutParams(wPx, hPx))
        view.pivotX = 0f
        view.pivotY = 0f
        view.scaleX = fit
        view.scaleY = fit
        stage.addView(holder)
        findViewById<TextView>(R.id.se_stage_hint).text =
            if (measuredH > 0) "预览按桌面实测尺寸 " + widthDp + " × " + heightDp + " dp 渲染 · 可放 " + state.rows.size + " 张"
            else "预览是模拟尺寸；桌面上的实际尺寸由你在桌面上拉伸决定"
        (stage.layoutParams as? ViewGroup.MarginLayoutParams)?.let { }
    }

    /* ---------------- 动作 ---------------- */

    private fun reset() {
        draft = StyleDraft(Style())
        renderAll()
    }

    private fun save() {
        val modeBefore = ThemeMode.mode(this)
        styleStore.save(draft.style)
        // App 与组件共用同一设置：写回后重建页面，App 立刻跟随
        ThemeMode.setMode(this, draft.style.themeMode)
        ScheduleWidgetProvider.refreshAll(this)
        originalStyle = draft.style
        originalThemeMode = draft.style.themeMode
        Toast.makeText(this, "已保存，桌面组件已刷新", Toast.LENGTH_SHORT).show()
        // 组件主题变了：重建页面让「预览 + 分段选中态」与新样式一致
        if (draft.style.themeMode != modeBefore) {
            recreate()
            return
        }
    }

    @Deprecated("Activity 的老 back 回调；只为了拦「有未保存改动」")
    override fun onBackPressed() {
        if (!draft.isDirty(originalStyle)) {
            super.onBackPressed()
            return
        }
        AppDialog.choose(
            this,
            "放弃未保存的修改？",
            "改动还没保存，返回会还原成进入时的样式。",
            "放弃",
            Runnable { finish() },
            "继续编辑",
            Runnable { }
        )
    }

    /** 手动校准：桌面少报尺寸时，用它把「实际占多少 dp」告诉渲染层 */
    private fun askCalibrate() {
        val curW = if (draft.style.sizeOverrideW > 0) draft.style.sizeOverrideW else styleStore.lastW()
        val curH = if (draft.style.sizeOverrideH > 0) draft.style.sizeOverrideH else styleStore.lastH()
        AppDialog.promptNumber(this, "组件实际宽度（dp）", curW.toString()) { w ->
            AppDialog.promptNumber(this, "组件实际高度（dp）", curH.toString()) { h ->
                draft = draft.withStyle(draft.style.copy(sizeOverrideW = w, sizeOverrideH = h))
                styleStore.save(draft.style)
                ScheduleWidgetProvider.refreshAll(this)
                Toast.makeText(this, "已校准为 " + w + " × " + h + " dp", Toast.LENGTH_SHORT).show()
                renderAll()
            }
        }
    }

    private fun pinWidgetToHome() {
        if (android.os.Build.VERSION.SDK_INT < 26) {
            Toast.makeText(this, "系统版本过低，请手动在桌面添加组件", Toast.LENGTH_SHORT).show()
            return
        }
        val mgr = android.appwidget.AppWidgetManager.getInstance(this)
        if (!mgr.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, "当前桌面不支持一键添加，请手动长按桌面添加", Toast.LENGTH_SHORT).show()
            return
        }
        val provider = android.content.ComponentName(this, ScheduleWidgetProvider::class.java)
        mgr.requestPinAppWidget(provider, null, null)
        Toast.makeText(this, "已请求添加到桌面", Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int = Math.round(v * resources.displayMetrics.density)

    private companion object {
        /** 预览宽度按 4 列组件（约 340dp）算 */
        const val PREVIEW_WIDTH_DP = 340
    }
}
