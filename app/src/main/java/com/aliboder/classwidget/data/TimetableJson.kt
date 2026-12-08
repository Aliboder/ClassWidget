package com.aliboder.classwidget.data

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import org.json.JSONArray
import org.json.JSONObject

/** 课表 JSON 编解码（org.json，零依赖）。 */
object TimetableJson {

    fun encode(t: Timetable): String {
        val root = JSONObject()
        root.put("schema", t.schema)
        root.put("name", t.name)
        root.put("school", t.school)
        root.put("semesterStart", t.semesterStart)
        root.put("weeks", t.weeks)
        root.put("importedAt", t.importedAt)
        root.put("source", t.source)
        val arr = JSONArray()
        for (s in t.sessions) {
            val o = JSONObject()
            o.put("id", s.id)
            o.put("t", s.title)
            o.put("p", s.place)
            o.put("te", s.teacher)
            o.put("k", s.kind.label)
            o.put("s", s.start)
            o.put("e", s.end)
            o.put("a", if (s.allDay) 1 else 0)
            o.put("seed", s.colorSeed)
            o.put("c", s.color)
            arr.put(o)
        }
        root.put("sessions", arr)
        return root.toString()
    }

    fun decode(text: String): Timetable? = try {
        val root = JSONObject(text)
        val arr = root.optJSONArray("sessions")
        val list = ArrayList<Session>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val start = o.optLong("s", 0L)
                if (start <= 0L) continue
                list.add(
                    Session(
                        id = o.optString("id", "s$i"),
                        title = o.optString("t", ""),
                        place = o.optString("p", ""),
                        teacher = o.optString("te", ""),
                        kind = Kind.ofLabel(o.optString("k", Kind.COURSE.label)),
                        start = start,
                        end = o.optLong("e", 0L),
                        allDay = o.optInt("a", 0) == 1,
                        colorSeed = o.optString("seed", ""),
                        color = o.optString("c", "")
                    )
                )
            }
        }
        Timetable(
            schema = root.optInt("schema", Timetable.SCHEMA),
            name = root.optString("name", ""),
            school = root.optString("school", ""),
            semesterStart = root.optString("semesterStart", ""),
            weeks = root.optInt("weeks", 20),
            importedAt = root.optLong("importedAt", 0L),
            source = root.optString("source", ""),
            sessions = list.sortedBy { it.start }
        )
    } catch (e: Exception) {
        null
    }

    /**
     * 旧版 events.json → 新模型（schema 1 → 2）。
     * 旧结构：{source, importedAt, events:[{t,p,te,d,s,e,a,k}]}
     */
    fun decodeLegacy(text: String): Timetable? = try {
        val root = JSONObject(text)
        val arr = root.optJSONArray("events") ?: return null
        val list = ArrayList<Session>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val start = o.optLong("s", 0L)
            if (start <= 0L) continue
            list.add(
                Session(
                    id = "legacy-$i",
                    title = o.optString("t", ""),
                    place = o.optString("p", ""),
                    teacher = o.optString("te", ""),
                    kind = Kind.ofLabel(o.optString("k", Kind.COURSE.label)),
                    start = start,
                    end = o.optLong("e", 0L),
                    allDay = o.optInt("a", 0) == 1
                )
            )
        }
        Timetable(
            name = "",
            importedAt = root.optLong("importedAt", 0L),
            source = "legacy",
            sessions = list.sortedBy { it.start }
        )
    } catch (e: Exception) {
        null
    }
}
