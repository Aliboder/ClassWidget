package com.aliboder.classwidget.calendar

import android.content.Context

/**
 * 「我们写进系统日历的事件」映射表 + 用户设置。
 *
 * 增量更新要回答两件事：① 这条课之前写过吗（写了 update / 没写 insert）；
 * ② 上次写过、但新表里没有的课是哪几条（delete）。
 * 靠 sessionKey ↔ eventId 这张表才能做到"不重复、不漏删"。
 */
class CalendarSyncStore(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("calendar_sync", Context.MODE_PRIVATE)

    fun eventIdOf(key: String): Long = sp.getLong("e_" + key, -1L)

    fun put(key: String, eventId: Long) {
        sp.edit().putLong("e_" + key, eventId).apply()
    }

    fun remove(key: String) {
        sp.edit().remove("e_" + key).apply()
    }

    fun keys(): List<String> = sp.all.keys
        .filter { it.startsWith("e_") }
        .map { it.substring(2) }

    fun calendarId(): Long = sp.getLong("calendar_id", -1L)

    fun setCalendarId(id: Long) {
        sp.edit().putLong("calendar_id", id).apply()
    }

    /** 上次选的提醒分钟数（对话框默认值，仍要每次确认） */
    fun lastReminderMinutes(): Int = sp.getInt("remind", 15)

    fun setReminderMinutes(m: Int) {
        sp.edit().putInt("remind", m).apply()
    }

    fun lastResult(): String = sp.getString("last_result", "") ?: ""

    fun setLastResult(text: String) {
        sp.edit().putString("last_result", text).apply()
    }
}
