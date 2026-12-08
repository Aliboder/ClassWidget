package com.aliboder.classwidget.widget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.CoursePalette

/**
 * 组件状态的**纯函数**（无 android.*）：给定课表 + 时刻 + 尺寸 + 样式，算出该显示什么。
 * ⚠️ 这是旧版 468 行 Provider 里所有业务判断的新家，改动必须先在这里补断言（见 unit test）。
 */
object WidgetStateBuilder {

    fun build(
        sessions: List<Session>,
        nowWall: Long,
        nowElapsed: Long,
        heightDp: Int,
        style: Style,
        semester: Semester,
        dotColors: (String) -> Int
    ): WidgetState {
        val todayStart = Dates.startOfDay(nowWall)
        val todayEnd = todayStart + Dates.DAY_MS
        val today = sessions.filter { it.start >= todayStart && it.start < todayEnd }.sortedBy { it.start }
        val rowsCapacity = WidgetSizing.rowsFor(heightDp, style)
        val todayCount = today.size

        val live = today.firstOrNull { it.isLive(nowWall) }
        val next = sessions.filter { it.start > nowWall }.minByOrNull { it.start }
        val nextTomorrow = next?.takeIf { it.start >= todayEnd }

        val countdown = countdownOf(live, next, nowWall, nowElapsed, todayEnd)

        // 规则：
        //   · 今天还有没上完的课 → 列出今天全部（已上完的淡显，给一天完整上下文）
        //   · 今天已经上完 / 今天没课 → 只有开了「未来课程」才往后接，否则进空态（单焦点：不留一排灰块）
        val todayRemaining = today.filter { it.end > nowWall }
        val picked = ArrayList<WidgetState.Row>()
        if (today.isNotEmpty() && todayRemaining.isNotEmpty()) {
            today.forEach { s -> picked.add(rowOf(s, nowWall, "", dotColors)) }
            if (style.upcoming) fillNextDays(picked, sessions, nowWall, todayEnd, rowsCapacity, dotColors)
        } else if (style.upcoming) {
            fillNextDays(picked, sessions, nowWall, todayEnd, rowsCapacity, dotColors)
        }

        val rows = picked.take(rowsCapacity)
        val empty = rows.isEmpty()

        val emptyTitle: String
        val emptySub: String
        when {
            sessions.isEmpty() -> {
                emptyTitle = "还没有导入课表"
                emptySub = "点开 App → 输入配对码，或选择 .ics 文件"
            }
            todayCount == 0 -> {
                emptyTitle = "今天没有课"
                emptySub = next?.let { "下一节 " + whenDayLabel(it.start, todayStart) + " " + hhmm(it.start) + " " + it.title } ?: "本学期没有更多课了"
            }
            else -> {
                emptyTitle = "今天的课上完了"
                emptySub = nextTomorrow?.let { "下一节 " + whenDayLabel(it.start, todayStart) + " " + hhmm(it.start) + " " + it.title } ?: ""
            }
        }

        val showFooter = WidgetSizing.showFooter(heightDp) && rows.isNotEmpty()
        val week = semester.weekOf(nowWall)
        val footerLeft = if (week > 0) "第 " + week + " 周 · 今天 " + todayCount + " 节" else "今天 " + todayCount + " 节"
        val footerRight = nextTomorrow?.let { whenDayLabel(it.start, todayStart) + " " + hhmm(it.start) + " " + shortTitle(it.title) } ?: ""

        return WidgetState(
            dateText = Dates.format(nowWall, "M月d日"),
            weekdayText = Dates.format(nowWall, "EEE"),
            metaText = if (countdown == null) footerLeft else "",
            countdown = countdown,
            rows = rows,
            emptyTitle = if (empty) emptyTitle else "",
            emptySub = if (empty) emptySub else "",
            footerLeft = footerLeft,
            footerRight = footerRight,
            fontScale = WidgetSizing.fontScale(heightDp, style.fontPercent),
            showFooter = showFooter,
            compact = WidgetSizing.compact(heightDp)
        )
    }

    /** 倒计时只在「进行中」或「今天还有下一节」时用 Chronometer，否则用静态文案 */
    private fun countdownOf(live: Session?, next: Session?, nowWall: Long, nowElapsed: Long,
                            todayEnd: Long): WidgetState.Countdown? {
        if (live != null) {
            val left = live.end - nowWall
            if (left > 0) return WidgetState.Countdown(nowElapsed + left, "距下课 %s", true)
        }
        if (next != null && next.start < todayEnd) {
            val left = next.start - nowWall
            if (left > 0) return WidgetState.Countdown(nowElapsed + left, "距上课 %s", false)
        }
        return null
    }

    private fun fillNextDays(out: MutableList<WidgetState.Row>, sessions: List<Session>, nowWall: Long,
                             todayEnd: Long, capacity: Int, dotColors: (String) -> Int) {
        var day = todayEnd
        var guard = 0
        while (out.size < capacity && guard < 7) {
            val from = day
            val to = day + Dates.DAY_MS
            sessions.filter { it.start >= from && it.start < to }.sortedBy { it.start }.forEach { s ->
                if (out.size < capacity) out.add(rowOf(s, nowWall, whenDayLabel(from, Dates.startOfDay(nowWall)), dotColors))
            }
            day = to
            guard++
        }
    }

    private fun rowOf(s: Session, nowWall: Long, dayPrefix: String, dotColors: (String) -> Int): WidgetState.Row {
        val sub = buildString {
            if (dayPrefix.isNotEmpty()) append(dayPrefix)
            if (s.place.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(s.place)
            }
            if (s.teacher.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(s.teacher)
            }
            if (s.kind == Kind.EXAM) {
                if (isNotEmpty()) append(" · ")
                append("考试")
            }
        }
        val dotColor = if (s.kind == Kind.EXAM) dotColors("__exam__") else dotColors(s.seed())
        return WidgetState.Row(
            id = s.id,
            startText = if (s.allDay) "全天" else hhmm(s.start),
            endText = if (s.allDay || s.end <= s.start) "" else hhmm(s.end),
            title = s.title,
            sub = sub,
            dotColor = dotColor,
            live = s.isLive(nowWall),
            dim = s.isOver(nowWall),
            progress = Countdown.percent(s, nowWall)
        )
    }

    private fun whenDayLabel(millis: Long, todayStart: Long): String {
        val diff = ((Dates.startOfDay(millis) - todayStart) / Dates.DAY_MS).toInt()
        return when (diff) {
            0 -> "今天"
            1 -> "明天"
            2 -> "后天"
            else -> if (diff > 2) (diff.toString() + " 天后") else Dates.format(millis, "M月d日")
        }
    }

    private fun hhmm(millis: Long): String = Dates.format(millis, "HH:mm")

    private fun shortTitle(t: String): String = if (t.length > 8) t.substring(0, 8) + "…" else t
}
