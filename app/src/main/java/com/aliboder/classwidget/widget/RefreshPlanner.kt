package com.aliboder.classwidget.widget

import com.aliboder.classwidget.core.model.Session
import com.aliboder.classwidget.core.time.Dates

/**
 * 下一次「需要重画」的时刻（纯函数）。
 * 有了 Chronometer 自走倒计时，就不再需要每分钟唤醒：只在
 *   ① 某节课开始 / 结束；② 次日零点（换天）；③ 课程数据变了（调用方直接刷）—— 三个时点重画。
 */
object RefreshPlanner {

    /** 最短间隔：避免闹钟立刻又响（系统会把 < 30s 的闹钟挤在一起） */
    private const val MIN_GAP_MS = 30_000L

    fun nextRefreshAt(sessions: List<Session>, now: Long): Long {
        // 有课进行中 → 每分钟刷一次（倒计时文案靠它走；只在"上课期间"唤醒，夜里不打扰）
        val live = sessions.any { it.start <= now && now < it.end }
        if (live) return now + 60_000L
        // 次日 00:00:30 —— 跨天后表头日期 / 今日列都要换
        var next = Dates.startOfDay(now) + Dates.DAY_MS + 30_000L
        for (s in sessions) {
            if (s.start > now && s.start < next) next = s.start
            if (s.end > now && s.end < next) next = s.end
        }
        if (next - now < MIN_GAP_MS) next = now + MIN_GAP_MS
        return next
    }
}
