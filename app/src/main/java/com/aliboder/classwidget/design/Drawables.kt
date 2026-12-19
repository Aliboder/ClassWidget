package com.aliboder.classwidget.design

import com.aliboder.classwidget.R

/**
 * 圆角资源（RemoteViews 不能运行时改 shape 圆角，只能换预生成资源）。
 *
 * 小程序里所有圆角都是 rpx（随屏宽缩放），组件里只能**量化到台阶**再取资源：
 * 卡片 / 进度填充用 [radii] 六档（4~24dp），覆盖率最高的 s 区间（0.3~2.0）。
 */
object Drawables {

    /** 卡片圆角台阶（dp）——与 cw_glass/cw_ring/cw_solid/cw_fill_left 六套资源一一对应 */
    val RADII = intArrayOf(4, 8, 12, 16, 20, 24)

    private val GLASS_LIGHT = intArrayOf(
        R.drawable.cw_glass_light_r4, R.drawable.cw_glass_light_r8, R.drawable.cw_glass_light_r12,
        R.drawable.cw_glass_light_r16, R.drawable.cw_glass_light_r20, R.drawable.cw_glass_light_r24
    )
    private val GLASS_DARK = intArrayOf(
        R.drawable.cw_glass_dark_r4, R.drawable.cw_glass_dark_r8, R.drawable.cw_glass_dark_r12,
        R.drawable.cw_glass_dark_r16, R.drawable.cw_glass_dark_r20, R.drawable.cw_glass_dark_r24
    )
    /** 外框玻璃只做 Style.ROOT_RADIUS 的 4 档（16/20/24/32dp），带 1dp 亮边。 */
    private val ROOT_GLASS_RADII = intArrayOf(16, 20, 24, 32)
    private val ROOT_GLASS_LIGHT = intArrayOf(
        R.drawable.cw_root_glass_light_r16, R.drawable.cw_root_glass_light_r20,
        R.drawable.cw_root_glass_light_r24, R.drawable.cw_root_glass_light_r32
    )
    private val ROOT_GLASS_DARK = intArrayOf(
        R.drawable.cw_root_glass_dark_r16, R.drawable.cw_root_glass_dark_r20,
        R.drawable.cw_root_glass_dark_r24, R.drawable.cw_root_glass_dark_r32
    )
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

    /** 玻璃卡面（160deg 渐变 + 圆角），浅/深各一套 */
    fun glass(index: Int, dark: Boolean): Int = (if (dark) GLASS_DARK else GLASS_LIGHT)[index.coerceIn(0, RADII.lastIndex)]

    /** 1px 描边环（透明中心，运行时着色）：玻璃细边 / 进行中描边共用 */
    fun ring(index: Int): Int = RING[index.coerceIn(0, RADII.lastIndex)]

    /** 实心圆角块（考试卡面等着色） */
    fun solid(index: Int): Int = SOLID[index.coerceIn(0, RADII.lastIndex)]

    /** 只有左侧两个圆角的实心块（进行中进度填充） */
    fun fillLeft(index: Int): Int = FILL_LEFT[index.coerceIn(0, RADII.lastIndex)]

    /** 全圆角描边环（标签用） */
    fun ringFull(): Int = R.drawable.cw_ring_full

    /** 胶囊 / 圆点 / 细线（999dp 圆角，任意尺寸都是胶囊） */
    fun solidRound(): Int = R.drawable.cw_solid_round

    /** 卡片顶部高光条 */
    fun sheen(dark: Boolean): Int = if (dark) R.drawable.cw_sheen_dark else R.drawable.cw_sheen_light

    /** 标签玻璃底（与卡面同源） */
    fun tagGlass(dark: Boolean): Int = if (dark) R.drawable.cw_tag_glass_dark else R.drawable.cw_tag_glass_light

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

    /**
     * 2026-12-19：组件外框玻璃 —— 半透明三档渐变 + 1dp 亮边。
     * 只做 ROOT_GLASS_RADII 的四档；系统实际圆角不在四档时取最近档（32 以上仍取 32）。
     * 不使用 setColorFilter：玻璃渐变本身含 alpha，SRC_ATOP 会把它染成实色灰板。
     */
    fun rootGlass(context: android.content.Context, styleDp: Int, dark: Boolean): Int {
        val actual = actualRootDp(context, styleDp)
        var best = 0
        for (i in ROOT_GLASS_RADII.indices) {
            if (Math.abs(ROOT_GLASS_RADII[i] - actual) < Math.abs(ROOT_GLASS_RADII[best] - actual)) best = i
        }
        return (if (dark) ROOT_GLASS_DARK else ROOT_GLASS_LIGHT)[best]
    }
}
