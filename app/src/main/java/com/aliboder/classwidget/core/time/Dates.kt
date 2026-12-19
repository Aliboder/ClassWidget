package com.aliboder.classwidget.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 日期工具（纯 JVM，不引用 android.*）。
 * ⚠️ 只放「算法」；展示用的本地化文案放 ui/common/Formats.kt，别让 core 依赖 Android。
 */
object Dates {
    const val DAY_MS = 24L * 3600L * 1000L

    fun startOfDay(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun dayKey(millis: Long): String = format(millis, "yyyyMMdd")

    fun dayIso(millis: Long): String = format(millis, "yyyy-MM-dd")

    /** yyyy-MM-dd → 当天 0 点的 millis；非法返回 null */
    fun parseDay(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
            f.isLenient = false
            f.parse(iso)?.time?.let { startOfDay(it) }
        } catch (e: Exception) {
            null
        }
    }

    /** 取某天所在周的周一（本地零点）。用于没有 X-CW-SEMESTER-START 的旧文件兜底；只有同一周的课才对齐。 */
    fun mondayOf(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = startOfDay(millis)
        val sinceMonday = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        c.add(Calendar.DAY_OF_MONTH, -sinceMonday)
        return c.timeInMillis
    }

    fun format(millis: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.CHINA).format(Date(millis))

    /** 分钟数 → 'HH:mm' */
    fun hhmm(minutes: Int): String = String.format(Locale.CHINA, "%02d:%02d", minutes / 60, minutes % 60)
}