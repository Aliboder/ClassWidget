package com.aliboder.classwidget.ui.timeline

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.TimetableStore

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
            val live = today.firstOrNull { it.isLive(now) }
            val next = all.filter { it.start > now }.minByOrNull { it.start }
            val done = today.count { it.isOver(now) }

            val hero = heroOf(today, live, next, now, done)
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

        private fun heroOf(today: List<Session>, live: Session?, next: Session?, now: Long,
                           done: Int): TimelineUiState.Hero {
            val todayEnd = Dates.startOfDay(now) + Dates.DAY_MS
            val meta = buildString {
                if (today.isNotEmpty()) {
                    append("共 "); append(today.size); append(" 节")
                    if (done > 0) { append(" · 已上 "); append(done); append(" 节") }
                } else {
                    append("今天没有课")
                }
            }
            val num: String
            val unit: String
            var progress = -1
            if (live != null) {
                num = ((live.end - now) / 60000L).toString()
                unit = "分钟到下课"
                progress = Countdown.percent(live, now)
            } else if (next != null && next.start < todayEnd) {
                num = ((next.start - now) / 60000L).toString()
                unit = "分钟到上课"
            } else {
                num = "—"
                unit = if (next != null) "下节在" + dayLabel(next.start, now) else "今天没有课"
            }
            val nextLine = when {
                live != null -> "进行中 · " + live.title + subOf(live.place, live.teacher)
                next != null -> "下一节 " + Dates.format(next.start, "HH:mm") + " · " + next.title + subOf(next.place, "")
                else -> ""
            }
            return TimelineUiState.Hero(
                dateText = Dates.format(now, "M月d日"),
                weekday = Dates.format(now, "EEE"),
                meta = meta,
                num = num,
                unit = unit,
                nextLine = nextLine,
                progress = progress
            )
        }

        private fun rowsOf(all: List<Session>, now: Long, todayStart: Long,
                           showPast: Boolean, semester: Semester): List<TimelineUiState.Row> {
            val rows = ArrayList<TimelineUiState.Row>()

            // 历史范围口径（与小程序一致）：从学期开始日到今天
            val semesterStartDay = Dates.parseDay(semester.startDay)?.let { Dates.startOfDay(it) }
            val earliestCourse = all.minOfOrNull { it.start }?.let { Dates.startOfDay(it) }
            val from = semesterStartDay ?: earliestCourse ?: todayStart
            val span = ((todayStart - from) / Dates.DAY_MS).toInt()
            val pastDays = ArrayList<Pair<Long, List<Session>>>()
            for (offset in 1..span.coerceAtLeast(0)) {
                val dayFrom = todayStart - offset * Dates.DAY_MS
                val day = daySessions(all, dayFrom)
                if (day.isNotEmpty()) pastDays.add(dayFrom to day)
            }
            if (pastDays.isNotEmpty()) {
                val n = pastDays.size
                rows.add(TimelineUiState.Row.Past(n, showPast, if (showPast) "收起历史" else "过去 " + n + " 天"))
                if (showPast) {
                    for (i in pastDays.indices.reversed()) {
                        val (dayStart, day) = pastDays[i]
                        rows.add(dayRow(dayStart, day.size, todayStart, semester))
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
                    if (isToday && !nowInserted && s.end > now) {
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
            val live = today.filter { it.isLive(now) }.minByOrNull { it.end }
            var strong = false
            val hint: String
            if (live != null) {
                val left = (live.end - now) / 60000L
                hint = if (left < 1) "即将下课" else "距下课 " + Countdown.text(left)
                strong = true
            } else {
                val next = today.filter { it.start > now }.minByOrNull { it.start }
                hint = when {
                    next == null -> ""
                    (next.start - now) / 60000L < 1 -> "即将上课"
                    else -> "距下节课 " + Countdown.text((next.start - now) / 60000L)
                }
            }
            return TimelineUiState.Row.Now(
                hint = hint,
                strong = strong,
                timeText = "现在 " + Dates.format(now, "HH:mm")
            )
        }

        private fun courseRow(s: Session, now: Long): TimelineUiState.Row.Course {
            val live = s.isLive(now)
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
                progress = if (live) Countdown.percent(s, now) else -1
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

        private fun subOf(place: String, teacher: String): String {
            val parts = listOfNotNull(
                place.takeIf { it.isNotEmpty() },
                teacher.takeIf { it.isNotEmpty() }
            )
            return if (parts.isEmpty()) "" else " · " + parts.joinToString(" · ")
        }
    }
}
