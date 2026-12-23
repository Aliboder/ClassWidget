package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.widget2.spec.SizeOverrides
import com.aliboder.classwidget.widget2.spec.WidgetMetrics
import com.aliboder.classwidget.widget2.spec.WidgetTokens
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * **对齐守卫**（2026-12-12 用户定稿：「时间线视图的等比例放缩」）。
 *
 * 这里把小程序 `components/views/timeline` 的关键 rpx 数值钉死：
 * 组件令牌 = rpx ÷ 2（750rpx 宽 → 375dp）。改其中任何一个都必须先回去改需求，
 * 不能"顺手调一档"——那会让组件和小程序看起来是两套东西。
 */
class WidgetTimelineAlignmentTest {

    private fun metrics(w: Int, h: Int = 600) =
        WidgetMetrics.compute(w, h, WidgetTokens, 1f, SizeOverrides())

    @Test
    fun `令牌与小程序 rpx 一一对应`() {
        assertEquals(375f, WidgetTokens.BASE_WIDTH_DP, 1e-4f)
        assertEquals("页面边距 --sp-4 = 32rpx", 16f, WidgetTokens.PAGE_PAD, 1e-4f)
        assertEquals("卡片间距 --sp-2 = 16rpx", 8f, WidgetTokens.CARD_GAP, 1e-4f)
        assertEquals("设计卡高 111.9rpx", 55.95f, WidgetTokens.CARD_H, 1e-4f)
        assertEquals("卡片圆角 --r-3 = 24rpx", 12f, WidgetTokens.CARD_RADIUS, 1e-4f)
        assertEquals("时间列左距 14rpx", 7f, WidgetTokens.TCOL_LEFT, 1e-4f)
        assertEquals("时间列宽 78rpx", 39f, WidgetTokens.TCOL_W, 1e-4f)
        assertEquals("时间胶囊高 34rpx", 17f, WidgetTokens.PILL_H, 1e-4f)
        assertEquals("时间虚线长 18rpx", 9f, WidgetTokens.DASH_H, 1e-4f)
        assertEquals("时间虚线宽 4rpx", 2f, WidgetTokens.DASH_W, 1e-4f)
        assertEquals("时间虚线上下距离 3rpx", 1.5f, WidgetTokens.DASH_MARGIN, 1e-4f)
        assertEquals("胶囊文字 --fs-caption 22rpx", 11f, WidgetTokens.PILL_TEXT, 1e-4f)
        assertEquals("课程色条宽 12rpx", 6f, WidgetTokens.STRIP_W, 1e-4f)
        assertEquals("色条上下内缩 12rpx", 6f, WidgetTokens.STRIP_INSET, 1e-4f)
        assertEquals("标签高 38rpx", 19f, WidgetTokens.TAG_H, 1e-4f)
        assertEquals("标签内边距 18rpx", 9f, WidgetTokens.TAG_PAD_H, 1e-4f)
        assertEquals("课名 --fs-headline 34rpx", 17f, WidgetTokens.CARD_TITLE, 1e-4f)
        assertEquals("地点 / 教师 --fs-label 26rpx", 13f, WidgetTokens.CARD_META, 1e-4f)
        assertEquals("地点行最小高 36rpx", 18f, WidgetTokens.CARD_META_MIN_H, 1e-4f)
        assertEquals("卡片上下内距 10rpx", 5f, WidgetTokens.CARD_PAD_V, 1e-4f)
        assertEquals("段头日期 --fs-headline 34rpx", 17f, WidgetTokens.HEAD_DATE, 1e-4f)
        assertEquals("段头周几 --fs-body 30rpx", 15f, WidgetTokens.HEAD_WEEKDAY, 1e-4f)
        assertEquals("段头周次 25.5rpx", 12.75f, WidgetTokens.HEAD_WEEK, 1e-4f)
        assertEquals("现在标线行高 36rpx", 18f, WidgetTokens.NOW_H, 1e-4f)
        assertEquals("空态文字 --fs-caption 22rpx", 11f, WidgetTokens.EMPTY_TEXT, 1e-4f)
    }

    @Test
    fun `375下卡宽与小程序内容宽一致`() {
        val m = metrics(375)
        // 375 - 32（左右页边距）= 343dp，与小程序 686rpx 内容宽一致
        assertEquals(343f, m.cardWidthDp, 1e-3f)
        assertEquals(1f, m.scale, 1e-5f)
    }

    @Test
    fun `时间列不挤占课名位置，内容区左缘始终为120rpx`() {
        val t = WidgetTokens
        assertEquals(60f, t.TCOL_LEFT + t.TCOL_W + t.STRIP_GAP_LEFT + t.STRIP_W + t.STRIP_GAP_RIGHT, 1e-4f)
        assertEquals(46f, 2 * t.PILL_H + t.DASH_H + 2 * t.DASH_MARGIN, 1e-4f)
    }
}
