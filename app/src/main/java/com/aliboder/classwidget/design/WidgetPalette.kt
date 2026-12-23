package com.aliboder.classwidget.design

/** 组件颜色来自小程序 styles/tokens.wxss 和 theme/accent.js，显式传给桌面和预览。 */
class WidgetPalette private constructor(val dark: Boolean, index: Int) {
    // 索引沿用已保存的 Android 色板顺序（薄荷、森林、湖水、青空、靛青、紫罗兰、玫瑰、琥珀）。
    private val accent = accents[index.coerceIn(0, accents.lastIndex)]
    val primary = if (dark) accent.dark else accent.light
    val onPrimaryContainer = if (dark) accent.darkInk else accent.lightInk
    val tagCourse = onPrimaryContainer
    val nowPill = accent.light
    val nowOpacity = if (dark) 0.22f else 0.16f
    val text = if (dark) 0xFFE6EAED.toInt() else 0xFF14181C.toInt()
    val textVariant = if (dark) 0xFFAEB8C2.toInt() else 0xFF6B7480.toInt()
    val tagManual = if (dark) 0xFFA78BFA.toInt() else 0xFF7C52DB.toInt()
    val tagExam = if (dark) 0xFFF87171.toInt() else 0xFFB91C1C.toInt()
    val onDanger = if (dark) 0xFFFECACA.toInt() else 0xFFB91C1C.toInt()

    // 只有绘制到画布上的颜色自带透明度。RemoteViews 的 setColorFilter 仍然只接收实色。
    val page = if (dark) intArrayOf(0xFF181E26.toInt(), 0xFF15191F.toInt(), 0xFF14171C.toInt(), 0xFF151B20.toInt())
        else intArrayOf(0xFFEAF1FA.toInt(), 0xFFF6F8FC.toInt(), 0xFFF6F6FC.toInt(), 0xFFECF5F7.toInt())
    val glass = if (dark) intArrayOf(0x94282E39.toInt(), 0x7012161E)
        else intArrayOf(0xADFFFFFF.toInt(), 0x7AF7FAFF)
    val dangerGlass = if (dark) 0xB8FF8A80.toInt() else 0x7AD93025
    val rim = if (dark) 0x29FFFFFF else 0xCCFFFFFF.toInt()
    val shadow = if (dark) 0x5C000000 else 0x1A000000

    private data class Swatch(val light: Int, val lightInk: Int, val dark: Int, val darkInk: Int)

    companion object {
        // theme/palette.js EXAM 是固定色，和随主题变化的考试标签色不同。
        const val EXAM = 0xFFB91C1C.toInt()
        private val accents = arrayOf(
            Swatch(0xFF17A884.toInt(), 0xFF0A6B52.toInt(), 0xFF3FD3AC.toInt(), 0xFF9FE8D1.toInt()),
            Swatch(0xFF2F7D4F.toInt(), 0xFF104526.toInt(), 0xFF4EA673.toInt(), 0xFFB2E4C5.toInt()),
            Swatch(0xFF0E9AA7.toInt(), 0xFF0B5F67.toInt(), 0xFF3EC3D4.toInt(), 0xFFA2E3ED.toInt()),
            Swatch(0xFF2D68FC.toInt(), 0xFF0E3A9C.toInt(), 0xFF6E99FF.toInt(), 0xFFC5D6FD.toInt()),
            Swatch(0xFF5B54E8.toInt(), 0xFF2F298D.toInt(), 0xFF8385FB.toInt(), 0xFFCFD2FE.toInt()),
            Swatch(0xFF8657F0.toInt(), 0xFF4F3096.toInt(), 0xFFAA8EFB.toInt(), 0xFFD9CEFF.toInt()),
            Swatch(0xFFE24B72.toInt(), 0xFF902A47.toInt(), 0xFFFC889C.toInt(), 0xFFFEC5CB.toInt()),
            Swatch(0xFFD47E1C.toInt(), 0xFF8B5010.toInt(), 0xFFFDA851.toInt(), 0xFFFDCB9C.toInt())
        )

        fun of(dark: Boolean, accentIndex: Int = Accent.DEFAULT_INDEX) = WidgetPalette(dark, accentIndex)
    }
}
