package com.aliboder.classwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机 / 覆盖安装 / 改时间 / 改时区 / 换日期 → 重排闹钟并重画组件。
 * 这些时刻都会让「下一个边界」失效，必须重算。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ScheduleWidgetProvider.refreshAll(context)
    }
}
