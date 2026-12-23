package com.aliboder.classwidget.widget2.model

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.CourseColors
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import kotlin.math.roundToInt

/**
 * (sessions, now, metrics, style) → [WidgetState] 的**纯函数**（无 android.*）。
 *
 * 口径（2026-12-12 用户定稿「时间线视图的等比例放缩」）：
 *   · 组件画的是时间线的一段：**从今天（或下一天）开始，按剩余高度往下接**；
 *   · 同一天内不画段头（顶部那行就是它的段头）；跨到另一天时补一个段头（与小程序 .sec-hd 同款）；
 *   · 今天有剩余课程时必画「现在」标线，倒计时胶囊挂在标线上；
 *   · 高度是唯一预算：一张整卡 = cardHeight，跨天再 + dayHeaderHeight，放不下就停，绝不拉伸。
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

    /** 选首段：今天还有课就是今天；否则（且开了「未来课程」）往后找第一个有课的日子。 */
    fun pickDay(sessions: List<Session>, now: Long, followNext: Boolean): Day {
        val todayStart = Dates.startOfDay(now)
        val todayEnd = todayStart + Dates.DAY_MS
        val today = sessions.filter { it.start >= todayStart && it.start < todayEnd }.sortedBy { it.start }
        val remaining = today.filter { it.end > now }
        if (remaining.isNotEmpty()) return Day(todayStart, remaining, true, false)
        if (followNext) {
            val next = nextDayWithSessions(sessions, todayStart)
            if (next != null) return Day(next, daySessions(sessions, next), false, today.isNotEmpty())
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
        val rows = ArrayList<WidgetState.Row>(metrics.rows)
        var used = 0f
        var firstDay = true
        var current: Day? = day
        var guard = 0

        while (current != null && rows.size < metrics.rows && guard < 30) {
            val cards = current.cards.filter { it.end > now }.sortedBy { it.start }
            if (cards.isNotEmpty()) {
                val previousCount = rows.size
                // 换天：段头只挂在当天第一张卡上，且段头自己吃掉「上一张卡的间距」
                val header = if (firstDay) "" else dayLabelOf(current.start)
                val firstCost = if (firstDay) 0f else metrics.dayHeaderHeightDp
                // 每张卡都带底部间距，预算里一并算上（否则临界高度会多排一张）
                if (used + firstCost + metrics.gapDp + metrics.cardHeightDp > metrics.contentHeightDp + 0.01f) break
                used += firstCost + metrics.gapDp + metrics.cardHeightDp
                rows.add(
                    rowOf(
                        s = cards[0],
                        now = now,
                        dayLabel = header,
                        dayWeek = if (firstDay) "" else weekTextOf(semester, current.start)
                    )
                )
                for (s in cards.drop(1)) {
                    if (rows.size >= metrics.rows || used + metrics.gapDp + metrics.cardHeightDp > metrics.contentHeightDp + 0.01f) break
                    used += metrics.gapDp + metrics.cardHeightDp
                    rows.add(rowOf(s, now, dayLabel = "", dayWeek = ""))
                }
                firstDay = false
                // 当天都没画完就没有「以后」了
                if (rows.size - previousCount < cards.size) break
            }
            if (!style.upcoming) break
            current = nextDayWithSessions(sessions, current.start)?.let {
                Day(it, daySessions(sessions, it), false, false)
            }
            guard++
        }

        val emptyText = when {
            sessions.isEmpty() -> "还没有导入课表，点开 App 导入"
            rows.isNotEmpty() -> ""
            day.cards.isNotEmpty() -> "请拉高组件以显示课程"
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

    /** 某天（含）之后第一个有课的日子（最多往后找 60 天） */
    private fun nextDayWithSessions(sessions: List<Session>, afterDayStart: Long): Long? {
        var i = 1
        while (i <= 60) {
            val from = afterDayStart + i * Dates.DAY_MS
            val to = from + Dates.DAY_MS
            if (sessions.any { it.start >= from && it.start < to }) return from
            i++
        }
        return null
    }

    private fun daySessions(sessions: List<Session>, dayStart: Long): List<Session> =
        sessions.filter { it.start >= dayStart && it.start < dayStart + Dates.DAY_MS }.sortedBy { it.start }

    /**
     * 现在标线：倒计时口径与小程序一致
     *   ① 有进行中 → 取最先结束的那节：「距下课 X」/「即将下课」
     *   ② 否则取最近未开始的一节：「距下节课 X」/「即将上课」
     *   ③ 都没有 → 只显示「现在 HH:MM」
     */
    private fun nowLineOf(cards: List<Session>, now: Long): WidgetState.NowLine {
        val live = cards.filter { !it.allDay && it.isLive(now) }.minByOrNull { it.end }
        val hint: String
        var ending = false
        // 与小程序 countdownOf 一致，全天事件没有进度，手动日程用「开始 / 结束」。
        val minute = now / 60_000L
        if (live != null) {
            val left = live.end / 60_000L - minute
            val word = if (live.kind == Kind.SCHEDULE) "结束" else "下课"
            hint = if (left < 1) "即将$word" else "距$word " + Countdown.text(left)
            ending = true
        } else {
            val next = cards.filter { !it.allDay && it.start > now }.minByOrNull { it.start }
            val manual = next?.kind == Kind.SCHEDULE
            val left = (next?.start ?: now) / 60_000L - minute
            hint = when {
                next == null -> ""
                left < 1 -> if (manual) "即将开始" else "即将上课"
                else -> (if (manual) "距下一项日程 " else "距下节课 ") + Countdown.text(left)
            }
        }
        return WidgetState.NowLine(hint = hint, ending = ending, timeText = "现在 " + Dates.format(now, "HH:mm"))
    }

    private fun rowOf(s: Session, now: Long, dayLabel: String, dayWeek: String): WidgetState.Row {
        val live = !s.allDay && s.isLive(now)
        val past = s.isOver(now)
        val startMinute = s.start / 60_000L
        val duration = s.end / 60_000L - startMinute
        val livePct = if (live && duration > 0) {
            ((now / 60_000L - startMinute) * 100.0 / duration).roundToInt().coerceIn(0, 100)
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
            sourceLabel = s.kind.label,
            dayLabel = dayLabel,
            dayWeek = dayWeek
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

    /** 「12月9日 | 周三」（与 .sec-hd 的「日期 | 周几」同一形态） */
    private fun dayLabelOf(millis: Long): String =
        Dates.format(millis, "M月d日") + " | " + Dates.format(millis, "EEE")

    private fun weekTextOf(semester: Semester, dayStart: Long): String {
        val week = semester.weekOf(dayStart)
        return if (week > 0) "第" + week + "周" else ""
    }
}