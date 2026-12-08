package com.aliboder.classwidget.design

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources

/**
 * 主题（深浅色）唯一入口 —— App 与组件**用同一个设置**。
 *
 * 三条规则：
 *   ① AUTO：**完全不包 Context**，让应用原生跟随系统（这样系统切深浅，应用自动重建，不做任何覆盖）；
 *   ② LIGHT / DARK：用 createConfigurationContext 覆盖 uiMode（官方允许的“应用内局部配置”，不污染系统）；
 *   ③ 桌面组件不吃 Context 覆盖（RemoteViews 在桌面进程 inflate） ⇒ 走 WidgetPalette 显式配色。
 *
 * ⛔ 不要再调 UiModeManager.setApplicationNightMode：它会持久化钉死，
 *    AUTO 时又无法清除覆盖 ⇒ 系统切深浅后应用反而卡在旧主题（实测踩过）。
 */
object ThemeMode {
    const val AUTO = 0
    const val LIGHT = 1
    const val DARK = 2

    private const val PREFS = "widget_style"
    private const val KEY = "theme_mode"

    fun mode(context: Context): Int {
        val m = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, AUTO)
        return if (m in AUTO..DARK) m else AUTO
    }

    fun setMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, mode.coerceIn(AUTO, DARK)).apply()
    }

    /** 是否深色（组件调色板用它；App 界面由 Context 配置自动决定） */
    fun isDark(context: Context, mode: Int = mode(context)): Boolean = when (mode) {
        DARK -> true
        LIGHT -> false
        else -> systemIsNight()
    }

    fun systemIsNight(): Boolean {
        val ui = Resources.getSystem().configuration.uiMode
        return (ui and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    /** AUTO 不包（返回原 Context）；只给显式浅/深包一层 */
    fun wrap(base: Context, mode: Int = mode(base)): Context {
        if (mode == AUTO) return base
        val cfg = Configuration(base.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (mode == DARK) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return base.createConfigurationContext(cfg)
    }
}
