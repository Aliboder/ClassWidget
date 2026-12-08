package com.aliboder.classwidget.widget

/**
 * 组件的「可渲染状态」：纯数据，不含任何 Android 类型。
 * 由 WidgetStateBuilder 算出来，交给 WidgetBinder 照着填 —— 这样业务判断可以 JVM 单测。
 */
data class WidgetState(
    val dateText: String = "",
    val weekdayText: String = "",
    /** 表头右侧静态文案（无倒计时时显示） */
    val metaText: String = "",
    /** 倒计时（有进行中 / 今天还有下一节）：Chronometer 自走 */
    val countdown: Countdown? = null,
    val rows: List<Row> = emptyList(),
    val emptyTitle: String = "",
    val emptySub: String = "",
    val footerLeft: String = "",
    val footerRight: String = "",
    val fontScale: Float = 1f,
    val showFooter: Boolean = true,
    val compact: Boolean = false
) {
    /**
     * Chronometer 倒计时：base 用 elapsedRealtime 表达（RemoteViews 里 setChronometer 只认它）。
     * @property base SystemClock.elapsedRealtime() + 剩余毫秒
     * @property format 含一个 %s 占位（如「距下课 %s」）
     * @property ongoing 是否进行中（决定用主色）
     */
    data class Countdown(
        val base: Long,
        val format: String,
        val ongoing: Boolean
    )

    fun isEmpty(): Boolean = rows.isEmpty()

    /** 一行课程 */
    data class Row(
        val id: String,
        val startText: String,
        val endText: String,
        val title: String,
        val sub: String,
        val dotColor: Int,
        val live: Boolean,
        val dim: Boolean,
        /** 进度 0..100；-1 = 不显示 */
        val progress: Int
    )
}
