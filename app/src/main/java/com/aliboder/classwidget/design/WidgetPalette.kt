package com.aliboder.classwidget.design

/**
 * 桌面组件的配色（显式给出，不依赖资源限定符）。
 *
 * 为什么要它：RemoteViews 在桌面进程里 inflate，`values-night` 跟着系统走、不跟应用内选择；
 * 对齐基准改为「课表组件 App 主页面」TimelineAdapter 的实色样式（res/values[-night]/cw_colors.xml）：
 * 卡面是实色 surface / danger_container，普通卡 1dp card_ring，进行中 1dp primary，无玻璃渐变。
 * `setColorFilter` 不能带 alpha，所以卡片描边等做「叠在卡面上」的等效实色；统一经 [Accent.mixOn] 预混。
 *
 * 色值来源：App `cw_colors.xml` 的 cw_* 角色表；强调色仍取 `Accent.PRESETS`（编辑器可切换）。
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

        /** App 主页面时间线 card surface（cw_surface）：浅色纯白、深色 #14181C。 */
        private const val LIGHT_CARD = 0xFFFFFFFF.toInt()

        /** 深色 surface（cw_surface #14181C），不是旧玻璃等效底色 */
        private const val DARK_CARD = 0xFF14181C.toInt()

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
                    // App 主页面：cw_danger；深色 #F87171。
                    danger = 0xFFF87171.toInt(),
                    // App 主页面：cw_danger_container 实色（深色 #2C1214）
                    dangerCard = 0xFF2C1214.toInt(),
                    onDanger = 0xFFFECACA.toInt(),
                    // accent.js：深色 tag-course = p200
                    tagCourse = Accent.mixOn(accent, 0xFFFFFFFF.toInt(), 0.60f),
                    tagManual = 0xFFA78BFA.toInt(),
                    tagExam = 0xFFF87171.toInt(),
                    cardBase = DARK_CARD,
                    rootBg = 0xFF0B0E11.toInt(),
                    // App 主页面：cw_card_ring（白色 10% 叠在 surface 上，预混成不透明）
                    edge = Accent.mixOn(DARK_CARD, 0xFFFFFFFF.toInt(), 0.10f)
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
                    // App 主页面：cw_danger_container 实色 #FEF2F2
                    dangerCard = 0xFFFEF2F2.toInt(),
                    onDanger = 0xFFB91C1C.toInt(),
                    tagCourse = Accent.mixOn(accent, 0xFF000000.toInt(), 0.36f),
                    tagManual = 0xFF7C52DB.toInt(),
                    tagExam = 0xFFB91C1C.toInt(),
                    cardBase = LIGHT_CARD,
                    rootBg = 0xFFF5F7F8.toInt(),
                    // App 主页面：cw_card_ring（#14181C 10% 叠在白色 surface 上，预混成不透明）
                    edge = Accent.mixOn(LIGHT_CARD, 0xFF14181C.toInt(), 0.10f)
                )
            }
        }
    }
}