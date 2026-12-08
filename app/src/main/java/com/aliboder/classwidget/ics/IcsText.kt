package com.aliboder.classwidget.ics

/**
 * 自由文本兜底：从 DESCRIPTION 里取「教师 / 教室」。
 * ⚠️ 只有 LOCATION / 结构化字段缺失时才用它 —— 这是对第三方便宜 ICS 的兼容，不是主通道。
 */
object IcsText {
    private val PLACE_LABELS = arrayOf("上课地点", "上课教室", "上课场地", "教室", "地点", "场地")
    private val TEACHER_LABELS = arrayOf("任课教师", "授课教师", "主讲教师", "上课教师", "教师", "老师", "主讲")

    fun placeOf(desc: String?): String = firstLabelled(desc, PLACE_LABELS)

    fun teacherOf(desc: String?, organizer: String?, attendee: String?): String {
        val fromDesc = firstLabelled(desc, TEACHER_LABELS)
        if (fromDesc.isNotEmpty()) return fromDesc
        val cn = cnOf(organizer)
        if (cn.isNotEmpty()) return cn
        return cnOf(attendee)
    }

    /** 'ORGANIZER;CN=张三:mailto:x@y' → 张三 */
    fun cnOf(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        for (part in raw.split(";")) {
            val t = part.trim()
            if (!t.regionMatches(0, "CN=", 0, 3, ignoreCase = true)) continue
            var v = t.substring(3).trim()
            if (v.length > 1 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length - 1)
            val colon = v.indexOf(':')
            if (colon > 0) v = v.substring(0, colon)
            return v.trim()
        }
        return ""
    }

    private fun firstLabelled(desc: String?, labels: Array<String>): String {
        if (desc.isNullOrEmpty()) return ""
        for (line in desc.split("\n")) {
            val s = line.trim()
            for (label in labels) {
                if (s.startsWith(label + "：") || s.startsWith(label + ":")) {
                    val v = s.substring(label.length + 1).trim()
                    if (v.isNotEmpty()) return v
                } else if (s.startsWith(label) && s.length > label.length &&
                    (s[label.length] == ' ' || s[label.length] == '\t')
                ) {
                    // 「教师 张三」这种没冒号的写法
                    val v = s.substring(label.length).trim()
                    if (v.isNotEmpty()) return v
                }
            }
        }
        return ""
    }
}
