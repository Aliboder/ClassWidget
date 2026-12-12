package com.aliboder.classwidget.widget2.model

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.widget2.spec.WidgetMetrics

/**
 * 组件的「可渲染状态」：不可变纯数据，不含任何 android.* 类型。
 *
 * ⚠️ 结构照抄小程序时间线的**一个日期段**：
 *   [段头] 12月8日 | 周二 ……… 第12周
 *   [现在标线] ● ── [距下节课 38 分钟] 现在 7:51
 *   [课程卡] × N
 *  ——「等比例放缩」指的就是把这一段按 s 缩到桌面格子大小。
 */
data class WidgetState(
    val dateText: String,
    val weekdayText: String,
    /** 「第 N 周」；空串 = 不显示 */
    val weekText: String,
    /** 这一段是不是今天（今天用主色高亮段头） */
    val isToday: Boolean,
    /** 现在标线；没课时为 null */
    val now: NowLine?,
    val rows: List<Row>,
    val emptyText: String,
    val metrics: WidgetMetrics.Metrics
) {
    fun isEmpty(): Boolean = rows.isEmpty()

    /** 「现在」标线：圆点 + 细线 + 倒计时胶囊 + 现在时刻（照 .now 的顺序） */
    data class NowLine(
        /** 胶囊文案：距下课 23 分钟 / 距下节课 38 分钟；空串 = 不显示胶囊 */
        val hint: String,
        /** 胶囊是否强调（倒计时阶段 = 700 字重） */
        val ending: Boolean,
        /** 「现在 7:51」 */
        val timeText: String
    )

    /** 一张课程卡：左时间列（开始/结束胶囊 + 虚线）+ 课程色条 + 内容区 + 右侧两个标签 */
    data class Row(
        val id: String,
        val startText: String,
        val endText: String,
        val title: String,
        val place: String,
        val teacher: String,
        val kind: Kind,
        /** 是否考试（整卡淡红、字用危险色） */
        val exam: Boolean,
        /** 是否已结束（褪色，不加整卡透明度） */
        val past: Boolean,
        /** 课程色（0xAARRGGBB） */
        val barColor: Int,
        /** 进行中进度 0..100；-1 = 不画进度 */
        val progressPct: Int,
        /** 状态标文案：进行 / 结束；空串 = 不显示 */
        val statusLabel: String,
        /** 来源标文案：课程 / 考试 / 日程 */
        val sourceLabel: String,
        /** 跨天时的段头文案（「12月9日 | 周三」）；空串 = 这张卡沿用上方的段头 */
        val dayLabel: String = "",
        /** 跨天段头右侧的「第 N 周」（与当天所属周一致，不是列表首日） */
        val dayWeek: String = ""
    )
}
