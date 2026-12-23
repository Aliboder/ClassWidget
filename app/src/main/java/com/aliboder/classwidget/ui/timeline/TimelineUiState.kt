package com.aliboder.classwidget.ui.timeline

import com.aliboder.classwidget.core.model.Kind

/**
 * 首页要显示的东西（纯数据，无 Android 类型 → 可 JVM 单测）。
 *
 * 口径与桌面组件、小程序时间线一致：
 *   日期段头（日期 | 周几 ……… 第N周）→ 现在标线（● ── 胶囊 现在 HH:MM）→ 课程卡
 */
data class TimelineUiState(
    val subtitle: String = "",
    val hero: Hero = Hero(),
    val rows: List<Row> = emptyList(),
    val empty: Empty? = null
) {
    data class Hero(
        val label: String = "",
        val title: String = "",
        val detail: String = "",
        val time: String = "",
        val minutes: String = "",
        val countdown: String = "",
        val progress: Int = -1,
        val nextLabel: String = "",
        val nextTitle: String = "",
        val nextTime: String = ""
    )

    /** 列表中的五类行 */
    sealed class Row {
        data class HeroRow(val hero: Hero) : Row()

        /** 日期段头：12月8日 | 周二 ……… 第2周（今天走主色） */
        data class Day(
            val key: String,
            val dateLabel: String,
            val weekday: String,
            val week: String,
            val isToday: Boolean,
            val count: Int
        ) : Row()

        /** 「过去 N 天」折叠开关行 */
        data class Past(val count: Int, val expanded: Boolean, val label: String) : Row()

        /** 现在标线：圆点 + 细线 + 倒计时胶囊 + 现在 HH:MM */
        data class Now(val hint: String, val strong: Boolean, val timeText: String) : Row()

        data class Course(
            val id: String,
            val seed: String,
            val startText: String,
            val endText: String,
            val title: String,
            val place: String,
            val teacher: String,
            val kind: Kind,
            /** 状态标：进行 / 结束；空串 = 不显示 */
            val statusLabel: String,
            /** 来源标：课程 / 考试 / 日程 */
            val sourceLabel: String,
            val live: Boolean,
            val exam: Boolean,
            val past: Boolean,
            val progress: Int
        ) : Row()
    }

    /** 空态：未导入时给两个动作按钮 */
    data class Empty(val title: String, val sub: String, val actions: Boolean)

    fun isEmpty(): Boolean = rows.isEmpty()
}
