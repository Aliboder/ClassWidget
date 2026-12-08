package com.aliboder.classwidget.core.model

/**
 * 一份课表（本机唯一存储形态）。
 * schema 用于未来迁移：读到比当前大的版本 → 只读，不覆盖。
 */
data class Timetable(
    val schema: Int = SCHEMA,
    val name: String = "",
    val school: String = "",
    /** 学期第一天（yyyy-MM-dd），空串表示未知 */
    val semesterStart: String = "",
    val weeks: Int = 20,
    val importedAt: Long = 0L,
    /** 来源：pair（配对码）/ file（本机文件）/ legacy（旧 events.json 迁移） */
    val source: String = "",
    val sessions: List<Session> = emptyList()
) {
    val isEmpty: Boolean get() = sessions.isEmpty()

    companion object {
        /** 当前写入的 schema 版本 */
        const val SCHEMA = 2
    }
}
