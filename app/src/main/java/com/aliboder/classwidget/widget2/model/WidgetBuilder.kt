package com.aliboder.classwidget.widget2.model

import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.CourseColors
import com.aliboder.classwidget.widget2.spec.WidgetMetrics

/**
 * (sessions, now, metrics, style) → [WidgetState] 的**纯函数**（无 android.*）。
 *
 * 规则（2026-12-08 用户定稿）：
 *   · 已结束的课不显示（桌面组件只回答「接下来上什么」）；
 *   · 进行中 + 今天未开始的课 → 列出；
 *   · 今天没剩课 → 只有开了「未来课程」才往后接，否则进空态；
 *   · 行数严格由 metrics.rows 截断（放不下整卡就截断，绝不拉伸）。
 *
 * 之所以把 semester 作为可选第 5 参：周次只影响段头 meta，尺寸/行数完全由 metrics 决定。
 */
object WidgetBuilder {

    fun build(
        sessions: List<Session>,
        now: Long,
        metrics: WidgetMetrics.Metrics,
        style: Style,
        semester: Semester = Semester()
    ): WidgetState {
        val todayStart = Dates.startOfDay(now)
        val todayEnd = todayStart + Dates.DAY_MS
        val today = sessions.filter { it.start >= todayStart && it.start < todayEnd }.sortedBy { it.start }
        val todayCount = today.size

        val live = today.firstOrNull { it.isLive(now) }
        val next = sessions.filter { it.start > now }.minByOrNull { it.start }
        val nextTomorrow = next?.takeIf { it.start >= todayEnd }
        val countdown = countdownOf(live, next, now, todayEnd)
        val week = semester.weekOf(now)

        val todayUpcoming = today.filter { it.end > now }
        val picked = ArrayList<WidgetState.Row>(metrics.rows)
        if (todayUpcoming.isNotEmpty()) {
            todayUpcoming.forEach { picked.add(rowOf(it, now, "")) }
            if (style.upcoming) fillNextDays(picked, sessions, now, todayStart, todayEnd, metrics.rows)
        } else if (style.upcoming) {
            fillNextDays(picked, sessions, now, todayStart, todayEnd, metrics.rows)
        }
        val rows = picked.take(metrics.rows)

        val emptyTitle: String
        val emptySub: String
        when {
            sessions.isEmpty() -> {
                emptyTitle = "还没有导入课表"
                emptySub = "点开 App → 输入配对码，或选择 .ics 文件"
            }
            todayCount == 0 -> {
                emptyTitle = "今天没有课"
                emptySub = next?.let { "下一节 " + whenDayLabel(it.start, todayStart) + " " + hhmm(it.start) + " " + it.title }
                    ?: "本学期没有更多课了"
            }
            else -> {
                emptyTitle = "今天的课上完了"
                emptySub = nextTomorrow?.let { "下一节 " + whenDayLabel(it.start, todayStart) + " " + hhmm(it.start) + " " + it.title }
                    ?: ""
            }
        }

        return WidgetState(
            dateText = Dates.format(now, "M月d日"),
            weekdayText = Dates.format(now, "EEE"),
            metaText = if (countdown == null) footerText(week, todayCount) else "",
            countdown = countdown,
            rows = rows,
            emptyTitle = if (rows.isEmpty()) emptyTitle else "",
            emptySub = if (rows.isEmpty()) emptySub else "",
            metrics = metrics
        )
    }

    /** 倒计时只在「进行中」或「今天还有下一节」时显示；文案由闹钟按时重算。 */
    private fun countdownOf(
        live: Session?,
        next: Session?,
        now: Long,
        todayEnd: Long
    ): WidgetState.Countdown? {
        if (live != null) {
            val left = live.end - now
            if (left > 0) return WidgetState.Countdown("距下课 " + Countdown.text(left / 60000L), true)
        }
        if (next != null && next.start < todayEnd) {
            val left = next.start - now
            if (left > 0) return WidgetState.Countdown("距上课 " + Countdown.text(left / 60000L), false)
        }
        return null
    }

    private fun fillNextDays(
        out: MutableList<WidgetState.Row>,
        sessions: List<Session>,
        now: Long,
        todayStart: Long,
        todayEnd: Long,
        capacity: Int
    ) {
        var day = todayEnd
        var guard = 0
        while (out.size < capacity && guard < 60) {
            val from = day
            val to = day + Dates.DAY_MS
            sessions.filter { it.start >= from && it.start < to }.sortedBy { it.start }.forEach { s ->
                if (out.size < capacity) out.add(rowOf(s, now, whenDayLabel(from, todayStart)))
            }
            day = to
            guard++
        }
    }

    private fun rowOf(s: Session, now: Long, dayPrefix: String): WidgetState.Row {
        val place = when {
            dayPrefix.isEmpty() -> s.place
            s.place.isEmpty() -> dayPrefix
            else -> dayPrefix + " · " + s.place
        }
        return WidgetState.Row(
            id = s.id,
            startText = if (s.allDay) "全天" else hhmm(s.start),
            endText = if (s.allDay || s.end <= s.start) "" else hhmm(s.end),
            title = s.title,
            place = place,
            teacher = s.teacher,
            kind = s.kind,
            statusLabel = when {
                s.isLive(now) -> "进行"
                s.isOver(now) -> "结束"
                else -> ""
            },
            barColor = colorOf(s),
            live = s.isLive(now),
            dim = s.isOver(now)
        )
    }

    /** 小程序下发的 #RRGGBB 优先；缺省回落课名哈希（与旧实现同口径）。 */
    private fun colorOf(s: Session): Int {
        val raw = s.color.ifEmpty { s.seed() }
        return parseHex(raw) ?: CourseColors.colorOfName(raw)
    }

    private fun parseHex(raw: String): Int? {
        val s = raw.trim()
        if (s.length != 7 || !s.startsWith("#")) return null
        return try {
            val v = Integer.parseInt(s.substring(1), 16)
            0xFF000000.toInt() or v
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun footerText(week: Int, todayCount: Int): String =
        if (week > 0) "第 " + week + " 周 · 今天 " + todayCount + " 节" else "今天 " + todayCount + " 节"

    private fun whenDayLabel(millis: Long, todayStart: Long): String {
        val diff = ((Dates.startOfDay(millis) - todayStart) / Dates.DAY_MS).toInt()
        return when (diff) {
            0 -> "今天"
            1 -> "明天"
            2 -> "后天"
            else -> if (diff > 2) diff.toString() + " 天后" else Dates.format(millis, "M月d日")
        }
    }

    private fun hhmm(millis: Long): String = Dates.format(millis, "HH:mm")
}
