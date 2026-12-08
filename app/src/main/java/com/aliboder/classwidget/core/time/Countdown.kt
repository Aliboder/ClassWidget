package com.aliboder.classwidget.core.time

import com.aliboder.classwidget.core.model.Session

/**
 * 「距下课 43 分钟 / 距上课 25 分钟」——与小程序 utils/timeline.countdownOf 同口径：
 * ① 有进行中的取最先结束的那节；② 否则取最近未开始的一节；③ 都没有 → 空串。
 */
object Countdown {

    fun hint(sessions: List<Session>, now: Long): String {
        val live = sessions.filter { it.isLive(now) }.minByOrNull { it.end }
        if (live != null) {
            val left = (live.end - now) / 60000L
            return if (left < 1) "即将下课" else "距下课 " + text(left)
        }
        val next = sessions.filter { it.start > now }.minByOrNull { it.start }
        if (next != null) {
            val left = (next.start - now) / 60000L
            return if (left < 1) "即将上课" else "距上课 " + text(left)
        }
        return ""
    }

    /** < 60 分钟写分钟，否则「x 时 y 分」（与小程序一致） */
    fun text(minutes: Long): String {
        if (minutes < 60) return "$minutes 分钟"
        val h = minutes / 60
        val r = minutes % 60
        return if (r > 0) "$h 时 $r 分" else "$h 时"
    }

    /** 进行中百分比（0..100）；非进行中返回 -1 */
    fun percent(session: Session, now: Long): Int {
        if (!session.isLive(now) || session.end <= session.start) return -1
        val p = ((now - session.start) * 100.0 / (session.end - session.start)).toInt()
        return p.coerceIn(0, 100)
    }
}
