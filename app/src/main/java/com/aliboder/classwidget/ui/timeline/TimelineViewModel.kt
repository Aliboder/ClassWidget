package com.aliboder.classwidget.ui.timeline

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.TimetableStore
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * 首页状态计算：读课表 → 算出「Hero + 按天分段的课程行」。
 *
 * 口径：与小程序时间线（components/views/timeline）一致 ——
 *   每段一个日期段头、今天段里插一条「现在」标线、卡片带状态标 + 来源标。
 * ⚠️ 无 Android 类型（时间格式化走 Dates），build() 是纯入口，可 JVM 单测。
 */
class TimelineViewModel(private val store: TimetableStore) {

    fun load(now: Long): TimelineUiState = build(store.load(), now)

    companion object {

        /** 列表往后看几天 */
        private const val DAYS_AHEAD = 14

        /** 纯入口：页面与单测共用（store 只负责把数据读出来） */
        @JvmStatic
        fun build(timetable: Timetable, now: Long, showPast: Boolean = false): TimelineUiState {
            val all = timetable.sessions
            val semester = Semester(timetable.semesterStart, timetable.weeks)
            if (all.isEmpty()) {
                return TimelineUiState(
                    subtitle = subtitleOf(semester, now),
                    empty = TimelineUiState.Empty(
                        "还没有导入课表",
                        "用小程序「导出日历」里的 6 位配对码导入，或直接选择一个 .ics 文件。",
                        true
                    )
                )
            }

            val todayStart = Dates.startOfDay(now)
            val todayEnd = todayStart + Dates.DAY_MS
            val today = all.filter { it.start in todayStart until todayEnd }.sortedBy { it.start }
            val hero = heroOf(today, all, now)
            val rows = ArrayList<TimelineUiState.Row>()
            rows.add(TimelineUiState.Row.HeroRow(hero))
            rows.addAll(rowsOf(all, now, todayStart, showPast, semester))

            return TimelineUiState(
                subtitle = subtitleOf(semester, now),
                hero = hero,
                rows = rows
            )
        }

        private fun subtitleOf(semester: Semester, now: Long): String {
            val week = semester.weekOf(now)
            return if (week > 0) "第 " + week + " 周" else ""
        }

        // 全天事项只进列表，避免它遮住正在上课的科目。重叠时和「现在」线选同一项。
        private fun current(sessions: List<Session>, now: Long): Session? =
            sessions.filter { !it.allDay && it.isLive(now) }.minByOrNull { it.end }

        private fun heroOf(today: List<Session>, all: List<Session>, now: Long): TimelineUiState.Hero {
            val live = current(today, now)
            val upcoming = all.asSequence().filter { !it.allDay && it.start > now }.sortedBy { it.start }.take(2).toList()
            val focus = live ?: upcoming.firstOrNull { it.start < Dates.startOfDay(now) + Dates.DAY_MS }
            val next = upcoming.getOrNull(if (live == null && focus != null) 1 else 0)
            val label = when {
                focus == null -> "今日安排"
                live != null -> when (live.kind) {
                    Kind.COURSE -> "正在上课"
                    Kind.EXAM -> "正在考试"
                    Kind.SCHEDULE -> "日程进行中"
                }
                else -> nextLabel(focus)
            }
            val finished = today.any { !it.allDay && it.isOver(now) }
            val title = focus?.title ?: when {
                finished -> "今天的安排已结束"
                today.isNotEmpty() -> "今天只有全天日程"
                else -> "今天没有课"
            }
            val detail = if (focus != null) {
                listOf(focus.place, focus.teacher).filter { it.isNotBlank() }.joinToString("  ·  ")
            } else if (today.isNotEmpty() && !finished) today.first().title else ""
            val remaining = (live?.end ?: focus?.start ?: now) / 60_000 - now / 60_000
            return TimelineUiState.Hero(
                label = label, title = title, detail = detail,
                time = if (focus == null) "" else Dates.format(focus.start, "HH:mm") + " – " + Dates.format(focus.end, "HH:mm"),
                minutes = if (focus == null) "" else if (remaining < 1) "<1" else remaining.toString(),
                countdown = when {
                    focus == null -> ""
                    focus.kind != Kind.COURSE -> if (live != null) "分钟后结束" else "分钟后开始"
                    live != null -> "分钟后下课"
                    else -> "分钟后上课"
                },
                progress = live?.let { progressOf(it, now) } ?: -1,
                nextLabel = when {
                    next == null -> ""
                    focus != null && live == null -> "随后"
                    else -> nextLabel(next)
                },
                nextTitle = next?.let { listOf(it.title, it.place).filter(String::isNotBlank).joinToString(" · ") }.orEmpty(),
                nextTime = next?.let {
                    val day = dayLabel(it.start, now)
                    (if (day == "今天") "" else "$day ") + Dates.format(it.start, "HH:mm")
                }.orEmpty()
            )
        }

        private fun nextLabel(s: Session) = when (s.kind) {
            Kind.COURSE -> "下一节"
            Kind.EXAM -> "下场考试"
            Kind.SCHEDULE -> "下个日程"
        }

        private fun rowsOf(all: List<Session>, now: Long, todayStart: Long,
                           showPast: Boolean, semester: Semester): List<TimelineUiState.Row> {
            val rows = ArrayList<TimelineUiState.Row>()

            // 小程序普通时间线统计 [开学日, 今天) 的自然日，空课日也算，跨夏令时不能用毫秒数整除。
            val zone = ZoneId.systemDefault()
            fun dateOf(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
            val termStart = Dates.parseDay(semester.startDay)
                ?: Dates.mondayOf(all.minOf { it.start })
            val from = dateOf(termStart)
            val today = dateOf(todayStart)
            val count = ChronoUnit.DAYS.between(from, today).toInt()
            if (count > 0) {
                rows.add(TimelineUiState.Row.Past(count, showPast, if (showPast) "收起过去" else "过去 $count 天"))
                if (showPast) {
                    // 只在展开后按日分组。与小程序展开窗口一致，避免异常学期起点生成巨量空行。
                    val history = all.asSequence().filter { it.start in termStart until todayStart }
                        .sortedBy { it.start }.groupBy { dateOf(it.start) }
                    for (offset in minOf(count, 999) downTo 1) {
                        val date = today.minusDays(offset.toLong())
                        val day = history[date].orEmpty()
                        rows.add(dayRow(date.atStartOfDay(zone).toInstant().toEpochMilli(), day.size, todayStart, semester))
                        for (s in day) rows.add(courseRow(s, now))
                    }
                }
            }

            for (offset in 0 until DAYS_AHEAD) {
                val dayStart = todayStart + offset * Dates.DAY_MS
                val day = daySessions(all, dayStart)
                if (day.isEmpty()) continue
                rows.add(dayRow(dayStart, day.size, todayStart, semester))
                val isToday = dayStart == todayStart
                var nowInserted = false
                for (s in day) {
                    if (isToday && !nowInserted && !s.allDay && s.end > now) {
                        rows.add(nowRow(day, now))
                        nowInserted = true
                    }
                    rows.add(courseRow(s, now))
                }
                if (isToday && !nowInserted) rows.add(nowRow(day, now))
            }
            return rows
        }

        private fun daySessions(all: List<Session>, dayStart: Long): List<Session> =
            all.filter { it.start >= dayStart && it.start < dayStart + Dates.DAY_MS }.sortedBy { it.start }

        private fun dayRow(
            dayStart: Long,
            count: Int,
            todayStart: Long,
            semester: Semester
        ): TimelineUiState.Row.Day {
            val week = semester.weekOf(dayStart)
            return TimelineUiState.Row.Day(
                key = Dates.dayKey(dayStart),
                dateLabel = Dates.format(dayStart, "M月d日"),
                weekday = Dates.format(dayStart, "EEE"),
                week = if (week > 0) "第" + week + "周" else "",
                isToday = dayStart == todayStart,
                count = count
            )
        }

        /** 现在标线：倒计时口径与小程序 .now 一致 */
        private fun nowRow(today: List<Session>, now: Long): TimelineUiState.Row.Now {
            val live = current(today, now)
            val event = live ?: today.firstOrNull { !it.allDay && it.start > now }
            val strong = live != null
            val hint = if (event == null) "" else {
                val left = (live?.end ?: event.start) / 60_000L - now / 60_000L
                val action = when {
                    !strong && event.kind == Kind.SCHEDULE && left > 0 -> "下一项日程"
                    event.kind != Kind.COURSE -> if (strong) "结束" else "开始"
                    strong -> "下课"
                    left < 1 -> "上课"
                    else -> "下节课"
                }
                if (left < 1) "即将$action" else "距$action " + Countdown.text(left)
            }
            return TimelineUiState.Row.Now(
                hint = hint,
                strong = strong,
                timeText = "现在 " + Dates.format(now, "HH:mm")
            )
        }

        private fun progressOf(s: Session, now: Long): Int {
            val start = s.start / 60_000
            val duration = s.end / 60_000 - start
            if (!s.isLive(now) || duration <= 0) return -1
            return ((now / 60_000 - start) * 100.0 / duration).roundToInt().coerceIn(0, 100)
        }

        private fun courseRow(s: Session, now: Long): TimelineUiState.Row.Course {
            val live = !s.allDay && s.isLive(now)
            val past = s.isOver(now)
            return TimelineUiState.Row.Course(
                id = s.id,
                seed = if (s.kind == Kind.EXAM) "__exam__" else s.color.ifEmpty { s.seed() },
                startText = if (s.allDay) "全天" else Dates.format(s.start, "HH:mm"),
                endText = if (s.allDay || s.end <= s.start) "" else Dates.format(s.end, "HH:mm"),
                title = s.title,
                place = s.place,
                teacher = s.teacher,
                kind = s.kind,
                statusLabel = when {
                    live -> "进行"
                    past -> "结束"
                    else -> ""
                },
                sourceLabel = s.kind.label,
                live = live,
                exam = s.kind == Kind.EXAM,
                past = past,
                progress = if (live) progressOf(s, now) else -1
            )
        }

        private fun dayLabel(millis: Long, now: Long): String {
            val todayStart = Dates.startOfDay(now)
            val diff = ((Dates.startOfDay(millis) - todayStart) / Dates.DAY_MS).toInt()
            return when (diff) {
                0 -> "今天"
                1 -> "明天"
                2 -> "后天"
                else -> Dates.format(millis, "M月d日")
            }
        }
    }
}
