package com.aliboder.classwidget.design

import android.content.Context

/**
 * 750rpx ↔ px/dp 的唯一换算入口（小程序以 750 为设计宽）。
 * ⚠️ 页面与组件里不许再出现零散的 rpx()/dp() 私有方法。
 */
object Rpx {
    private const val DESIGN_WIDTH = 750f

    fun toPx(context: Context, rpx: Float): Float {
        val w = context.resources.displayMetrics.widthPixels.toFloat()
        return rpx * w / DESIGN_WIDTH
    }

    fun toDp(context: Context, rpx: Float): Float =
        toPx(context, rpx) / context.resources.displayMetrics.density

    /** rpx → 整数 px（画布/内边距用） */
    fun toPxInt(context: Context, rpx: Float): Int = Math.round(toPx(context, rpx))

    fun dp(context: Context, dp: Float): Int = Math.round(dp * context.resources.displayMetrics.density)
}
