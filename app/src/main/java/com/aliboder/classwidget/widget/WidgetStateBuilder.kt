package com.aliboder.classwidget.widget

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.core.model.Semester
import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Countdown
import com.aliboder.classwidget.core.time.Dates
import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.CoursePalette

/**
 * 组件状态的**纯函数**（无 android.*）：给定课表 + 时刻 + 尺寸 + 样式，算出该显示什么。
 * ⚠️ 这是旧版 468 行 Provider 里所有业务判断的新家，改动必须先在这里补断言（见 unit test）。
 */
object WidgetStateBuilder {

    fun build(
        sessions: List<Session>,
        nowWall: Long,
        widthDp: Int,
        heightDp: Int,
        style: Style,
        semester: Semester,
        dotColors: (String) -> Int,
        textScale: Float = 1f
    ): WidgetState {
        val todayStart = Dates.startOfDay(nowWall)
        val todayEnd = todayStart + Dates.DAY_MS
        val today = sessions.filter { it.start >= todayStart && it.start < todayEnd }.sortedBy { it.start }
        // 缩放基准：优先用「用户校准过的宽度」（桌面少报时唯一能对齐比例的办法）
        val baseWidth = if (style.sizeOverrideW > 0) style.sizeOverrideW else widthDp
        val plan = WidgetSizing.plan(baseWidth, heightDp, style, textScale)
        val week = semester.weekOf(nowWall)
        val weekText = if (week > 0) "第 " + week + " 周" else ""
        val rowsCapacity = plan.rows
        val todayCount = today.size

        val live = today.firstOrNull { it.isLive(nowWall) }
        val next = sessions.filter { it.start > nowWall }.minByOrNull { it.start }
        val nextTomorrow = next?.takeIf { it.start >= todayEnd }

        val countdown = countdownOf(live, next, nowWall, todayEnd)

        // 规则（2026-12-08 用户定稿）：
        //   · **已结束的课不显示**（桌面组件只回答「接下来上什么」）；
        //   · 进行中 + 今天未开始的课 → 列出；
        //   · 今天没剩课 → 只有开了「未来课程」才往后接，否则进空态。
        val todayUpcoming = today.filter { it.end > nowWall }
        val picked = ArrayList<WidgetState.Row>()
        if (todayUpcoming.isNotEmpty()) {
            todayUpcoming.forEach { s -> picked.add(rowOf(s, nowWall, "", dotColors)) }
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

        val showFooter = plan.showFooter && rows.isNotEmpty()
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
            fontScale = plan.scale,
            cardHeightDp = plan.cardHeightDp,
            cardWidthDp = (widthDp - plan.padDp * 2).coerceAtLeast(80),
            gapDp = plan.gapDp,
            padDp = plan.padDp,
            headerScale = plan.headerScale,
            weekText = weekText,
            showFooter = showFooter,
            compact = plan.scale < 0.95f
        )
    }

    /** 倒计时只在「进行中」或「今天还有下一节」时显示；文案由闹钟按时重算 */
    private fun countdownOf(live: Session?, next: Session?, nowWall: Long,
                            todayEnd: Long): WidgetState.Countdown? {
        if (live != null) {
            val left = live.end - nowWall
            if (left > 0) return WidgetState.Countdown("距下课 " + Countdown.text(left / 60000L), true)
        }
        if (next != null && next.start < todayEnd) {
            val left = next.start - nowWall
            if (left > 0) return WidgetState.Countdown("距上课 " + Countdown.text(left / 60000L), false)
        }
        return null
    }

    private fun fillNextDays(out: MutableList<WidgetState.Row>, sessions: List<Session>, nowWall: Long,
                             todayEnd: Long, capacity: Int, dotColors: (String) -> Int) {
        var day = todayEnd
        var guard = 0
        while (out.size < capacity && guard < 60) {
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
        // 未来几天的课：把「明天 / 后天」并入地点行，省一个视图
        val place = if (dayPrefix.isEmpty()) s.place
                    else if (s.place.isEmpty()) dayPrefix
                    else dayPrefix + " · " + s.place
        // 小程序下发的颜色优先；没有则回落课名哈希
        val barColor = if (s.kind == Kind.EXAM) dotColors("__exam__") else dotColors(s.color.ifEmpty { s.seed() })
        return WidgetState.Row(
            id = s.id,
            startText = if (s.allDay) "全天" else hhmm(s.start),
            endText = if (s.allDay || s.end <= s.start) "" else hhmm(s.end),
            title = s.title,
            place = place,
            teacher = s.teacher,
            kindLabel = s.kind.label,
            statusLabel = when {
                s.isLive(nowWall) -> "进行"
                s.isOver(nowWall) -> "结束"
                else -> ""
            },
            barColor = barColor,
            live = s.isLive(nowWall),
            dim = s.isOver(nowWall)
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
