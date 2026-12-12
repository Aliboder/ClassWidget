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
        assertEquals("设计卡高 112.9rpx", 56.45f, WidgetTokens.CARD_H, 1e-4f)
        assertEquals("卡片圆角 --r-3 = 24rpx", 12f, WidgetTokens.CARD_RADIUS, 1e-4f)
        assertEquals("时间列左距 14rpx", 7f, WidgetTokens.TCOL_LEFT, 1e-4f)
        assertEquals("时间列宽 78rpx", 39f, WidgetTokens.TCOL_W, 1e-4f)
        // 胶囊现在是「文字撑高 + 上下 1dp 内距」，PILL_H 只作为设计基准保留
        assertEquals("时间胶囊高 34rpx", 17f, WidgetTokens.PILL_H, 1e-4f)
        // 连接线由两段改成一段，长度 7dp → 4dp
        assertEquals("连接线长（设计 14rpx，单段后 4dp）", 4f, WidgetTokens.DASH_H, 1e-4f)
        assertEquals("胶囊文字 --fs-caption 22rpx", 11f, WidgetTokens.PILL_TEXT, 1e-4f)
        assertEquals("课程色条宽 12rpx", 6f, WidgetTokens.STRIP_W, 1e-4f)
        assertEquals("色条上下内缩 12rpx", 6f, WidgetTokens.STRIP_INSET, 1e-4f)
        assertEquals("标签高 38rpx", 19f, WidgetTokens.TAG_H, 1e-4f)
        assertEquals("标签内边距 18rpx", 9f, WidgetTokens.TAG_PAD_H, 1e-4f)
        assertEquals("课名 --fs-headline 34rpx", 17f, WidgetTokens.CARD_TITLE, 1e-4f)
        assertEquals("地点 / 教师 --fs-label 26rpx", 13f, WidgetTokens.CARD_META, 1e-4f)
        // ⚠️ 有意偏离设计：卡片改成「由内容撑高」之后，36rpx 的占位只会让每张卡变松，
        //    按用户反馈收到 13sp 的实际行高（14dp）。改回 18 需同时改掉卡片 wrap_content。
        assertEquals("地点行最小高（设计 36rpx，现按行高收到 14dp）", 14f, WidgetTokens.CARD_META_MIN_H, 1e-4f)
        assertEquals("段头日期 --fs-headline 34rpx", 17f, WidgetTokens.HEAD_DATE, 1e-4f)
        assertEquals("段头周几 --fs-body 30rpx", 15f, WidgetTokens.HEAD_WEEKDAY, 1e-4f)
        assertEquals("段头周次 25.5rpx", 12.75f, WidgetTokens.HEAD_WEEK, 1e-4f)
        assertEquals("现在标线行高 36rpx", 18f, WidgetTokens.NOW_H, 1e-4f)
        assertEquals("空态文字 --fs-caption 22rpx", 11f, WidgetTokens.EMPTY_TEXT, 1e-4f)
    }

    @Test
    fun `377下卡宽与小程序内容宽一致`() {
        val m = metrics(375)
        // 375 - 32（左右页边距）= 343dp，与小程序 686rpx 内容宽一致
        assertEquals(343f, m.cardWidthDp, 1e-3f)
        assertEquals(1f, m.scale, 1e-5f)
    }

    @Test
    fun `半透明角色都是预混实色`() {
        // 调色板里不允许出现带 alpha 的颜色：RemoteViews 的 setColorFilter 是 SRC_ATOP，
        // 带 alpha 的源图会被染成灰板（历史踩坑）。这里守住「组件用到的颜色一律不透明」。
        val dark = com.aliboder.classwidget.design.WidgetPalette.of(true, 0)
        val light = com.aliboder.classwidget.design.WidgetPalette.of(false, 0)
        for (c in listOf(
            dark.text, dark.textVariant, dark.primary, dark.nowPill, dark.dangerCard,
            dark.tagCourse, dark.tagManual, dark.tagExam, dark.cardBase, dark.rootBg, dark.edge,
            light.text, light.textVariant, light.primary, light.nowPill, light.dangerCard,
            light.tagCourse, light.tagManual, light.tagExam, light.cardBase, light.rootBg, light.edge
        )) {
            assertEquals("颜色必须不透明：" + Integer.toHexString(c), 0xFF, (c ushr 24) and 0xFF)
        }
    }
}
