package com.aliboder.classwidget.ui.timeline

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.model.Timetable
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.TimetableStore

/**
 * 首页状态计算：读课表 → 算出「Hero + 按天分组的课程行」。
 * ⚠️ 无 Android 类型（时间格式化走 Dates），可以直接 JVM 单测：[build] 是纯入口。
 */
class TimelineViewModel(private val store: TimetableStore) {

    fun load(now: Long): TimelineUiState = build(store.load(), now)

    companion object {

        /** 列表往后看几天 */
        private const val DAYS_AHEAD = 14
        /** 历史回看天数（小程序口径 28 天） */
        private const val PAST_DAYS = 28

        /** 纯入口：页面与单测共用（store 只负责把数据读出来） */
        @JvmStatic
        fun build(timetable: Timetable, now: Long, showPast: Boolean = false): TimelineUiState {
            val all = timetable.sessions
            if (all.isEmpty()) {
                return TimelineUiState(
                    subtitle = subtitleOf(timetable.semesterStart, timetable.weeks, now),
                    empty = TimelineUiState.Empty(
                        "还没有导入课表",
                        "用小程序「导出日历」里的 6 位配对码导入，\n或直接选择一个 .ics 文件。",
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
            rows.addAll(rowsOf(all, now, todayStart, showPast, timetable.semesterStart))

            return TimelineUiState(
                subtitle = subtitleOf(timetable.semesterStart, timetable.weeks, now),
                hero = hero,
                rows = rows
            )
        }

        private fun subtitleOf(semesterStart: String, weeks: Int, now: Long): String {
            val week = Semester(semesterStart, weeks).weekOf(now)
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
                           showPast: Boolean, semesterStart: String): List<TimelineUiState.Row> {
            val rows = ArrayList<TimelineUiState.Row>()

            // 历史范围口径（与小程序一致）：**从学期开始日到今天**，不是「最早一节课」。
            // 以前按最早一节课算会少算开学到第一节之间的天数（App 70 天 vs 小程序 99 天的差异来源）。
            val semesterStartDay = Dates.parseDay(semesterStart)?.let { Dates.startOfDay(it) }
            val earliestCourse = all.minOfOrNull { it.start }?.let { Dates.startOfDay(it) }
            val from = semesterStartDay ?: earliestCourse ?: todayStart
            val span = ((todayStart - from) / Dates.DAY_MS).toInt()
            val pastDays = ArrayList<Pair<Long, List<Session>>>()
            for (offset in 1..span.coerceAtLeast(0)) {
                val dayFrom = todayStart - offset * Dates.DAY_MS
                val to = dayFrom + Dates.DAY_MS
                val day = all.filter { it.start in dayFrom until to }.sortedBy { it.start }
                if (day.isNotEmpty()) pastDays.add(dayFrom to day)
            }
            if (pastDays.isNotEmpty()) {
                val n = pastDays.size
                rows.add(TimelineUiState.Row.Past(n, showPast, if (showPast) "收起历史" else "过去 " + n + " 天"))
                if (showPast) {
                    for (i in pastDays.indices.reversed()) {
                        val (from, day) = pastDays[i]
                        rows.add(TimelineUiState.Row.Day(Dates.dayKey(from), dayTitle(from, todayStart), day.size))
                        for (s in day) rows.add(courseRow(s, now, true))
                    }
                }
            }
            for (offset in 0 until DAYS_AHEAD) {
                val from = todayStart + offset * Dates.DAY_MS
                val to = from + Dates.DAY_MS
                val day = all.filter { it.start in from until to }.sortedBy { it.start }
                if (day.isEmpty()) continue
                rows.add(TimelineUiState.Row.Day(Dates.dayKey(from), dayTitle(from, todayStart), day.size))
                for (s in day) rows.add(courseRow(s, now))
            }
            return rows
        }

        private fun courseRow(s: Session, now: Long, past: Boolean = false): TimelineUiState.Row.Course {
            val tag: String
            val tagStyle: TimelineUiState.TagStyle
            when {
                s.isLive(now) -> { tag = "进行中"; tagStyle = TimelineUiState.TagStyle.LIVE }
                s.kind == Kind.EXAM -> { tag = "考试"; tagStyle = TimelineUiState.TagStyle.EXAM }
                s.isOver(now) -> { tag = "已结束"; tagStyle = TimelineUiState.TagStyle.MUTE }
                else -> { tag = s.kind.label; tagStyle = TimelineUiState.TagStyle.MUTE }
            }
            return TimelineUiState.Row.Course(
                id = s.id,
                seed = if (s.kind == Kind.EXAM) "__exam__" else s.color.ifEmpty { s.seed() },
                startText = if (s.allDay) "全天" else Dates.format(s.start, "HH:mm"),
                endText = if (s.allDay || s.end <= s.start) "" else Dates.format(s.end, "HH:mm"),
                title = s.title,
                sub = listOfNotNull(
                    s.place.takeIf { it.isNotEmpty() },
                    s.teacher.takeIf { it.isNotEmpty() }
                ).joinToString(" · "),
                tag = tag,
                tagStyle = tagStyle,
                live = s.isLive(now),
                dim = past || s.isOver(now),
                progress = Countdown.percent(s, now)
            )
        }

        private fun dayTitle(dayStart: Long, todayStart: Long): String {
            val diff = ((dayStart - todayStart) / Dates.DAY_MS).toInt()
            return when (diff) {
                0 -> "今天"
                1 -> "明天"
                2 -> "后天"
                else -> Dates.format(dayStart, "M月d日") + " " + Dates.format(dayStart, "EEE")
            }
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
