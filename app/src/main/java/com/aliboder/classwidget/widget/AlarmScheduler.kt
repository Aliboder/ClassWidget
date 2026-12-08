package com.aliboder.classwidget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.aliboder.classwidget.ScheduleWidgetProvider
import com.aliboder.classwidget.core.model.Session

/**
 * 闹钟：只在「下一节课开始 / 结束 / 次日零点」唤醒一次。
 * ⛔ 不再每分钟唤醒（旧版那样做既费电、又不准）。倒计时由 Chronometer 自己走。
 */
class AlarmScheduler(private val context: Context) {

    fun schedule(sessions: List<Session>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pending()
        if (sessions.isEmpty()) {
            am.cancel(pi)
            return
        }
        val at = RefreshPlanner.nextRefreshAt(sessions, System.currentTimeMillis())
        am.cancel(pi)
        // setAndAllowWhileIdle：无需精确闹钟权限，Doze 下也能在边界附近唤醒（偏差可接受）
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun cancel() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pending())
    }

    private fun pending(): PendingIntent {
        val intent = Intent(context, ScheduleWidgetProvider::class.java)
            .setAction(ScheduleWidgetProvider.ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
