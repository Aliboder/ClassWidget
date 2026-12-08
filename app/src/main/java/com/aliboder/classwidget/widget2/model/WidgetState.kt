package com.aliboder.classwidget.widget2.model

import com.aliboder.classwidget.core.model.Kind
import com.aliboder.classwidget.widget2.spec.WidgetMetrics

/**
 * 组件的「可渲染状态」：不可变纯数据，不含任何 android.* 类型。
 * 由 [WidgetBuilder] 算出来，交给 render.WidgetRenderer 照着填 —— 业务判断因此可以 JVM 单测。
 */
data class WidgetState(
    val dateText: String,
    val weekdayText: String,
    /** 段头右侧静态文案（无倒计时时显示「第 N 周 · 今天 M 节」） */
    val metaText: String,
    /** 倒计时（由闹钟按时重算，不用 Chronometer） */
    val countdown: Countdown?,
    val rows: List<Row>,
    val emptyTitle: String,
    val emptySub: String,
    /** 尺寸/行数预算 —— 渲染器只按这里的值下发，不再自己算 */
    val metrics: WidgetMetrics.Metrics
) {
    fun isEmpty(): Boolean = rows.isEmpty()

    /**
     * 倒计时文案。
     * ⛔ 不要改回 Chronometer：它的 base 是 elapsedRealtime（开机计时），
     *    手机重启后 base 归零 → 显示成「101:55:19」这种天文数字（实机已踩）。
     */
    data class Countdown(
        val text: String,
        val ongoing: Boolean
    )

    /**
     * 一张课程卡：时间胶囊 + 课程色竖条 + 课名 + 来源/状态标 + 地点/教师。
     * [barColor] 是课程色（来自 Session.color 或 CourseColors）；考试在渲染时改用调色板的 danger。
     */
    data class Row(
        val id: String,
        val startText: String,
        val endText: String,
        val title: String,
        val place: String,
        val teacher: String,
        val kind: Kind,
        /** 状态标：进行 / 结束 / 空 */
        val statusLabel: String,
        /** 课程色（0xAARRGGBB） */
        val barColor: Int,
        val live: Boolean,
        val dim: Boolean
    )
}
