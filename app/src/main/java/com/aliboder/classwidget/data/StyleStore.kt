package com.aliboder.classwidget.data

import android.content.Context
import com.aliboder.classwidget.design.Accent

/** 组件样式的唯一读写入口（SharedPreferences）。 */
class StyleStore(context: Context) {
    private val app = context.applicationContext
    private val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): Style = Style(
        alpha = sp.getInt("alpha", 93),
        cardAlpha = sp.getInt("cardAlpha", 90),
        fontPercent = sp.getInt("font", 100),
        fontFine = sp.getBoolean("fontFine", false),
        fontCourse = sp.getInt("fontCourse", 100),
        fontTime = sp.getInt("fontTime", 100),
        fontPlace = sp.getInt("fontPlace", 100),
        fontTeacher = sp.getInt("fontTeacher", 100),
        fontTag = sp.getInt("fontTag", 100),
        // 旧版本存的是 rootRadius(dp)：迁移成档位
        rootRadiusStep = Style.stepOfDp(sp.getInt("rootRadius", 24)),
        cardHeight = sp.getInt("cardHeight", 0),
        upcoming = sp.getBoolean("upcoming", false),
        showKind = sp.getBoolean("showKind", true),
        // 2026-12-08：地点/教师改为固定显示（不再提供开关）
        place = true,
        teacher = true,
        accentIndex = sp.getInt("accent", Accent.DEFAULT_INDEX),
        themeMode = sp.getInt("widget_theme", sp.getInt("theme_mode", 0)),
        sizeOverrideW = sp.getInt("sizeW", 0),
        sizeOverrideH = sp.getInt("sizeH", 0)
    ).clamped()

    fun save(style: Style) {
        val s = style.clamped()
        sp.edit()
            .putInt("alpha", s.alpha)
            .putInt("cardAlpha", s.cardAlpha)
            .putInt("font", s.fontPercent)
            .putBoolean("fontFine", s.fontFine)
            .putInt("fontCourse", s.fontCourse)
            .putInt("fontTime", s.fontTime)
            .putInt("fontPlace", s.fontPlace)
            .putInt("fontTeacher", s.fontTeacher)
            .putInt("fontTag", s.fontTag)
            .putInt("rootRadius", s.rootRadiusDp())
            .putInt("cardHeight", s.cardHeight)
            .putBoolean("upcoming", s.upcoming)
            .putBoolean("place", s.place)
            .putBoolean("teacher", s.teacher)
            .putBoolean("showKind", s.showKind)
            .putInt("accent", s.accentIndex)
            .putInt("widget_theme", s.themeMode)
            .putInt("sizeW", s.sizeOverrideW)
            .putInt("sizeH", s.sizeOverrideH)
            .apply()
    }

    /** 组件上次渲染的尺寸（预览页对照用） */
    fun recordSize(w: Int, h: Int) {
        sp.edit().putInt("lastW", w).putInt("lastH", h)
            .putLong("lastAt", System.currentTimeMillis()).apply()
    }

    fun lastSizeText(): String {
        val w = sp.getInt("lastW", 0)
        val h = sp.getInt("lastH", 0)
        return if (w <= 0 || h <= 0) "" else "$w × $h dp"
    }

    /** 上一次组件上报的实测尺寸（预览按它渲染，才和桌面一致） */
    fun lastW(): Int = sp.getInt("lastW", 0)

    fun lastH(): Int = sp.getInt("lastH", 0)

    fun clickEnabled(): Boolean = sp.getBoolean("click_enabled", true)

    companion object {
        private const val PREFS = "widget_style"
    }
}
