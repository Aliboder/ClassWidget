package com.aliboder.classwidget.ui.style

import com.aliboder.classwidget.data.Style

/**
 * 编辑器的草稿：改动只在这里累积，点保存才落盘。
 * 纯数据 + 纯函数 → 不依赖 Android，可直接单测。
 */
data class StyleDraft(
    val style: Style,
    val themeMode: Int,
    val previewSizeIndex: Int = 1
) {
    fun withStyle(next: Style): StyleDraft = copy(style = next.clamped())

    fun withAlpha(percent: Int): StyleDraft = withStyle(style.copy(alpha = percent))
    fun withRootStep(step: Int): StyleDraft = withStyle(style.copy(rootRadiusStep = step))
    fun withAccent(index: Int): StyleDraft = withStyle(style.copy(accentIndex = index))
    fun withPlace(on: Boolean): StyleDraft = withStyle(style.copy(place = on))
    fun withTeacher(on: Boolean): StyleDraft = withStyle(style.copy(teacher = on))
    fun withUpcoming(on: Boolean): StyleDraft = withStyle(style.copy(upcoming = on))
    fun withShowKind(on: Boolean): StyleDraft = withStyle(style.copy(showKind = on))
    fun withThemeMode(mode: Int): StyleDraft = copy(themeMode = mode)
    fun withPreviewSize(index: Int): StyleDraft = copy(previewSizeIndex = index.coerceIn(0, SIZES.lastIndex))

    /** 预览高度（dp）：只是预览，桌面尺寸由用户拉伸决定 */
    fun previewHeightDp(): Int = SIZES[previewSizeIndex.coerceIn(0, SIZES.lastIndex)]

    fun isDirty(originalStyle: Style, originalThemeMode: Int): Boolean =
        style != originalStyle || themeMode != originalThemeMode

    companion object {
        /** 2×2 / 4×2 / 4×4 / 平板 的典型高度（与组件尺寸档对齐） */
        val SIZES = intArrayOf(110, 152, 344, 500)
        /** 背景不透明度四档 */
        val ALPHAS = intArrayOf(50, 75, 93, 100)
    }
}
