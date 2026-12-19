package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.ics.IcsReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-12-19 周次错位回归（第一性原理）：
 *   · 小程序 timeline.weekIndexOf(d) = floor((本地零点(d) − 本地零点(semesterStart)) / 7 天) + 1；
 *   · 小程序导出的 ICS 把 semesterStart 放在 VCALENDAR 顶层 X-CW-SEMESTER-START；
 *   · ClassWidget 旧 IcsReader 只在 VEVENT 里找它 ⇒ 读不到 ⇒ 退回最早一节课的日期；
 *     首课若不是周一（或第一周不是从首课开始），周次就会比小程序早一周。
 */
class IcsSemesterStartTest {

    private fun calendar(vararg lines: String): String =
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0") + lines + listOf("END:VCALENDAR")).joinToString("\r\n")

    private fun event(day: String = "20260908"): List<String> = listOf(
        "BEGIN:VEVENT",
        "SUMMARY:高等数学",
        "DTSTART;TZID=Asia/Shanghai:" + day + "T083000",
        "DTEND;TZID=Asia/Shanghai:" + day + "T100500",
        "END:VEVENT"
    )

    @Test
    fun `读取 VCALENDAR 顶层的 X-CW-SEMESTER-START`() {
        val ics = calendar("X-CW-SEMESTER-START:2026-09-07", *event().toTypedArray())
        val parsed = IcsReader.parse(ics)
        assertEquals("2026-09-07", parsed.semesterStart)
        assertEquals(1, parsed.sessions.size)
    }

    @Test
    fun `折叠的 X-CW-SEMESTER-START 也能识别`() {
        val ics = calendar("X-CW-SEMESTER-START:2026-09-", " 07", *event().toTypedArray())
        assertEquals("2026-09-07", IcsReader.parse(ics).semesterStart)
    }

    @Test
    fun `旧版写在 VEVENT 内的副本兼容，但以顶层为准`() {
        val legacy = calendar(*event().toTypedArray(), "BEGIN:VEVENT", "SUMMARY:体育", "X-CW-SEMESTER-START:2026-09-07", "DTSTART;TZID=Asia/Shanghai:20260908T083000", "DTEND;TZID=Asia/Shanghai:20260908T100500", "END:VEVENT")
        assertTrue(IcsReader.parse(legacy).semesterStart.isNotEmpty())
        val both = calendar("X-CW-SEMESTER-START:2026-09-01", *event().toTypedArray())
        assertEquals("2026-09-01", IcsReader.parse(both).semesterStart)
    }

    @Test
    fun `连续解析不会把上一次的学期起点串到下一次`() {
        val withStart = calendar("X-CW-SEMESTER-START:2026-09-07", *event().toTypedArray())
        val without = calendar(*event().toTypedArray())
        assertEquals("2026-09-07", IcsReader.parse(withStart).semesterStart)
        assertEquals("", IcsReader.parse(without).semesterStart)
    }

    @Test
    fun `拿到真实起点后周次与小程序 weekIndexOf 公式一致`() {
        val start = Dates.parseDay("2026-09-07")!!
        val sem = Semester("2026-09-07", 20)
        assertEquals(1, sem.weekOf(start))                                            // 第1周周一
        assertEquals(1, sem.weekOf(start + 6 * Dates.DAY_MS))                         // 第1周周日
        assertEquals(2, sem.weekOf(start + 7 * Dates.DAY_MS))                         // 第2周周一
        assertEquals(16, sem.weekOf(start + 15 * 7 * Dates.DAY_MS))                    // 第16周周一
    }

    @Test
    fun `回归场景：首课周二时旧兜底起点会把第二周算成第一周`() {
        val parsed = IcsReader.parse(calendar("X-CW-SEMESTER-START:2026-09-07", *event("20260908").toTypedArray()))
        val secondMonday = Dates.parseDay("2026-09-14")!!
        val correct = Semester(parsed.semesterStart, 20).weekOf(secondMonday)
        val oldFallback = Semester("2026-09-08", 20).weekOf(secondMonday)   // 旧 TimetableStore 兜底 = 最早一节课当天
        assertEquals(2, correct)
        assertEquals(1, oldFallback)
        assertNotEquals(correct, oldFallback)
    }

    @Test
    fun `没有 semesterStart 的旧文件兜底取最早一节课所在周的周一`() {
        val tue = Dates.parseDay("2026-09-08")!!
        assertEquals("2026-09-07", Dates.dayIso(Dates.mondayOf(tue)))
        assertEquals("2026-09-07", Dates.dayIso(Dates.mondayOf(Dates.parseDay("2026-09-13")!!)))
    }
}
