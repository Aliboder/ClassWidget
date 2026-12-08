package com.aliboder.classwidget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.data.TimetableJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableJsonTest {

    private fun sample() = Timetable(
        name = "2026秋",
        semesterStart = "2026-09-07",
        source = "pair",
        importedAt = 123456789L,
        sessions = listOf(
            TestFixtures.session("数据结构", 8, 30, 10, 5),
            TestFixtures.session("考试课", 16, 0, 17, 40, kind = Kind.EXAM)
        )
    )

    @Test
    fun `编码再解码不丢字段`() {
        val t = sample()
        val back = TimetableJson.decode(TimetableJson.encode(t))!!
        assertEquals(t.name, back.name)
        assertEquals(t.semesterStart, back.semesterStart)
        assertEquals(t.source, back.source)
        assertEquals(2, back.sessions.size)
        assertEquals("数据结构", back.sessions[0].title)
        assertEquals(Kind.EXAM, back.sessions[1].kind)
    }

    @Test
    fun `坏 JSON 返回 null`() {
        assertNull(TimetableJson.decode("not json"))
        assertNull(TimetableJson.decode(""))
    }

    @Test
    fun `旧版 events_json 能迁移`() {
        val legacy = """{"source":"file","importedAt":1,"events":[{"t":"体育","p":"操场","te":"李伟","k":"课程","s":100000,"e":200000,"a":0}]}"""
        val t = TimetableJson.decodeLegacy(legacy)!!
        assertEquals(1, t.sessions.size)
        assertEquals("体育", t.sessions[0].title)
        assertEquals("操场", t.sessions[0].place)
        assertEquals("legacy", t.source)
    }

    @Test
    fun `没有 events 字段的旧文件返回 null`() {
        assertNull(TimetableJson.decodeLegacy("""{"foo":1}"""))
    }
}
