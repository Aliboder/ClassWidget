package com.aliboder.classwidget.design

import android.content.Context
import com.aliboder.classwidget.R

/**
 * 课程色 —— 与小程序 miniprogram/theme/palette.js 完全同口径：
 * 课名 → 规范化 → hash(131 乘法累加) → murmur3 finalizer 混合 → % 18 → 取色。
 * 同一门课在小程序和桌面组件里颜色一致。
 */
object CoursePalette {

    private val RES = intArrayOf(
        R.color.cw_course_0, R.color.cw_course_1, R.color.cw_course_2, R.color.cw_course_3,
        R.color.cw_course_4, R.color.cw_course_5, R.color.cw_course_6, R.color.cw_course_7,
        R.color.cw_course_8, R.color.cw_course_9, R.color.cw_course_10, R.color.cw_course_11,
        R.color.cw_course_12, R.color.cw_course_13, R.color.cw_course_14, R.color.cw_course_15,
        R.color.cw_course_16, R.color.cw_course_17
    )

    fun indexOf(seed: String?): Int {
        val m = hashOfName(seed) % RES.size
        return if (m < 0) m + RES.size else m
    }

    fun resOf(seed: String?): Int = RES[indexOf(seed)]

    fun colorOf(context: Context, seed: String?): Int = context.getColor(resOf(seed))

    /** 全角标点/零宽字符/空白统一，保证同一门课不同写法落到同一色 */
    fun normalize(name: String?): String {
        val s = name ?: ""
        val b = StringBuilder(s.length)
        for (c in s) {
            when {
                c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\uFEFF' || c == '\u00A0' -> Unit
                c == '\uFF08' -> b.append('(')
                c == '\uFF09' -> b.append(')')
                c == '\uFF1A' -> b.append(':')
                c == '\uFF0C' -> b.append(',')
                c == '\uFF1B' -> b.append(';')
                c == '\u3001' -> b.append(',')
                c.code in 0xFF01..0xFF5E -> b.append((c.code - 0xFEE0).toChar())
                Character.isWhitespace(c) -> Unit
                else -> b.append(c)
            }
        }
        return b.toString()
    }

    fun hashOfName(name: String?): Int {
        val s = normalize(name)
        var h = 0
        for (c in s) h = h * 131 + c.code
        h = h xor (h ushr 16)
        h *= 0x85ebca6b.toInt()
        h = h xor (h ushr 13)
        h *= 0xc2b2ae35.toInt()
        h = h xor (h ushr 16)
        return h
    }
}
