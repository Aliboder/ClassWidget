package com.aliboder.classwidget.ui.style

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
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
import com.aliboder.classwidget.design.Theme
import com.aliboder.classwidget.ui.common.AppDialog
import com.aliboder.classwidget.widget.WidgetBinder
import com.aliboder.classwidget.widget.WidgetStateBuilder

/**
 * 样式编辑器：四分区 + 真实 RemoteViews 预览。
 * 改动只进草稿（[StyleDraft]），保存才落盘并刷新桌面组件。
 */
class StyleEditorActivity : Activity() {

    private lateinit var styleStore: StyleStore
    private lateinit var timetableStore: TimetableStore
    private lateinit var stage: FrameLayout

    private lateinit var originalStyle: Style
    private var originalThemeMode: Int = Theme.AUTO
    private lateinit var draft: StyleDraft
    private var timetable: Timetable = Timetable()

    private lateinit var sizeBar: LinearLayout
    private lateinit var modeBar: LinearLayout
    private lateinit var radiusBar: LinearLayout
    private lateinit var alphaBar: LinearLayout
    private lateinit var accentBar: LinearLayout
    private lateinit var switches: Map<ImageView, Boolean>

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Theme.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_style_editor)

        styleStore = StyleStore(this)
        timetableStore = TimetableStore(this)
        stage = findViewById(R.id.se_stage)

        originalStyle = styleStore.load()
        originalThemeMode = Theme.mode(this)
        draft = StyleDraft(originalStyle, originalThemeMode)
        timetable = timetableStore.load()

        sizeBar = findViewById(R.id.se_size)
        modeBar = findViewById(R.id.se_mode)
        radiusBar = findViewById(R.id.se_radius)
        alphaBar = findViewById(R.id.se_alpha)
        accentBar = findViewById(R.id.se_accents)

        switches = linkedMapOf(
            findViewById<ImageView>(R.id.se_place) to true,
            findViewById<ImageView>(R.id.se_teacher) to true,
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
        bindBar(radiusBar, resources.getStringArray(R.array.se_radii)) { update { d -> d.withRootStep(it) } }
        bindBar(sizeBar, resources.getStringArray(R.array.se_sizes)) { update { d -> d.withPreviewSize(it) } }
        bindBar(modeBar, resources.getStringArray(R.array.se_modes)) { update { d -> d.withThemeMode(it) } }
        bindBar(alphaBar, resources.getStringArray(R.array.se_alphas)) {
            update { d -> d.withAlpha(StyleDraft.ALPHAS[it]) }
        }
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
        val keys = listOf(R.id.se_place, R.id.se_teacher, R.id.se_upcoming, R.id.se_kind)
        keys.forEach { id ->
            findViewById<ImageView>(id).setOnClickListener { v ->
                val iv = v as ImageView
                when (id) {
                    R.id.se_place -> update { d -> d.withPlace(!d.style.place) }
                    R.id.se_teacher -> update { d -> d.withTeacher(!d.style.teacher) }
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

    private fun alphaIndex(): Int {
        val i = StyleDraft.ALPHAS.indexOf(draft.style.alpha)
        return if (i < 0) 2 else i
    }

    private fun renderAll() {
        paintBar(sizeBar, draft.previewSizeIndex)
        paintBar(modeBar, draft.themeMode)
        paintBar(radiusBar, draft.style.rootRadiusStep)
        paintBar(alphaBar, alphaIndex())
        paintAccents(draft.style.accentIndex)
        paintSwitch(findViewById(R.id.se_place), draft.style.place)
        paintSwitch(findViewById(R.id.se_teacher), draft.style.teacher)
        paintSwitch(findViewById(R.id.se_upcoming), draft.style.upcoming)
        paintSwitch(findViewById(R.id.se_kind), draft.style.showKind)
        renderPreview()
    }

    /** 预览：走组件同一条渲染链路（WidgetStateBuilder + WidgetBinder），所以所见即所得 */
    private fun renderPreview() {
        val now = System.currentTimeMillis()
        val data = if (timetable.sessions.isEmpty()) PreviewSamples.timetable(now) else timetable
        val semester = Semester(data.semesterStart, data.weeks)
        val heightDp = draft.previewHeightDp()
        val examColor = getColor(R.color.cw_danger)

        val state = WidgetStateBuilder.build(
            sessions = data.sessions,
            nowWall = now,
            nowElapsed = SystemClock.elapsedRealtime(),
            heightDp = heightDp,
            style = draft.style,
            semester = semester
        ) { seed -> if (seed == "__exam__") examColor else CoursePalette.colorOf(this, seed) }

        val rv = WidgetBinder(this, draft.themeMode).bind(state, draft.style)
        val host = FrameLayout(this)
        // ⚠️ 条目颜色来自布局里的 @color/*，必须用「草稿主题」的 context 去 inflate，
        //    否则草稿换成浅色而页面还是深色时，会出现浅底白字（预览与桌面不一致）。
        val inflateCtx = if (draft.themeMode == Theme.AUTO) this else Theme.wrap(this, draft.themeMode)
        val view = rv.apply(inflateCtx, host)

        val wPx = dp(PREVIEW_WIDTH_DP)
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
        (stage.layoutParams as? ViewGroup.MarginLayoutParams)?.let { }
    }

    /* ---------------- 动作 ---------------- */

    private fun reset() {
        draft = StyleDraft(Style(), Theme.AUTO)
        renderAll()
    }

    private fun save() {
        val modeBefore = Theme.mode(this)
        styleStore.save(draft.style)
        Theme.setMode(this, draft.themeMode)
        ScheduleWidgetProvider.refreshAll(this)
        originalStyle = draft.style
        originalThemeMode = draft.themeMode
        Toast.makeText(this, "已保存，桌面组件已刷新", Toast.LENGTH_SHORT).show()
        // 主题模式变了：重建页面让界面本身也跟着换
        if (draft.themeMode != modeBefore) recreate()
    }

    @Deprecated("Activity 的老 back 回调；只为了拦「有未保存改动」")
    override fun onBackPressed() {
        if (!draft.isDirty(originalStyle, originalThemeMode)) {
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

    private fun dp(v: Int): Int = Math.round(v * resources.displayMetrics.density)

    private companion object {
        /** 预览宽度按 4 列组件（约 340dp）算 */
        const val PREVIEW_WIDTH_DP = 340
    }
}
