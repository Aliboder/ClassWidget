package com.aliboder.classwidget.ics

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Session
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale

/**
 * ICS → Session 列表。
 * 支持：SUMMARY / LOCATION / DESCRIPTION / DTSTART / DTEND / DURATION /
 *      RRULE(WEEKLY) / EXDATE / TZID / Z / VALUE=DATE / CATEGORIES。
 * 不支持：RECURRENCE-ID 例外实例（丢弃）、复杂重复规则（按单次处理）。
 */
object IcsReader {
    private const val MAX_EVENTS = 5000
    private const val DAY_MS = 24L * 3600L * 1000L

    /** 解析结果：事件 + VCALENDAR 级 X-CW-SEMESTER-START（小程序导出的开学日；缺失为空串）。 */
    data class Parsed(val sessions: List<Session>, val semesterStart: String = "")

    /** 兼容调用方：只要事件。需要学期起点请用 parse。 */
    fun read(text: String): List<Session> = parse(text).sessions

    fun read(stream: InputStream): List<Session> = parse(stream).sessions

    fun parse(text: String): Parsed = parse(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))

    /**
     * 2026-12-19 修复：小程序的 X-CW-SEMESTER-START 写在 VCALENDAR 顶层（在 BEGIN:VEVENT 之外），
     * 旧解析只在 VEVENT 内部找它 → 永远读不到，保存时退回「最早一节课的日期」从而周次错位。
     * 现在顶层属性在 block==null 时收集；旧版放在 VEVENT 里的写法也兼容（顶层优先）。
     * 不再写全局可变对象 IcsMeta（避免切换课表时把上一次的起点串到下一次）。
     */
    fun parse(stream: InputStream): Parsed {
        val lines = IcsUnfold.unfold(stream)
        val out = ArrayList<Session>()
        var block: MutableList<String>? = null
        var seq = 0
        val meta = Meta()
        for (line in lines) {
            val up = line.uppercase(Locale.US)
            when {
                up == "BEGIN:VEVENT" -> block = ArrayList()
                up == "END:VEVENT" -> {
                    block?.let { parseVEvent(it, out, seq, meta) }
                    seq++
                    block = null
                }
                block != null -> block.add(line)
                IcsUnfold.nameOf(line) == "X-CW-SEMESTER-START" -> {
                    val v = IcsUnfold.valueOf(line).trim()
                    if (v.isNotEmpty()) meta.semesterStart = v
                }
            }
            if (out.size >= MAX_EVENTS) break
        }
        return Parsed(out.sortedBy { it.start }, meta.semesterStart)
    }

    private class Meta { var semesterStart: String = "" }

    private fun parseVEvent(props: List<String>, out: MutableList<Session>, seq: Int, meta: Meta) {
        var title: String? = null
        var place = ""
        var desc = ""
        var kind: Kind? = null
        var startRaw: String? = null
        var startLine: String? = null
        var endRaw: String? = null
        var endLine: String? = null
        var durRaw: String? = null
        var rrule: String? = null
        var organizer: String? = null
        var attendee: String? = null
        var status: String? = null
        var hasOverride = false
        var colorHex = ""
        val exdates = ArrayList<String>()

        var depth = 0
        for (line in props) {
            val upper = line.uppercase(Locale.US)
            if (upper.startsWith("BEGIN:")) { depth++; continue }
            if (upper.startsWith("END:")) { depth--; continue }
            // ⛔ VALARM 里也有 DESCRIPTION（提醒文案），同名字段会覆盖正文
            if (depth > 0) continue
            val name = IcsUnfold.nameOf(line)
            val value = IcsUnfold.valueOf(line)
            when (name) {
                "SUMMARY" -> title = IcsUnfold.unescape(value)
                "LOCATION" -> place = IcsUnfold.unescape(value)
                "DESCRIPTION" -> desc = IcsUnfold.unescape(value)
                "DTSTART" -> { startRaw = value.trim(); startLine = line }
                "DTEND" -> { endRaw = value.trim(); endLine = line }
                "DURATION" -> durRaw = value.trim()
                "ORGANIZER" -> organizer = line
                "ATTENDEE" -> attendee = line
                "RRULE" -> rrule = value.trim()
                "EXDATE" -> exdates.add(value.trim())
                "RECURRENCE-ID" -> hasOverride = true
                "STATUS" -> status = value.trim()
                "CATEGORIES" -> kind = Kind.ofIcs(IcsUnfold.unescape(value))
                // 兼容旧写法：顶层没有时，才用 VEVENT 内的副本
                "X-CW-SEMESTER-START" -> if (meta.semesterStart.isEmpty()) meta.semesterStart = value.trim()
                // 小程序写入的课程色（自定义属性，第三方日历会忽略）
                "X-CW-COLOR" -> colorHex = value.trim()
            }
        }

        if (status?.uppercase(Locale.US)?.contains("CANCELLED") == true) return
        if (startRaw.isNullOrEmpty() || hasOverride) return

        val start = IcsTime.parse(startRaw, startLine)
        if (start <= 0L) return
        val allDay = IcsTime.isAllDay(startRaw, startLine)

        var end = if (!endRaw.isNullOrEmpty()) IcsTime.parse(endRaw, endLine) else 0L
        if (end <= 0L && !durRaw.isNullOrEmpty()) end = start + IcsTime.duration(durRaw)
        if (end <= start) end = start + if (allDay) DAY_MS else 45L * 60000L

        val finalTitle = if (title.isNullOrBlank()) "日程" else title!!
        val finalPlace = if (place.trim().isEmpty()) IcsText.placeOf(desc) else place
        val teacher = IcsText.teacherOf(desc, organizer, attendee)
        val k = kind ?: Kind.COURSE

        if (rrule.isNullOrEmpty()) {
            out.add(make(seq, 0, finalTitle, finalPlace, teacher, k, start, end, allDay, colorHex))
            return
        }

        val skip = HashSet<Long>()
        for (ex in exdates) {
            for (one in ex.split(",")) {
                val t = IcsTime.parse(one.trim(), startLine)
                if (t > 0L) skip.add(t)
            }
        }
        val duration = end - start
        var i = 0
        for (t in Rrule.expand(start, rrule, startLine)) {
            if (skip.contains(t)) continue
            out.add(make(seq, i, finalTitle, finalPlace, teacher, k, t, t + duration, allDay, colorHex))
            i++
        }
    }

    private fun make(seq: Int, idx: Int, title: String, place: String, teacher: String, kind: Kind,
                     start: Long, end: Long, allDay: Boolean, color: String = ""): Session = Session(
        id = "ics-$seq-$idx",
        title = title,
        place = place.trim(),
        teacher = teacher.trim(),
        kind = kind,
        start = start,
        end = end,
        allDay = allDay,
        color = color
    )
}