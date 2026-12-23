package com.aliboder.classwidget.design

/**
 * 强调色 8 色（与小程序 theme/accent.js 的 PRESETS 同色，保留本地旧索引）。
 *
 * ⚠️ 这里**不许 import android.graphics.Color**：调色板的预混要能在 JVM 单测里跑
 *    （单元测试里的 android.* 是桩，一调就抛 "Stub!"），所以通道运算全部手写位运算。
 */
object Accent {

    private const val WHITE = 0xFFFFFFFF.toInt()

    /** 小程序 palette.onColorOf 的等价实现：按 WCAG 相对亮度在白/黑里挑对比度高的一档 */
    fun pickOn(color: Int): Int {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = lin((color shr 16) and 0xFF)
        val g = lin((color shr 8) and 0xFF)
        val b = lin(color and 0xFF)
        val l = 0.2126 * r + 0.7152 * g + 0.0722 * b
        val white = 1.05 / (l + 0.05)
        val black = (l + 0.05) / 0.05
        return if (white >= black) 0xFFFFFFFF.toInt() else 0xFF14181C.toInt()
    }
    /** 把 color 以 a 的比例叠到 base 上，预混成实色（setColorFilter 只能填实色） */
    fun mixOn(base: Int, color: Int, a: Float): Int {
        val k = a.coerceIn(0f, 1f)
        fun ch(b: Int, c: Int): Int = Math.round(b + (c - b) * k)
        return argb(
            255,
            ch((base shr 16) and 0xFF, (color shr 16) and 0xFF),
            ch((base shr 8) and 0xFF, (color shr 8) and 0xFF),
            ch(base and 0xFF, color and 0xFF)
        )
    }

    const val DEFAULT_INDEX = 3 // 青空，仅对未保存过颜色的组件生效
    val PRESETS = intArrayOf(
        0xFF17A884.toInt(), // 薄荷
        0xFF2F7D4F.toInt(), // 森林
        0xFF0E9AA7.toInt(), // 湖水
        0xFF2F6BFF.toInt(), // 青空
        0xFF5B54E8.toInt(), // 靛青
        0xFF8B5CF6.toInt(), // 紫罗兰
        0xFFE24B72.toInt(), // 玫瑰
        0xFFD98324.toInt()  // 琥珀
    )

    fun color(index: Int): Int = PRESETS[index.coerceIn(0, PRESETS.lastIndex)]

    /** 深色主题下把强调色提亮（与小程序「深色 primary 抬到亮档」同思路） */
    fun forDark(base: Int, dark: Boolean): Int = if (!dark) base else blend(base, WHITE, 0.34f)

    /** 压在强调色上的前景色：白或近黑，按对比度挑 */
    fun onAccent(accent: Int): Int =
        if (luminance(accent) > 0.62f) 0xFF04241C.toInt() else WHITE

    fun alpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val r = ((red(a) * (1 - t) + red(b) * t)).toInt()
        val g = ((green(a) * (1 - t) + green(b) * t)).toInt()
        val bl = ((blue(a) * (1 - t) + blue(b) * t)).toInt()
        return argb(255, r, g, bl)
    }

    private fun luminance(c: Int): Float =
        (0.299f * red(c) + 0.587f * green(c) + 0.114f * blue(c)) / 255f

    private fun red(c: Int): Int = (c shr 16) and 0xFF
    private fun green(c: Int): Int = (c shr 8) and 0xFF
    private fun blue(c: Int): Int = c and 0xFF

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b
}
