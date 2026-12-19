package com.aliboder.classwidget.design

/**
 * 桌面组件的配色（显式给出，不依赖资源限定符）。
 *
 * 为什么要它：RemoteViews 在桌面进程里 inflate，`values-night` 跟着系统走、不跟应用内选择；
 * 而且小程序那套是 **半透明玻璃 + 主题色**；`setColorFilter` 不能吃带 alpha 的源图，所以这里只存**预混成实色**的
 * 文字/描边/胶囊色。半透明玻璃渐变由 `res/drawable/cw_glass_*`（小程序 regular 的两档）承载；外框是页面背景渐变 `cw_page_bg_*`。
 *
 * 色值来源：小程序 `theme/source.js` + `theme/accent.js`（与时间线同一张角色表）。
 * ⚠️ 半透明角色（glass / container-glass / tag 描边）都是「叠在卡面上」的等效实色：
 *    卡面等效底色 = [cardBase]，预混统一经 [Accent.mixOn] 完成。
 */
data class WidgetPalette(
    val dark: Boolean,
    val text: Int,
    val textVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    /** 主色淡容器上的字（现在标线的倒计时胶囊） */
    val onPrimaryContainer: Int,
    /** 现在标线胶囊底（primary-container-glass 预混） */
    val nowPill: Int,
    val danger: Int,
    /** 考试卡面（danger-container-glass 预混） */
    val dangerCard: Int,
    /** 考试卡上的字（on-danger-container） */
    val onDanger: Int,
    val tagCourse: Int,
    val tagManual: Int,
    val tagExam: Int,
    /** 卡面等效底色：胶囊淡底 / 进度填充都以它为基准预混 */
    val cardBase: Int,
    val rootBg: Int,
    /** 1px 玻璃细边（glass-ring 预混） */
    val edge: Int
) {
    companion object {
        private const val LIGHT_TEXT = 0xFF14181C.toInt()
        private const val LIGHT_VARIANT = 0xFF6B7480.toInt()
        private const val DARK_TEXT = 0xFFE9EDF0.toInt()
        private const val DARK_VARIANT = 0xFFA8B2BC.toInt()

        /** 浅色卡面等效底色（白玻璃叠在 #F5F7F8 上 ≈ 白） */
        private const val LIGHT_CARD = 0xFFFFFFFF.toInt()

        /** 深色卡面等效底色（rgba(38,44,52,.55) 叠在 #0B0E11 上 ≈ #1A1F24） */
        private const val DARK_CARD = 0xFF1A1F24.toInt()

        fun of(dark: Boolean, accentIndex: Int = 0): WidgetPalette {
            val accent = Accent.forDark(Accent.color(accentIndex), dark)
            return if (dark) {
                WidgetPalette(
                    dark = true,
                    text = DARK_TEXT,
                    textVariant = DARK_VARIANT,
                    primary = accent,
                    onPrimary = Accent.onAccent(accent),
                    // accent.js：深色 on-primary-container = p200（≈ 主色提亮 60%）
                    onPrimaryContainer = Accent.mixOn(accent, 0xFFFFFFFF.toInt(), 0.60f),
                    nowPill = Accent.mixOn(DARK_CARD, accent, 0.22f),
                    // 时间线的考试身份色是数据调色板固定 EXAM #B91C1C（浅深同值）；不是主题 danger 亮色
                    danger = 0xFFB91C1C.toInt(),
                    // rgba(255,138,128,.18) 叠在卡面上
                    dangerCard = Accent.mixOn(DARK_CARD, 0xFFFF8A80.toInt(), 0.18f),
                    onDanger = 0xFFFECACA.toInt(),
                    // accent.js：深色 tag-course = p200
                    tagCourse = Accent.mixOn(accent, 0xFFFFFFFF.toInt(), 0.60f),
                    tagManual = 0xFFA78BFA.toInt(),
                    tagExam = 0xFFF87171.toInt(),
                    cardBase = DARK_CARD,
                    rootBg = 0xFF0B0E11.toInt(),
                    // 对齐时间线标准玻璃 g__edge：深色固定 #2B3138（不跟主题色）
                    edge = 0xFF2B3138.toInt()
                )
            } else {
                WidgetPalette(
                    dark = false,
                    text = LIGHT_TEXT,
                    textVariant = LIGHT_VARIANT,
                    primary = accent,
                    onPrimary = Accent.onAccent(accent),
                    // accent.js：浅色 on-primary-container / tag-course = p800（≈ 主色压暗到 64%）
                    onPrimaryContainer = Accent.mixOn(accent, 0xFF000000.toInt(), 0.36f),
                    nowPill = Accent.mixOn(LIGHT_CARD, accent, 0.16f),
                    danger = 0xFFB91C1C.toInt(),
                    // rgba(217,48,37,.12) 叠在卡面上
                    dangerCard = Accent.mixOn(LIGHT_CARD, 0xFFD93025.toInt(), 0.12f),
                    onDanger = 0xFFB91C1C.toInt(),
                    tagCourse = Accent.mixOn(accent, 0xFF000000.toInt(), 0.36f),
                    tagManual = 0xFF7C52DB.toInt(),
                    tagExam = 0xFFB91C1C.toInt(),
                    cardBase = LIGHT_CARD,
                    rootBg = 0xFFF5F7F8.toInt(),
                    // 对齐时间线 g__edge：浅色 80% 白色亮边 + 20% 主题主色（预混成实色，环用 setColorFilter）
                    edge = Accent.mixOn(LIGHT_CARD, accent, 0.20f)
                )
            }
        }
    }
}