package com.aliboder.classwidget.ui.timeline

import com.aliboder.classwidget.core.model.Session

/** 首页要显示的东西（纯数据，无 Android 类型 → 可 JVM 单测） */
data class TimelineUiState(
    val subtitle: String = "",
    val hero: Hero = Hero(),
    val rows: List<Row> = emptyList(),
    val empty: Empty? = null
) {
    data class Hero(
        val dateText: String = "",
        val weekday: String = "",
        val meta: String = "",
        val num: String = "",
        val unit: String = "",
        val nextLine: String = "",
        /** 进行中百分比；-1 = 不显示 */
        val progress: Int = -1
    )

    /** 列表里的三种行 */
    sealed class Row {
        data class HeroRow(val hero: Hero) : Row()
        data class Day(val key: String, val title: String, val count: Int) : Row()
        /** 「过去 N 天」折叠开关行 */
        data class Past(val count: Int, val expanded: Boolean, val label: String) : Row()
        data class Course(
            val id: String,
            val seed: String,
            val startText: String,
            val endText: String,
            val title: String,
            val sub: String,
            val tag: String,
            val tagStyle: TagStyle,
            val live: Boolean,
            val dim: Boolean,
            val progress: Int
        ) : Row()
    }

    enum class TagStyle { LIVE, MUTE, EXAM }

    /** 空态：未导入时给两个动作按钮 */
    data class Empty(val title: String, val sub: String, val actions: Boolean)

    fun isEmpty(): Boolean = rows.isEmpty()
}
