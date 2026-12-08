package com.aliboder.classwidget.ics

/** 解析过程中顺带拿到的元信息（ICS 里的自定义 X- 属性）。 */
object IcsMeta {
    /** 小程序写入的学期开始日（YYYY-MM-DD）；旧 ICS 没有 → 空串 */
    var semesterStart: String = ""
}
