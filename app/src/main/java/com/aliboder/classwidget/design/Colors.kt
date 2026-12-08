package com.aliboder.classwidget.design

import android.content.Context
import android.graphics.Color

/** 颜色解析：小程序下发的 #RRGGBB 优先，非法/缺省时回落课名哈希取色。 */
object Colors {

    fun parseHex(raw: String?): Int? {
        val s = (raw ?: "").trim()
        if (s.length != 7 || !s.startsWith("#")) return null
        return try {
            val v = Integer.parseInt(s.substring(1), 16)
            Color.rgb((v shr 16) and 0xFF, (v shr 8) and 0xFF, v and 0xFF)
        } catch (e: Exception) {
            null
        }
    }

    /** 种子既可能是 #hex（小程序指定色），也可能是课名（哈希兜底） */
    fun resolve(context: Context, seed: String, examColor: Int): Int {
        if (seed == "__exam__") return examColor
        return parseHex(seed) ?: CourseColors.colorOfName(seed)
    }
}
