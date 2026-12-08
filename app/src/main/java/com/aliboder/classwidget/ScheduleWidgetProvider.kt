package com.aliboder.classwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.aliboder.classwidget.data.TimetableStore
import com.aliboder.classwidget.widget.AlarmScheduler
import com.aliboder.classwidget.widget2.WidgetController

/**
 * 桌面组件入口 —— 只做三件事：什么时候画、画哪些实例、重排闹钟。
 *
 * 渲染链路全部委托给 [WidgetController]：
 *   options → WidgetMetrics → WidgetBuilder → WidgetRenderer → updateAppWidget。
 *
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
        // 尺寸变了（用户拉伸）→ 张数/紧凑档要跟着变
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

        /** 一个实例一份状态（高度不同 → 张数/紧凑档不同），编排交给 WidgetController。 */
        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            WidgetController(context.applicationContext).update(manager, ids)
        }
    }
}
