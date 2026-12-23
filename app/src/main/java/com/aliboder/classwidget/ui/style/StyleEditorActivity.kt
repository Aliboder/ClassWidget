package com.aliboder.classwidget.ui.style

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.aliboder.classwidget.R
import com.aliboder.classwidget.ScheduleWidgetProvider
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.ui.common.AppDialog
import com.aliboder.classwidget.ui.common.compactHeader
import com.aliboder.classwidget.ui.common.dp
import com.aliboder.classwidget.ui.common.pill
import com.aliboder.classwidget.ui.common.styleScreen

/** 预览与操作栏常驻，只有选项区滚动。所有编辑（含校准）只修改草稿。 */
class StyleEditorActivity : Activity() {
    private lateinit var store: StyleStore
    private lateinit var original: Style
    private lateinit var draft: StyleDraft
    private lateinit var preview: WidgetPreview
    private lateinit var stage: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var source: TextView
    private lateinit var palette: WidgetPalette
    private var page = 0
    private var sample = false
    private var hasData = false

    override fun attachBaseContext(base: Context) = super.attachBaseContext(ThemeMode.wrap(base))

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_style_editor)
        store = StyleStore(this)
        original = store.load()
        draft = StyleDraft(savedInstanceState?.getSerializable("style") as? Style ?: original)
        page = savedInstanceState?.getInt("page") ?: 0
        val timetable = TimetableStore(this).load()
        hasData = timetable.sessions.isNotEmpty()
        sample = !hasData || savedInstanceState?.getBoolean("sample") == true
        stage = findViewById(R.id.se_stage)
        scroll = findViewById(R.id.se_scroll)
        source = findViewById(R.id.se_source)
        preview = WidgetPreview(stage, findViewById(R.id.se_dimensions), store, timetable)
        arrangePanels()
        findViewById<View>(R.id.se_back).setOnClickListener { leave() }
        findViewById<TextView>(R.id.se_pin).apply {
            if (compactHeader) text = "添加组件"
            setOnClickListener { pinWidgetToHome() }
        }
        findViewById<View>(R.id.se_save).setOnClickListener { save() }
        findViewById<View>(R.id.se_reset).setOnClickListener {
            AppDialog.choose(this, "恢复默认样式？", "将重置所有选项，包括尺寸校准。保存后才会应用到桌面。",
                "恢复默认", Runnable { change(StyleDraft(Style())) }, "取消", Runnable { }, palette)
        }
        if (hasData) source.setOnClickListener {
            sample = !sample
            updatePreview()
        } else {
            source.isClickable = false
            source.isFocusable = false
        }
        render()
    }

    private fun arrangePanels() {
        val body = findViewById<LinearLayout>(R.id.se_body)
        val left = findViewById<View>(R.id.se_preview)
        val right = findViewById<View>(R.id.se_controls)
        val config = resources.configuration
        if (config.screenWidthDp >= 480 && config.screenWidthDp > config.screenHeightDp) {
            body.orientation = LinearLayout.HORIZONTAL
            left.layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            right.layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            stage.layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        } else {
            // 给系统大字、分屏和手势导航留出至少一行可操作的设置。
            body.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
                val height = bottom - top
                val target = minOf(dp(248), (height * .36f).toInt(), height - dp(210)).coerceAtLeast(dp(64))
                if (stage.layoutParams.height != target) {
                    stage.layoutParams = LinearLayout.LayoutParams(-1, target)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePreview()
    }

    override fun onPause() {
        preview.pause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putSerializable("style", draft.style)
        outState.putInt("page", page)
        outState.putBoolean("sample", sample)
        super.onSaveInstanceState(outState)
    }

    private fun change(next: StyleDraft, rebuild: Boolean = true) {
        draft = next
        if (rebuild) render()
        updatePreview()
    }

    private fun updatePreview() {
        source.text = when {
            !hasData -> "示例课表"
            sample -> if (compactHeader) "我的课表" else "切回我的课表"
            compactHeader -> "看示例"
            else -> "切换示例课表"
        }
        preview.update(draft.style, sample)
    }

    private fun render() {
        val style = draft.style
        val p = WidgetPalette.of(ThemeMode.isDark(this, style.themeMode), style.accentIndex)
        palette = p
        styleScreen(findViewById(R.id.se_root), p)
        findViewById<ImageView>(R.id.se_back).setColorFilter(p.text)
        findViewById<TextView>(R.id.se_title).setTextColor(p.text)
        findViewById<TextView>(R.id.se_pin).apply {
            background = pill(Accent.alpha(p.primary, .12f))
            setTextColor(p.onPrimaryContainer)
        }
        stage.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(
            Accent.mixOn(p.page.first(), p.primary, .35f),
            Accent.mixOn(p.page.last(), p.primary, .10f),
            Accent.mixOn(p.page.first(), p.primary, .25f)
        )).apply { cornerRadius = dp(26).toFloat() }
        findViewById<TextView>(R.id.se_dimensions).setTextColor(p.textVariant)
        source.setTextColor(if (hasData) p.onPrimaryContainer else p.textVariant)
        findViewById<View>(R.id.se_footer).setBackgroundColor(if (p.dark) p.page.first() else -1)
        findViewById<TextView>(R.id.se_reset).setTextColor(p.textVariant)
        findViewById<TextView>(R.id.se_save).apply {
            background = pill(p.primary)
            setTextColor(Accent.pickOn(p.primary))
        }

        val options = StyleOptions(findViewById(R.id.se_options), p, { draft }, ::change)
        options.tabs(findViewById(R.id.se_tabs), page) {
            page = it
            scroll.scrollTo(0, 0)
            render()
        }
        when (page) {
            0 -> options.appearance()
            1 -> options.content()
            2 -> options.fonts()
            else -> options.dimensions(preview.width, preview.height, store.lastSizeText(), ::calibrate)
        }
    }

    private fun calibrate() {
        val width = draft.style.sizeOverrideW.takeIf { it > 0 } ?: preview.width
        val height = draft.style.sizeOverrideH.takeIf { it > 0 } ?: preview.height
        AppDialog.promptNumber(this, "组件实际宽度（dp）", width.toString(), palette) { w ->
            AppDialog.promptNumber(this, "组件实际高度（dp）", height.toString(), palette) { h ->
                change(draft.withSize(w, h))
            }
        }
    }

    private fun save() {
        val modeChanged = original.themeMode != draft.style.themeMode
        store.save(draft.style)
        ThemeMode.setMode(this, draft.style.themeMode)
        ScheduleWidgetProvider.refreshAll(this)
        original = draft.style
        Toast.makeText(this, "样式已保存", Toast.LENGTH_SHORT).show()
        if (modeChanged) recreate()
    }

    @Deprecated("拦截未保存的样式")
    override fun onBackPressed() = leave()

    private fun leave() {
        if (!draft.isDirty(original)) {
            finish()
            return
        }
        AppDialog.choose(
            this,
            "放弃未保存的修改？",
            "改动还没保存，返回将保留上次保存的样式。",
            "放弃",
            Runnable { finish() },
            "继续编辑",
            Runnable { }, palette
        )
    }

    private fun pinWidgetToHome() {
        val mgr = android.appwidget.AppWidgetManager.getInstance(this)
        if (!mgr.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, "当前桌面不支持一键添加，请手动长按桌面添加", Toast.LENGTH_SHORT).show()
            return
        }
        val provider = android.content.ComponentName(this, ScheduleWidgetProvider::class.java)
        mgr.requestPinAppWidget(provider, null, null)
        Toast.makeText(this, "已请求添加到桌面", Toast.LENGTH_SHORT).show()
    }
}
