package com.aliboder.classwidget.widget2.model

import com.aliboder.classwidget.core.model.Kind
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
 * 口径（2026-12-12 用户定稿「时间线视图的等比例放缩」）：
 *   · 组件只画**一个日期段** —— 今天，或今天没有剩余课程时接到下一天（开「未来课程」时）；
 *   · 段内卡片 = 该天「还没结束」的课（更早的已经滚出视野，和把时间线向下滚是同一个观感）；
 *   · 今天有剩余课程时必画「现在」标线，倒计时胶囊就挂在标线上（与小程序同一个位置）；
 *   · 行数严格由 metrics.rows 截断，放不下就少画一张，绝不拉伸。
 */
object WidgetBuilder {

    /** 当前要画的日期段 */
    data class Day(
        val start: Long,
        val cards: List<Session>,
        val isToday: Boolean,
        /** 今天本来有课、但都上完了（决定空态文案） */
        val todayFinished: Boolean
    )

    /** 选段：今天还有课就是今天；否则（且开了「未来课程」）往后找第一个有课的日子。 */
    fun pickDay(sessions: List<Session>, now: Long, followNext: Boolean): Day {
        val todayStart = Dates.startOfDay(now)
        val todayEnd = todayStart + Dates.DAY_MS
        val today = sessions.filter { it.start >= todayStart && it.start < todayEnd }.sortedBy { it.start }
        val remaining = today.filter { it.end > now }
        if (remaining.isNotEmpty()) return Day(todayStart, remaining, true, false)
        if (followNext) {
            var i = 1
            while (i <= 60) {
                val from = todayStart + i * Dates.DAY_MS
                val to = from + Dates.DAY_MS
                val day = sessions.filter { it.start >= from && it.start < to }.sortedBy { it.start }
                if (day.isNotEmpty()) return Day(from, day, false, today.isNotEmpty())
                i++
            }
        }
        return Day(todayStart, emptyList(), true, today.isNotEmpty())
    }

    fun build(
        sessions: List<Session>,
        now: Long,
        metrics: WidgetMetrics.Metrics,
        style: Style,
        semester: Semester = Semester(),
        day: Day = pickDay(sessions, now, style.upcoming)
    ): WidgetState {
        val rows = day.cards.take(metrics.rows).map { rowOf(it, now) }
        val emptyText = when {
            sessions.isEmpty() -> "还没有导入课表，点开 App 导入"
            rows.isNotEmpty() -> ""
            day.todayFinished -> "今天的课上完了"
            else -> "今天没有课"
        }
        val nowLine = if (day.isToday && rows.isNotEmpty()) nowLineOf(day.cards, now) else null

        return WidgetState(
            dateText = Dates.format(day.start, "M月d日"),
            weekdayText = Dates.format(day.start, "EEE"),
            weekText = weekTextOf(semester, day.start),
            isToday = day.isToday,
            now = nowLine,
            rows = rows,
            emptyText = emptyText,
            metrics = metrics
        )
    }

    /**
     * 现在标线：倒计时口径与小程序一致
     *   ① 有进行中 → 取最先结束的那节：「距下课 X」/「即将下课」
     *   ② 否则取最近未开始的一节：「距下节课 X」/「即将上课」
     *   ③ 都没有 → 只显示「现在 HH:MM」
     */
    private fun nowLineOf(cards: List<Session>, now: Long): WidgetState.NowLine {
        val live = cards.filter { it.isLive(now) }.minByOrNull { it.end }
        val hint: String
        var ending = false
        if (live != null) {
            val left = (live.end - now) / 60000L
            hint = if (left < 1) "即将下课" else "距下课 " + Countdown.text(left)
            ending = true
        } else {
            val next = cards.filter { it.start > now }.minByOrNull { it.start }
            hint = when {
                next == null -> ""
                (next.start - now) / 60000L < 1 -> "即将上课"
                else -> "距下节课 " + Countdown.text((next.start - now) / 60000L)
            }
        }
        return WidgetState.NowLine(hint = hint, ending = ending, timeText = "现在 " + Dates.format(now, "HH:mm"))
    }

    private fun rowOf(s: Session, now: Long): WidgetState.Row {
        val live = s.isLive(now)
        val past = s.isOver(now)
        val livePct = if (live && s.end > s.start) {
            (((now - s.start) * 100.0) / (s.end - s.start)).toInt().coerceIn(0, 100)
        } else -1
        return WidgetState.Row(
            id = s.id,
            startText = if (s.allDay) "全天" else Dates.format(s.start, "HH:mm"),
            endText = if (s.allDay || s.end <= s.start) "" else Dates.format(s.end, "HH:mm"),
            title = s.title,
            place = s.place,
            teacher = s.teacher,
            kind = s.kind,
            exam = s.kind == Kind.EXAM,
            past = past,
            barColor = colorOf(s),
            progressPct = livePct,
            statusLabel = when {
                live -> "进行"
                past -> "结束"
                else -> ""
            },
            sourceLabel = s.kind.label
        )
    }

    /** 小程序下发的 #RRGGBB 优先；缺省回落课名哈希（与小程序同一套 18 色）。 */
    private fun colorOf(s: Session): Int {
        val raw = s.color.ifEmpty { s.seed() }
        return parseHex(raw) ?: CourseColors.colorOfName(raw)
    }

    private fun parseHex(raw: String): Int? {
        val text = raw.trim()
        if (text.length != 7 || !text.startsWith("#")) return null
        return try {
            val v = Integer.parseInt(text.substring(1), 16)
            0xFF000000.toInt() or v
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun weekTextOf(semester: Semester, dayStart: Long): String {
        val week = semester.weekOf(dayStart)
        return if (week > 0) "第" + week + "周" else ""
    }
}
