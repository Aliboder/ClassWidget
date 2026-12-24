package com.aliboder.classwidget.ui.timeline

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.ImageView
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.ui.common.compactHeader
import com.aliboder.classwidget.ui.common.glass
import com.aliboder.classwidget.ui.common.pill
import com.aliboder.classwidget.ui.common.styleScreen
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.aliboder.classwidget.ui.style.StyleEditorActivity
import com.aliboder.classwidget.R
import com.aliboder.classwidget.ScheduleWidgetProvider
import com.aliboder.classwidget.ClassWidgetApp
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.ics.IcsReader
import com.aliboder.classwidget.sync.PairClient
import com.aliboder.classwidget.ui.update.AppUpdates
import com.aliboder.classwidget.ui.common.AppDialog
import com.aliboder.classwidget.ui.pair.PairCodeDialog

/**
 * 首页：Hero + 按天分组的课程时间线。
 * 只做三件事：把状态交给适配器、处理导入入口、把改动同步到桌面组件。
 */
class TimelineActivity : Activity(), AppUpdates.Host {

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.aliboder.classwidget.design.ThemeMode.wrap(base))
    }

    private lateinit var store: TimetableStore
    private var timetable = Timetable()
    private var appliedAccent = -1
    private val tick = Runnable { render() }
    private lateinit var adapter: TimelineAdapter
    private lateinit var list: RecyclerView
    private lateinit var emptyBox: View
    private lateinit var emptyTitle: TextView
    private lateinit var emptySub: TextView
    private lateinit var emptyActions: View
    private lateinit var subtitle: TextView

    /** 「过去 N 天」是否展开（只影响 App 列表，与桌面组件无关） */
    private var showPast = false

    /** 本界面创建时用的主题模式；从编辑页返回发现变了就重建 */
    private var appliedMode = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_timeline)

        appliedMode = ThemeMode.mode(this)
        appliedAccent = StyleStore(this).load().accentIndex
        val palette = WidgetPalette.of(ThemeMode.isDark(this), appliedAccent)
        styleHome(palette)
        showPast = savedInstanceState?.getBoolean("showPast") ?: false
        store = TimetableStore(this)
        adapter = TimelineAdapter(palette) { togglePast() }

        list = findViewById(R.id.tl_list)
        subtitle = findViewById(R.id.tl_sub)
        emptyBox = findViewById(R.id.tl_empty)
        emptyTitle = findViewById(R.id.tl_empty_t)
        emptySub = findViewById(R.id.tl_empty_s)
        emptyActions = findViewById(R.id.tl_empty_pair)

        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        list.itemAnimator = null
        findViewById<View>(R.id.tl_btn_style).setOnClickListener { openStyleEditor() }
        findViewById<View>(R.id.tl_upgrade).setOnClickListener { checkUpdate() }
        findViewById<View>(R.id.tl_btn_more).setOnClickListener { openMenu() }
        emptyActions.setOnClickListener { openPair() }
        findViewById<View>(R.id.tl_empty_file).setOnClickListener { openPicker() }

        handleViewIntent(intent)
    }

    private fun styleHome(p: WidgetPalette) {
        styleScreen(findViewById(R.id.tl_root), p)
        findViewById<TextView>(R.id.tl_title).setTextColor(p.text)
        findViewById<TextView>(R.id.tl_sub).setTextColor(p.textVariant)
        findViewById<View>(R.id.tl_btn_style).glass(p, 22, Accent.alpha(p.primary, .22f))
        findViewById<ImageView>(R.id.tl_tune).setColorFilter(p.onPrimaryContainer)
        findViewById<TextView>(R.id.tl_style_label).setTextColor(p.onPrimaryContainer)
        findViewById<TextView>(R.id.tl_upgrade).apply {
            background = pill(p.primary)
            setTextColor(Accent.pickOn(p.primary))
        }
        findViewById<ImageView>(R.id.tl_btn_more).apply {
            glass(p, 22)
            setColorFilter(p.text)
        }
        findViewById<View>(R.id.tl_welcome).glass(p, 24)
        findViewById<ImageView>(R.id.tl_calendar).apply {
            setColorFilter(p.primary)
            background = pill(Accent.alpha(p.primary, .12f), radius = 24)
        }
        findViewById<TextView>(R.id.tl_empty_t).setTextColor(p.text)
        findViewById<TextView>(R.id.tl_empty_s).setTextColor(p.textVariant)
        findViewById<TextView>(R.id.tl_empty_pair).apply {
            background = pill(p.primary)
            setTextColor(Accent.pickOn(p.primary))
        }
        findViewById<TextView>(R.id.tl_empty_file).apply {
            background = pill(Accent.alpha(p.primary, .1f))
            setTextColor(p.onPrimaryContainer)
        }
    }

    override fun onResume() {
        super.onResume()
        if (appliedMode != ThemeMode.mode(this) || appliedAccent != StyleStore(this).load().accentIndex) {
            recreate()
            return
        }
        timetable = store.load()
        render()
    }

    override fun onPause() {
        list.removeCallbacks(tick)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("showPast", showPast)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    /* ---------------- 渲染 ---------------- */

    /** 展开/收起历史：重算列表（过去的段默认不下发，展开才出现） */
    private fun togglePast() {
        showPast = !showPast
        render()
    }

    private fun render() {
        val now = System.currentTimeMillis()
        val state = TimelineViewModel.build(timetable, now, showPast)
        val week = if (compactHeader) state.subtitle.replace(" ", "") else state.subtitle
        subtitle.text = listOf(Dates.format(now, "M月d日 EEE"), week)
            .filter { it.isNotEmpty() }.joinToString(if (compactHeader) " · " else "  ·  ")
        list.removeCallbacks(tick)
        val boundary = timetable.sessions.minOfOrNull {
            when {
                it.start > now -> it.start
                it.end > now -> it.end
                else -> Long.MAX_VALUE
            }
        } ?: Long.MAX_VALUE
        list.postDelayed(tick, minOf(60_000 - now % 60_000, boundary - now) + 50)
        adapter.submitList(state.rows)

        val empty = state.empty
        if (empty == null) {
            emptyBox.visibility = View.GONE
            list.visibility = View.VISIBLE
        } else {
            emptyBox.visibility = View.VISIBLE
            list.visibility = View.GONE
            emptyTitle.text = empty.title
            emptySub.text = empty.sub
            emptyActions.visibility = if (empty.actions) View.VISIBLE else View.GONE
        }
    }

    /* ---------------- 入口 ---------------- */

    private fun openMenu() {
        AppDialog.menu(this, listOf("输入配对码", "选择 .ics 文件", "写入系统日历", "刷新桌面组件", "检查更新")) { index ->
            when (index) {
                0 -> openPair()
                1 -> openPicker()
                2 -> writeToCalendar()
                3 -> refreshWidget()
                else -> checkUpdate()
            }
        }
    }

    private fun openStyleEditor() {
        startActivity(Intent(this, StyleEditorActivity::class.java))
    }

    private fun refreshWidget() {
        val ids = AppWidgetManager.getInstance(this).getAppWidgetIds(
            android.content.ComponentName(this, ScheduleWidgetProvider::class.java)
        )
        ScheduleWidgetProvider.refreshAll(this)
        Toast.makeText(this,
            if (ids.isEmpty()) "桌面还没有添加组件" else "已刷新 " + ids.size + " 个组件",
            Toast.LENGTH_SHORT).show()
    }

    /* ---------------- 检查更新 ---------------- */

    private fun checkUpdate() = (application as ClassWidgetApp).updates.checkManually()

    override fun showUpgradeHint(visible: Boolean) {
        findViewById<View>(R.id.tl_upgrade).visibility = if (visible) View.VISIBLE else View.GONE
        val config = resources.configuration
        val iconOnly = compactHeader || (visible && config.screenWidthDp < 395 * config.fontScale)
        findViewById<TextView>(R.id.tl_style_label).visibility = if (iconOnly) View.GONE else View.VISIBLE
        findViewById<View>(R.id.tl_btn_style).contentDescription = if (iconOnly) "组件样式" else null
    }

    /* ---------------- 导入：配对码 ---------------- */

    private fun openPair() {
        PairCodeDialog(this) { code -> importByPairCode(code) }.show()
    }

    private fun importByPairCode(code: String) {
        toast("正在获取配对码 $code 的课表…")
        PairClient(this).fetchAsync(code) { payload ->
            if (!payload.ok) {
                toast("获取失败：" + payload.message)
                return@fetchAsync
            }
            saveIcs(payload.ics, payload.name, "pair")
        }
    }

    /* ---------------- 导入：本机 .ics ---------------- */

    private fun openPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "text/calendar", "text/x-vcalendar", "application/ics",
                "application/octet-stream", "text/plain"
            ))
        }
        try {
            startActivityForResult(intent, REQ_PICK)
        } catch (e: Exception) {
            toast("没有可用的文件选择器")
        }
    }

    @Deprecated("旧的 startActivityForResult 链路：不引入 androidx.activity 时这是最省的写法")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null) return
        val uri: Uri = data.data ?: return
        importUri(uri, uri.lastPathSegment ?: "schedule.ics")
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent == null || Intent.ACTION_VIEW != intent.action) return
        val uri = intent.data ?: return
        importUri(uri, uri.lastPathSegment ?: "schedule.ics")
    }

    private fun importUri(uri: Uri, name: String) {
        toast("正在解析 " + name + "…")
        Thread {
            try {
                val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                if (text.isNullOrBlank()) {
                    ui { toast("文件读不出来") }
                    return@Thread
                }
                saveIcsOnBg(text, name, "file")
            } catch (e: Exception) {
                ui { toast("解析失败：" + (e.message ?: e.javaClass.simpleName)) }
            }
        }.start()
    }

    private fun saveIcs(ics: String, name: String, source: String) {
        Thread { saveIcsOnBg(ics, name, source) }.start()
    }

    private fun saveIcsOnBg(ics: String, name: String, source: String) {
        val parsed = try {
            IcsReader.parse(ics)
        } catch (e: Exception) {
            ui { toast("解析失败：" + (e.message ?: "未知错误")) }
            return
        }
        val sessions = parsed.sessions
        if (sessions.isEmpty()) {
            ui { toast("没解析到课表，确认这是导出的 .ics 文件") }
            return
        }
        store.save(timetableOf(sessions, name, source, parsed.semesterStart))
        ui {
            toast("已导入 " + sessions.size + " 条日程")
            timetable = store.load()
            render()
            ScheduleWidgetProvider.refreshAll(this)
        }
    }

    /**
     * 学期起点：**优先用 ICS 里的 X-CW-SEMESTER-START**（小程序写的就是它算「第N周/过去N天」的口径），
     * 只有旧文件没有这个属性时，才从第一节课倒推周一兜底。
     * ⛔ 以前一律倒推 → 学期开始日永远等于「第一节课那一周」，过去天数就少算（App 70 vs 小程序 99）。
     */
    private fun timetableOf(sessions: List<Session>, name: String, source: String, fromIcs: String): Timetable {
        val first = sessions.minOf { it.start }
        val semesterStart = if (fromIcs.isNotEmpty()) fromIcs else Dates.dayIso(Dates.mondayOf(first))
        return Timetable(
            name = name,
            semesterStart = semesterStart,
            weeks = 20,
            importedAt = System.currentTimeMillis(),
            source = source,
            sessions = sessions
        )
    }

    private fun ui(block: () -> Unit) = runOnUiThread(block)

    private fun toast(text: String) {
        val app = applicationContext
        runOnUiThread { Toast.makeText(app, text, Toast.LENGTH_SHORT).show() }
    }

    private companion object {
        const val REQ_PICK = 1001
    }

    /* ---------------- 写入系统日历 ---------------- */

    private fun writeToCalendar() {
        if (!com.aliboder.classwidget.calendar.CalendarWriter.hasPermission(this)) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR), 42)
            Toast.makeText(this, "请允许日历权限后重试", Toast.LENGTH_LONG).show()
            return
        }
        val data = store.load()
        if (data.sessions.isEmpty()) {
            Toast.makeText(this, "还没有导入课表", Toast.LENGTH_SHORT).show()
            return
        }
        com.aliboder.classwidget.ui.calendar.CalendarSyncDialog(this, data) { }.show()
    }

    private fun confirmCalendarSync(remindMinutes: Int, last: Int) {
        if (!com.aliboder.classwidget.calendar.CalendarWriter.hasPermission(this)) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.WRITE_CALENDAR), 42)
            Toast.makeText(this, "请允许日历权限后重试", Toast.LENGTH_LONG).show()
            return
        }
        val all = store.load().sessions
        if (all.isEmpty()) {
            Toast.makeText(this, "还没有导入课表", Toast.LENGTH_SHORT).show()
            return
        }
        val syncStore = com.aliboder.classwidget.calendar.CalendarSyncStore(this)
        val plan = com.aliboder.classwidget.calendar.CalendarDiff.plan(all, syncStore.keys())
        val msg = "新增 " + plan.inserts.size + " 条 · 更新 " + plan.updates.size +
            " 条 · 删除 " + plan.deletes.size + " 条\n\n提醒：" +
            (if (remindMinutes < 0) "不提醒" else "提前 " + remindMinutes + " 分钟")
        AppDialog.choose(this, "写入系统日历", msg, "开始写入", Runnable { runCalendarSync(remindMinutes) }, "取消", Runnable { })
    }

    private fun runCalendarSync(remindMinutes: Int) {
        val syncStore = com.aliboder.classwidget.calendar.CalendarSyncStore(this)
        syncStore.setReminderMinutes(remindMinutes)
        val sessions = store.load().sessions
        Thread {
            val result = try {
                com.aliboder.classwidget.calendar.CalendarWriter(applicationContext).sync(sessions, remindMinutes)
            } catch (e: Exception) { null }
            runOnUiThread {
                if (result == null) Toast.makeText(this, "写入失败：日历不可写", Toast.LENGTH_LONG).show()
                else AppDialog.confirm(this, "写入完成", result.text(), "好") { }
            }
        }.start()
    }
}