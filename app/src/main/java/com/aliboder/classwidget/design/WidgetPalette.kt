package com.aliboder.classwidget.design

import com.aliboder.classwidget.R

/**
 * 桌面组件的配色（显式给出，不依赖资源限定符）。
 *
 * 为什么必须有它：RemoteViews 在桌面进程里 inflate，
 * values-night 跟着桌面/系统走、不跟应用内选择 —— 这正是「组件深浅色对不上」的根因。
 * 组件用到的每个颜色都在这里按用户选择算好，再用 setTextColor / setBackgroundResource 下发。
 */
data class WidgetPalette(
    val dark: Boolean,
    val text: Int,
    val textVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val danger: Int,
    /** 日程标（「日程」来源标签）的身份色 */
    val schedule: Int,
    val cardBgRes: Int,
    val cardLiveRes: Int,
    val pillRes: Int,
    val pillLiveRes: Int,
    val rootBg: Int,
    /** 卡片底色（实色，供胶囊预混用） */
    val cardBg: Int
) {
    companion object {
        fun of(dark: Boolean, accentIndex: Int = 0): WidgetPalette {
            val accent = Accent.forDark(Accent.color(accentIndex), dark)
            return if (dark) {
                WidgetPalette(
                    dark = true,
                    text = 0xFFE9EDF0.toInt(),
                    textVariant = 0xFFA8B2BC.toInt(),
                    primary = accent,
                    onPrimary = Accent.onAccent(accent),
                    danger = 0xFFF87171.toInt(),
                    schedule = 0xFF7C52DB.toInt(),
                    cardBgRes = R.drawable.w_card_dark,
                    cardLiveRes = R.drawable.w_card_live_dark,
                    pillRes = R.drawable.w_pill_dark,
                    pillLiveRes = R.drawable.w_pill_live_dark,
                    rootBg = 0xFF171B20.toInt(),
                    cardBg = 0xFF171B20.toInt()
                )
            } else {
                WidgetPalette(
                    dark = false,
                    text = 0xFF14181C.toInt(),
                    textVariant = 0xFF6B7480.toInt(),
                    primary = accent,
                    onPrimary = Accent.onAccent(accent),
                    danger = 0xFFB91C1C.toInt(),
                    schedule = 0xFF7C52DB.toInt(),
                    cardBgRes = R.drawable.w_card_light,
                    cardLiveRes = R.drawable.w_card_live_light,
                    pillRes = R.drawable.w_pill_light,
                    pillLiveRes = R.drawable.w_pill_live_light,
                    rootBg = 0xFFFFFFFF.toInt(),
                    cardBg = 0xFFFFFFFF.toInt()
                )
            }
        }
    }
}
