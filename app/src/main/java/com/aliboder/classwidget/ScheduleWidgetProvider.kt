package com.aliboder.classwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.RemoteViews
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.design.CoursePalette
import com.aliboder.classwidget.design.Theme
import com.aliboder.classwidget.widget.AlarmScheduler
import com.aliboder.classwidget.widget.WidgetBinder
import com.aliboder.classwidget.widget.WidgetSizing
import com.aliboder.classwidget.widget.WidgetStateBuilder

/**
 * 桌面组件入口 —— 只做三件事：什么时候画、画哪些实例、重排闹钟。
 * ⚠️ 类名与包名**必须保持** `com.aliboder.classwidget.ScheduleWidgetProvider`：
 *    它就是 AppWidget 的身份，改名/挪包会让用户桌面上已有的组件全部失效。
 */
class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context, manager, appWidgetIds)
        reschedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle?
    ) {
        // 尺寸变了（用户拉伸）→ 行数/字号档要跟着变
        render(context, manager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent?) {
        super.onReceive(context, intent)
        if (intent?.action == ACTION_REFRESH) refreshAll(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        if (widgetIds(context).isEmpty()) AlarmScheduler(context).cancel()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        AlarmScheduler(context).cancel()
    }

    companion object {
        const val ACTION_REFRESH = "com.aliboder.classwidget.ACTION_REFRESH"

        /** 数据或样式变了 → 立刻重画所有实例并重排闹钟（旧 UI 也在调这个方法） */
        @JvmStatic
        fun refreshAll(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = widgetIds(app)
            if (ids.isNotEmpty()) render(app, manager, ids)
            reschedule(app)
        }

        private fun widgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))

        private fun reschedule(context: Context) {
            val timetable = TimetableStore(context).load()
            AlarmScheduler(context).schedule(timetable.sessions)
        }


        // ---------------- 过渡期兼容（S4 重写编辑器后删除） ----------------
        // 旧 PreviewActivity 还按老 API 预览组件：这里把「旧 Event 列表」临时转成新模型再画。

        /** 字号档（不含用户字号百分比 —— 旧调用方自己乘） */
        @JvmStatic
        fun scaleFor(heightDp: Int): Float = WidgetSizing.fontScale(heightDp, 100)

        @JvmStatic
        fun rowsFor(heightDp: Int): Int = WidgetSizing.rowsFor(heightDp, Style())

        @JvmStatic
        fun build(context: Context, heightDp: Int, events: List<Event>): RemoteViews {
            val app = context.applicationContext
            val style = StyleStore(app).load()
            val sessions = events.map { e ->
                Session(
                    id = "preview-" + e.start,
                    title = e.title ?: "",
                    place = e.place ?: "",
                    teacher = e.teacher ?: "",
                    kind = Kind.ofLabel(e.kind),
                    start = e.start,
                    end = e.end,
                    allDay = e.allDay
                )
            }
            val themed = Theme.wrap(app)
            val state = WidgetStateBuilder.build(
                sessions = sessions,
                nowWall = System.currentTimeMillis(),
                nowElapsed = SystemClock.elapsedRealtime(),
                heightDp = heightDp,
                style = style,
                semester = Semester()
            ) { seed -> if (seed == "__exam__") themed.getColor(R.color.cw_danger) else CoursePalette.colorOf(themed, seed) }
            return WidgetBinder(app).bind(state, style)
        }

        /** 一个实例一份状态（高度不同 → 行数/字号不同） */
        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext
            val timetable = TimetableStore(app).load()
            val style = StyleStore(app).load()
            val binder = WidgetBinder(app)
            val semester = Semester(timetable.semesterStart, timetable.weeks)
            val now = System.currentTimeMillis()
            val elapsed = SystemClock.elapsedRealtime()
            val themed = Theme.wrap(app)
            val examColor = themed.getColor(R.color.cw_danger)

            for (id in ids) {
                val opts = manager.getAppWidgetOptions(id)
                val h = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 158) ?: 158
                val w = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 340) ?: 340
                StyleStore(app).recordSize(w, h)
                val state = WidgetStateBuilder.build(
                    sessions = timetable.sessions,
                    nowWall = now,
                    nowElapsed = elapsed,
                    heightDp = h,
                    style = style,
                    semester = semester
                ) { seed -> if (seed == "__exam__") examColor else CoursePalette.colorOf(themed, seed) }
                manager.updateAppWidget(id, binder.bind(state, style))
            }
        }
    }
}
