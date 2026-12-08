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
    /** 「第 15 周」（4×4 及以上显示） */
    val weekText: String = "",
    /** 倒计时文案（「距下课 29 分钟」）——由闹钟刷新，不用 Chronometer */
    val countdown: Countdown? = null,
    val rows: List<Row> = emptyList(),
    val emptyTitle: String = "",
    val emptySub: String = "",
    val footerLeft: String = "",
    val footerRight: String = "",
    val fontScale: Float = 1f,
    /** 每张卡的目标高度（dp，0=按内容）；Android 12+ 用它等分，保证比例 */
    val cardHeightDp: Int = 0,
    /** 卡片间距（dp） */
    /** 卡片宽度（dp）：由组件宽减两侧留白算出，配合卡高锁定长宽比 */
    val cardWidthDp: Int = 0,
    val gapDp: Int = 6,
    /** 组件内容内距（dp） */
    val padDp: Int = 12,
    /** 表头压缩比例（1=正常） */
    val headerScale: Float = 1f,
    val showFooter: Boolean = true,
    val compact: Boolean = false
) {
    /**
     * 倒计时文案。
     * ⛔ 不要改回 Chronometer：它的 base 是 elapsedRealtime（开机计时），
     *    手机重启后 base 归零 → 显示成「101:55:19」这种天文数字（实机已踩）。
     * @property text 「距下课 29 分钟」/「距上课 25 分钟」
     * @property ongoing 是否进行中（决定用主色）
     */
    data class Countdown(
        val text: String,
        val ongoing: Boolean
    )

    fun isEmpty(): Boolean = rows.isEmpty()

    /**
     * 一张课程卡（排版对齐小程序时间线）：
     * 时间胶囊 + 课程色竖条 + 课名 + 右上身份标签 + 地点/教师（各带图标）。
     */
    data class Row(
        val id: String,
        val startText: String,
        val endText: String,
        val title: String,
        val place: String,
        val teacher: String,
        /** 来源标：课程 / 考试 / 日程 */
        val kindLabel: String,
        /** 状态标：进行 / 结束 / 停课（未来课为空） */
        val statusLabel: String,
        /** 课程色（竖条与时间胶囊用） */
        val barColor: Int,
        val live: Boolean,
        val dim: Boolean
    )
}
