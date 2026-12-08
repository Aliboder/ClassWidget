package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.ics.IcsReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class IcsReaderTest {

    private fun ics(vararg lines: String): String =
        (listOf("BEGIN:VCALENDAR", "VERSION:2.0") + lines + listOf("END:VCALENDAR")).joinToString("\r\n")

    private fun vevent(vararg props: String): String =
        (listOf("BEGIN:VEVENT") + props + listOf("END:VEVENT")).joinToString("\r\n")

    @Test
    fun `读出课名地点教师与类型`() {
        val text = ics(
            vevent(
                "SUMMARY:数据结构",
                "LOCATION:实验楼 302",
                "DESCRIPTION:教师：张明\\n学分 3",
                "DTSTART;TZID=Asia/Shanghai:20260907T083000",
                "DTEND;TZID=Asia/Shanghai:20260907T100500",
                "CATEGORIES:课程"
            )
        )
        val list = IcsReader.read(text)
        assertEquals(1, list.size)
        val s = list[0]
        assertEquals("数据结构", s.title)
        assertEquals("实验楼 302", s.place)
        assertEquals("张明", s.teacher)
        assertEquals(Kind.COURSE, s.kind)
    }

    @Test
    fun `TZID 时间按东八区还原`() {
        val text = ics(
            vevent(
                "SUMMARY:体育",
                "DTSTART;TZID=Asia/Shanghai:20260907T083000",
                "DTEND;TZID=Asia/Shanghai:20260907T100500"
            )
        )
        val s = IcsReader.read(text)[0]
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"))
        cal.timeInMillis = s.start
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertEquals(95L * 60 * 1000, s.end - s.start)
    }

    @Test
    fun `VALARM 里的 DESCRIPTION 不覆盖正文`() {
        val text = ics(
            vevent(
                "SUMMARY:体育",
                "DESCRIPTION:教师：李伟",
                "DTSTART;TZID=Asia/Shanghai:20260907T083000",
                "BEGIN:VALARM",
                "ACTION:DISPLAY",
                "DESCRIPTION:提醒文案",
                "TRIGGER:-PT15M",
                "END:VALARM"
            )
        )
        assertEquals("李伟", IcsReader.read(text)[0].teacher)
    }

    @Test
    fun `每周重复按 COUNT 展开`() {
        val text = ics(
            vevent(
                "SUMMARY:体育",
                "DTSTART;TZID=Asia/Shanghai:20260907T083000",
                "DTEND;TZID=Asia/Shanghai:20260907T100500",
                "RRULE:FREQ=WEEKLY;COUNT=3"
            )
        )
        assertEquals(3, IcsReader.read(text).size)
    }

    @Test
    fun `EXDATE 排除某一次`() {
        val text = ics(
            vevent(
                "SUMMARY:体育",
                "DTSTART;TZID=Asia/Shanghai:20260907T083000",
                "DTEND;TZID=Asia/Shanghai:20260907T100500",
                "RRULE:FREQ=WEEKLY;COUNT=3",
                "EXDATE;TZID=Asia/Shanghai:20260914T083000"
            )
        )
        assertEquals(2, IcsReader.read(text).size)
    }

    @Test
    fun `全天事件按 DATE 识别`() {
        val text = ics(
            vevent(
                "SUMMARY:校运会",
                "DTSTART;VALUE=DATE:20260907",
                "DTEND;VALUE=DATE:20260908"
            )
        )
        val s = IcsReader.read(text)[0]
        assertTrue(s.allDay)
        assertEquals(24L * 3600 * 1000, s.end - s.start)
    }

    @Test
    fun `取消的事件被丢弃`() {
        val text = ics(
            vevent("SUMMARY:停课", "STATUS:CANCELLED", "DTSTART;TZID=Asia/Shanghai:20260907T083000")
        )
        assertEquals(0, IcsReader.read(text).size)
    }
}
