package com.aliboder.classwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.design.CoursePalette
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.Colors
import com.aliboder.classwidget.design.WidgetPalette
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


        /** 一个实例一份状态（高度不同 → 行数/字号不同） */
        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext
            val timetable = TimetableStore(app).load()
            val style = StyleStore(app).load()
            val binder = WidgetBinder(app)
            val semester = Semester(timetable.semesterStart, timetable.weeks)
            val now = System.currentTimeMillis()
            // 组件不吃资源限定符：深浅色 + 强调色都在这里算成具体颜色（见 WidgetPalette）
            val palette = WidgetPalette.of(ThemeMode.isDark(app, style.themeMode), style.accentIndex)
            val examColor = palette.danger

            for (id in ids) {
                val opts = manager.getAppWidgetOptions(id)
                val minH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
                val maxH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
                val minW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
                val maxW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0

                // 宽度：取较大的那个（MIN 常被桌面少报）
                val w = when {
                    maxW > 0 && minW > 0 -> Math.max(minW, maxW)
                    minW > 0 -> minW
                    maxW > 0 -> maxW
                    else -> 340
                }
                // 高度：桌面给的 MIN 是「所有朝向下最小」，常小于当前真实高度（实测能差一整张卡）。
                //   · 有 MAX 且比 MIN 大 → 用 MAX 排（把空间用满）
                //   · 只有 MIN → 用 MIN（保险）
                //   · 都没有 → 190 兜底
                val h = when {
                    maxH > 0 && maxH >= minH -> maxH
                    minH > 0 -> minH
                    else -> 190
                }
                // 用户手动校准过尺寸 → 以手动值为准（桌面少报时唯一能对齐比例的办法）
                val wUse = if (style.sizeOverrideW > 0) style.sizeOverrideW else w
                val hUse = if (style.sizeOverrideH > 0) style.sizeOverrideH else h
                StyleStore(app).recordSize(wUse, hUse)
                val plan = WidgetSizing.plan(w, h, style, textScale(app))
                android.util.Log.d("CWBIND",
                    "id=" + id + " min=" + minH + " max=" + maxH + " use=" + hUse +
                    " rows=" + plan.rows + " cardH=" + plan.cardHeightDp + " hs=" + plan.headerScale)

                val state = WidgetStateBuilder.build(
                    sessions = timetable.sessions,
                    nowWall = now,
                    widthDp = wUse,
                    heightDp = hUse,
                    style = style,
                    semester = semester,
                    dotColors = { seed -> Colors.resolve(app, seed, examColor) },
                    textScale = textScale(app)
                )
                manager.updateAppWidget(id, binder.bind(state, style, palette))
            }
        }
    }
}

/** 系统字体缩放（scaledDensity / density）：文字与盒子同口径缩放的关键 */
private fun textScale(c: Context): Float {
    val m = c.resources.displayMetrics
    return if (m.density > 0) m.scaledDensity / m.density else 1f
}
