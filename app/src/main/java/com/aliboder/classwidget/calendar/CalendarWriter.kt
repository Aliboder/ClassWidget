package com.aliboder.classwidget.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import com.aliboder.classwidget.core.model.Session
import java.util.TimeZone

/**
 * 写系统日历（CalendarContract）。
 *
 * 口径（2026-12-08 定稿）：
 *   · 目标 = 我们**自建**的本地日历「袁同学课表」（用户不想要时整本删掉即可，不污染主日历）；
 *   · 逐次展开写入（不用 RRULE：单双周/调课/考试表达不了）；
 *   · 提醒 **每次强制**由用户选，不走 ICS 里的值；
 *   · 幂等：按 sessionKey ↔ eventId 做 update/insert/delete。
 */
class CalendarWriter(private val context: Context) {

    private val resolver get() = context.contentResolver
    private val store = CalendarSyncStore(context)

    companion object {
        const val CALENDAR_NAME = "袁同学课表"

        fun hasPermission(context: Context): Boolean {
            val r = context.checkPermission(Manifest.permission.READ_CALENDAR, android.os.Process.myPid(), android.os.Process.myUid())
            val w = context.checkPermission(Manifest.permission.WRITE_CALENDAR, android.os.Process.myPid(), android.os.Process.myUid())
            return r == PackageManager.PERMISSION_GRANTED && w == PackageManager.PERMISSION_GRANTED
        }
    }

    data class Result(val inserted: Int, val updated: Int, val deleted: Int, val failed: Int) {
        fun text(): String = "新增 " + inserted + " · 更新 " + updated + " · 删除 " + deleted +
            (if (failed > 0) " · 失败 " + failed else "")
    }

    /** 同步整学期：ins/upd/del 一次跑完，单条失败不中断 */
    fun sync(sessions: List<Session>, remindMinutes: Int): Result {
        val calId = ensureCalendar()
        val known = store.keys()
        val plan = CalendarDiff.plan(sessions, known)
        var ins = 0; var upd = 0; var del = 0; var fail = 0

        for (s in plan.inserts) {
            val key = SessionKey.of(s)
            val id = try { insertEvent(calId, s, key, remindMinutes) } catch (e: Exception) { -1L }
            if (id > 0) { store.put(key, id); ins++ } else fail++
        }
        for (s in plan.updates) {
            val key = SessionKey.of(s)
            val ok = try { updateEvent(store.eventIdOf(key), s, key, remindMinutes) } catch (e: Exception) { false }
            if (ok) upd++ else {
                // 事件被用户手动删了 → 自愈：重新插入
                val id = try { insertEvent(calId, s, key, remindMinutes) } catch (e: Exception) { -1L }
                if (id > 0) { store.put(key, id); ins++ } else fail++
            }
        }
        for (key in plan.deletes) {
            val ok = try {
                val id = store.eventIdOf(key)
                if (id > 0) resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null)
                store.remove(key)
                true
            } catch (e: Exception) { false }
            if (ok) del++ else fail++
        }
        val r = Result(ins, upd, del, fail)
        store.setLastResult(r.text())
        return r
    }

    /** 找/建我们自己的本地日历 */
    fun ensureCalendar(): Long {
        val cached = store.calendarId()
        if (cached > 0 && calendarExists(cached)) return cached

        val found = queryCalendarByName()
        if (found > 0) { store.setCalendarId(found); return found }

        val tz = TimeZone.getDefault().id
        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, CALENDAR_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.NAME, CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF17A884.toInt())
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, tz)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
        }
        // ⚠️ Android 7+ 建日历必须声明自己是 sync adapter，否则 insert 直接抛/返回 null
        val uri = try {
            resolver.insert(syncAdapterUri(), values)
        } catch (e: Exception) { null }
        var id = uri?.lastPathSegment?.toLongOrNull() ?: -1L

        // 建不出来（部分 ROM 禁止本地日历）→ 回落到用户已有的可写日历
        if (id <= 0) id = firstWritableCalendar()
        store.setCalendarId(id)
        return id
    }

    /** 建/改用本地日历时要带的 sync-adapter 身份（缺了就会被日历提供者拒绝） */
    private fun syncAdapterUri(): android.net.Uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, CALENDAR_NAME)
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    /** 兜底：任意一个当前用户可写的日历（CAL_ACCESS_LEVEL ≥ CONTRIBUTOR） */
    private fun firstWritableCalendar(): Long {
        val cursor = try {
            resolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID),
                CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + " >= ?",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                null
            )
        } catch (e: Exception) { null }
        var id = -1L
        cursor?.use { if (it.moveToFirst()) id = it.getLong(0) }
        return id
    }

    private fun calendarExists(id: Long): Boolean {
        val cursor = resolver.query(
            ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, id),
            arrayOf(CalendarContract.Calendars._ID), null, null, null
        )
        val ok = (cursor?.count ?: 0) > 0
        cursor?.close()
        return ok
    }

    private fun queryCalendarByName(): Long {
        val cursor = resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " = ?",
            arrayOf(CALENDAR_NAME), null
        )
        var id = -1L
        cursor?.use { if (it.moveToFirst()) id = it.getLong(0) }
        return id
    }

    private fun insertEvent(calId: Long, s: Session, key: String, remindMinutes: Int): Long {
        val values = eventValues(calId, s, key)
        val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
        val id = uri?.lastPathSegment?.toLongOrNull() ?: -1L
        if (id > 0) addReminder(id, remindMinutes)
        return id
    }

    private fun updateEvent(eventId: Long, s: Session, key: String, remindMinutes: Int): Boolean {
        if (eventId <= 0) return false
        val calId = store.calendarId()
        val values = eventValues(calId, s, key)
        val rows = resolver.update(
            ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
            values, null, null
        )
        if (rows <= 0) return false
        // 提醒先清后加，保证"这次选的时间"生效
        resolver.delete(
            CalendarContract.Reminders.CONTENT_URI,
            CalendarContract.Reminders.EVENT_ID + " = ?", arrayOf(eventId.toString())
        )
        addReminder(eventId, remindMinutes)
        return true
    }

    private fun eventValues(calId: Long, s: Session, key: String): ContentValues {
        val tz = TimeZone.getDefault().id
        return ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calId)
            put(CalendarContract.Events.TITLE, s.title)
            put(CalendarContract.Events.DTSTART, s.start)
            put(CalendarContract.Events.DTEND, if (s.end > s.start) s.end else s.start + 45 * 60 * 1000L)
            put(CalendarContract.Events.EVENT_TIMEZONE, tz)
            put(CalendarContract.Events.EVENT_LOCATION, s.place)
            put(CalendarContract.Events.DESCRIPTION, describe(s))
            put(CalendarContract.Events.ALL_DAY, if (s.allDay) 1 else 0)
            put(CalendarContract.Events.UID_2445, key)
        }
    }

    private fun describe(s: Session): String {
        val parts = ArrayList<String>()
        if (s.teacher.isNotEmpty()) parts.add("教师：" + s.teacher)
        parts.add("由「袁同学课表」App 写入")
        return parts.joinToString("\n")
    }

    private fun addReminder(eventId: Long, minutes: Int) {
        if (minutes < 0) return
        val values = ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, eventId)
            put(CalendarContract.Reminders.MINUTES, minutes)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
        }
        try { resolver.insert(CalendarContract.Reminders.CONTENT_URI, values) } catch (e: Exception) { }
    }
}
