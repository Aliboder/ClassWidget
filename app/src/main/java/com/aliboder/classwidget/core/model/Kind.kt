package com.aliboder.classwidget.core.model

/** 课程的三种身份：来自 ICS 的 CATEGORIES，缺省按课程处理。 */
enum class Kind(val label: String) {
    COURSE("课程"),
    EXAM("考试"),
    SCHEDULE("日程");

    companion object {
        /** 中文标签 → 枚举（导入后落盘用） */
        fun ofLabel(raw: String?): Kind = when (raw?.trim()) {
            EXAM.label -> EXAM
            SCHEDULE.label -> SCHEDULE
            else -> COURSE
        }

        /** ICS 的 CATEGORIES 取值 → 枚举（容忍中英文与逗号分隔的多个分类） */
        fun ofIcs(raw: String?): Kind {
            val v = raw?.uppercase() ?: return COURSE
            return when {
                v.contains("考试") || v.contains("EXAM") -> EXAM
                v.contains("日程") || v.contains("SCHEDULE") || v.contains("MEETING") -> SCHEDULE
                else -> COURSE
            }
        }
    }
}
