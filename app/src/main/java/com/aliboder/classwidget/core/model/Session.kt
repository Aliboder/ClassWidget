package com.aliboder.classwidget.core.model

/**
 * 一节课（周课表已展开成具体日期）。
 * ⚠️ 这是**纯 Kotlin**：不引用任何 android.* —— 可以直接跑 JVM 单测。
 */
data class Session(
    /** 稳定标识（同一份课表内唯一；用于 DiffUtil 与点击回调） */
    val id: String = "",
    val title: String = "",
    val place: String = "",
    val teacher: String = "",
    val kind: Kind = Kind.COURSE,
    /** 开始 / 结束时刻（epoch millis） */
    val start: Long = 0L,
    val end: Long = 0L,
    val allDay: Boolean = false,
    /** 取色种子：优先用服务端给的，缺省回落到课名 */
    val colorSeed: String = "",
    /** 小程序下发的课程色（#RRGGBB，来自 ICS 的 X-CW-COLOR）；空 = 退回哈希取色 */
    val color: String = ""
) {
    /** 进行中（含刚上课那一秒） */
    fun isLive(now: Long): Boolean = now >= start && now < end

    /** 已结束（与小程序口径一致：结束时刻起算已过去） */
    fun isOver(now: Long): Boolean = now >= end

    /** 取色用的种子文案 */
    fun seed(): String = colorSeed.ifEmpty { title }
}
