package com.aliboder.classwidget.design

import com.aliboder.classwidget.R

/**
 * 圆角资源（RemoteViews 不能运行时改 shape 圆角，只能换预生成资源）。
 *
 * 课表组件 App 主页面时间线用 12dp 卡片圆角；组件仍按等比缩放量化到台阶再取资源：
 * 卡片实色面 / 1dp 环用 [radii] 六档（4~24dp），覆盖率最高的 s 区间（0.3~2.0）。
 */
object Drawables {

    /** 卡片圆角台阶（dp）——与 cw_ring/cw_solid 等六档资源一一对应 */
    val RADII = intArrayOf(4, 8, 12, 16, 20, 24)

    private val RING = intArrayOf(
        R.drawable.cw_ring_r4, R.drawable.cw_ring_r8, R.drawable.cw_ring_r12,
        R.drawable.cw_ring_r16, R.drawable.cw_ring_r20, R.drawable.cw_ring_r24
    )
    private val SOLID = intArrayOf(
        R.drawable.cw_solid_r4, R.drawable.cw_solid_r8, R.drawable.cw_solid_r12,
        R.drawable.cw_solid_r16, R.drawable.cw_solid_r20, R.drawable.cw_solid_r24
    )
    private val FILL_LEFT = intArrayOf(
        R.drawable.cw_fill_left_r4, R.drawable.cw_fill_left_r8, R.drawable.cw_fill_left_r12,
        R.drawable.cw_fill_left_r16, R.drawable.cw_fill_left_r20, R.drawable.cw_fill_left_r24
    )

    private val ROUND = intArrayOf(
        R.drawable.shape_round_0, R.drawable.shape_round_4, R.drawable.shape_round_8,
        R.drawable.shape_round_12, R.drawable.shape_round_16, R.drawable.shape_round_20,
        R.drawable.shape_round_24, R.drawable.shape_round_32
    )
    private val STEPS = intArrayOf(0, 4, 8, 12, 16, 20, 24, 32)

    /** 任意 dp → 最近的台阶资源（外框圆角等旧用途） */
    fun round(radiusDp: Int): Int {
        var best = 0
        for (i in STEPS.indices) if (Math.abs(STEPS[i] - radiusDp) < Math.abs(STEPS[best] - radiusDp)) best = i
        return ROUND[best]
    }

    /** 任意 dp → 最近的卡片圆角台阶下标 */
    fun radiusIndex(radiusDp: Float): Int {
        var best = 0
        for (i in RADII.indices) {
            if (Math.abs(RADII[i] - radiusDp) < Math.abs(RADII[best] - radiusDp)) best = i
        }
        return best
    }

    /** 1px 描边环（透明中心，运行时着色）：App 主页面卡片的 card_ring / 进行中 primary 共用 */
    fun ring(index: Int): Int = RING[index.coerceIn(0, RADII.lastIndex)]

    /** 实心圆角块：App 主页面普通/进行中 surface、考试 danger_container 卡面，以及标签/胶囊底 */
    fun solid(index: Int): Int = SOLID[index.coerceIn(0, RADII.lastIndex)]

    /** 只有左侧两个圆角的实心块（进行中进度填充） */
    fun fillLeft(index: Int): Int = FILL_LEFT[index.coerceIn(0, RADII.lastIndex)]

    /** 全圆角描边环（标签用） */
    fun ringFull(): Int = R.drawable.cw_ring_full

    /** 胶囊 / 圆点 / 细线（999dp 圆角，任意尺寸都是胶囊） */
    fun solidRound(): Int = R.drawable.cw_solid_round

    /** 起止时间之间的竖直虚线 */
    fun dash(dark: Boolean): Int = if (dark) R.drawable.cw_dash_dark else R.drawable.cw_dash_light

    fun dot(): Int = R.drawable.shape_dot

    /** 实际外框圆角：Android 12+ 跟系统的 system_app_widget_background_radius，其余用用户档位。 */
    private fun actualRootDp(context: android.content.Context, styleDp: Int): Int {
        if (android.os.Build.VERSION.SDK_INT < 31) return styleDp
        return try {
            val px = context.resources.getDimensionPixelSize(android.R.dimen.system_app_widget_background_radius)
            Math.round(px / context.resources.displayMetrics.density)
        } catch (e: Exception) {
            styleDp
        }
    }

    /** 旧实色外框（仍供回退/兼容调用）：圆角映射同上。 */
    fun rootRound(context: android.content.Context, styleDp: Int): Int = round(actualRootDp(context, styleDp))

}