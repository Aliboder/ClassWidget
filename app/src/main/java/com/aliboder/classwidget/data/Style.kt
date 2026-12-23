package com.aliboder.classwidget.data

import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.Drawables

/**
 * 组件样式（编辑器里可调的全部项）。
 * ⚠️ 旧版是 9 个位置参数的 save()：少传/错序不报错，只表现为「样式没生效」。
 */
data class Style(
    /** 外框不透明度百分比（50~100） */
    val alpha: Int = 93,
    /** 行/面板不透明度百分比（0~100） */
    val cardAlpha: Int = 90,
    /** 字号百分比（70~150） */
    val fontPercent: Int = 100,
    /** true=精细调节（五项各自独立）；false=统一调节（五项同时等于 fontPercent） */
    val fontFine: Boolean = false,
    /** 精细：课程字号（百分比 85~120） */
    val fontCourse: Int = 100,
    /** 精细：时间字号 */
    val fontTime: Int = 100,
    /** 精细：地点字号 */
    val fontPlace: Int = 100,
    /** 精细：教师字号 */
    val fontTeacher: Int = 100,
    /** 精细：课程标签字号 */
    val fontTag: Int = 100,
    /** 外框圆角档位：0..3 → 16 / 20 / 24 / 32 dp */
    val rootRadiusStep: Int = 2,
    /** 固定卡片高度（dp，0 = 自动） */
    val cardHeight: Int = 0,
    /** 今天排不满时是否往后接未来几天 */
    val upcoming: Boolean = false,
    val place: Boolean = true,
    val teacher: Boolean = true,
    /** 是否显示「课程 / 考试 / 日程」标签 */
    val showKind: Boolean = true,
    /** 强调色下标（0..7，见 design/Accent） */
    val accentIndex: Int = Accent.DEFAULT_INDEX,
    /** 小组件主题：0=跟随系统 1=浅色 2=深色（与 App 界面共用） */
    val themeMode: Int = 0,
    /** 手动指定组件宽（dp，0=用桌面上报值）：部分桌面少报一整列/一行，只能由用户校准 */
    val sizeOverrideW: Int = 0,
    /** 手动指定组件高（dp，0=用桌面上报值） */
    val sizeOverrideH: Int = 0
) : java.io.Serializable {
    fun rootRadiusDp(): Int = ROOT_RADIUS[coerceStep(rootRadiusStep)]

    fun clamped(): Style = copy(
        alpha = alpha.coerceIn(50, 100),
        cardAlpha = cardAlpha.coerceIn(0, 100),
        fontPercent = fontPercent.coerceIn(70, 150),
        fontCourse = fontCourse.coerceIn(85, 120),
        fontTime = fontTime.coerceIn(85, 120),
        fontPlace = fontPlace.coerceIn(85, 120),
        fontTeacher = fontTeacher.coerceIn(85, 120),
        fontTag = fontTag.coerceIn(85, 120),
        rootRadiusStep = coerceStep(rootRadiusStep),
        cardHeight = cardHeight.coerceIn(0, 120),
        accentIndex = accentIndex.coerceIn(0, 7),
        themeMode = themeMode.coerceIn(0, 2)
    )

    companion object {
        /** 外框圆角 4 档（编辑器只给这四档） */
        val ROOT_RADIUS = intArrayOf(16, 20, 24, 32)

        fun coerceStep(step: Int): Int = step.coerceIn(0, ROOT_RADIUS.lastIndex)

        /** 任意 dp → 最近档位（旧数据迁移用） */
        fun stepOfDp(dp: Int): Int {
            var best = 0
            for (i in ROOT_RADIUS.indices) {
                if (Math.abs(ROOT_RADIUS[i] - dp) < Math.abs(ROOT_RADIUS[best] - dp)) best = i
            }
            return best
        }

        /** 组件行/内块的圆角资源（固定 12dp 档） */
        fun rowRadius(): Int = Drawables.round(12)
    }
}
