package com.aliboder.classwidget.design

import com.aliboder.classwidget.R

/**
 * 圆角资源（RemoteViews 不能运行时改 shape 圆角，只能换预生成资源）。
 * 编辑器只给 4 档预设 → 这里保留 8 档台阶即可覆盖（旧版是 41 个）。
 */
object Drawables {
    private val ROUND = intArrayOf(
        R.drawable.shape_round_0, R.drawable.shape_round_4, R.drawable.shape_round_8,
        R.drawable.shape_round_12, R.drawable.shape_round_16, R.drawable.shape_round_20,
        R.drawable.shape_round_24, R.drawable.shape_round_32
    )
    private val STEPS = intArrayOf(0, 4, 8, 12, 16, 20, 24, 32)

    /** 任意 dp → 最近的台阶资源 */
    fun round(radiusDp: Int): Int {
        var best = 0
        for (i in STEPS.indices) if (Math.abs(STEPS[i] - radiusDp) < Math.abs(STEPS[best] - radiusDp)) best = i
        return ROUND[best]
    }

    /** 台阶 dp（编辑器里显示用） */
    fun roundDp(index: Int): Int = STEPS[index.coerceIn(0, STEPS.lastIndex)]

    fun dot(): Int = R.drawable.shape_dot

    /**
     * 外框圆角：Android 12+ 用系统的 system_app_widget_background_radius（官方要求与启动器裁剪一致），
     * 其余版本用用户选择的档位。
     */
    fun rootRound(context: android.content.Context, styleDp: Int): Int {
        if (android.os.Build.VERSION.SDK_INT < 31) return round(styleDp)
        return try {
            val px = context.resources.getDimensionPixelSize(android.R.dimen.system_app_widget_background_radius)
            val dp = Math.round(px / context.resources.displayMetrics.density)
            round(dp)
        } catch (e: Exception) {
            round(styleDp)
        }
    }
}
