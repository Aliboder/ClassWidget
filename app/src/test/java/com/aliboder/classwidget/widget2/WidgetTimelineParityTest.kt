package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.WidgetPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2026-12-19（7.37）：小组件外观改为对齐「课表组件 App 主页面」的 TimelineAdapter。
 * 主页面是实色风格 —— 纯白/深色 surface 卡片 + 1dp card_ring；进行中只换 primary 描边，
 * 不画进度填充/课程色环/玻璃渐变/顶部高光；胶囊与标签都是实色。
 */
class WidgetTimelineParityTest {

    private fun mainDir(): File {
        listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }?.let { return it }
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val a = File(dir, "src/main")
            if (a.isDirectory) return a
            val b = File(dir, "app/src/main")
            if (b.isDirectory) return b
            dir = dir.parentFile
        }
        throw AssertionError("找不到 app/src/main")
    }

    private fun renderer(): String = File(mainDir(), "java/com/aliboder/classwidget/widget2/render/WidgetRenderer.kt").readText(Charsets.UTF_8)
    private fun drawables(): String = File(mainDir(), "java/com/aliboder/classwidget/design/Drawables.kt").readText(Charsets.UTF_8)

    @Test
    fun `普通卡与考试卡对齐主页面：实色 surface 或 danger_container，不再用渐变玻璃`() {
        val r = renderer()
        assertTrue(r.contains("rv.setImageViewResource(CARD_BG[i], Drawables.solid(radius))"))
        assertTrue(r.contains("rv.setInt(CARD_BG[i], \"setColorFilter\", if (exam) palette.dangerCard else palette.cardBase)"))
        assertFalse("不可再引用渐变玻璃 drawable", r.contains("Drawables.glass("))
        assertFalse("不可再引用 tagGlass", r.contains("Drawables.tagGlass("))
        assertFalse("不可再有 rootBackground 页面渐变", r.contains("rootBackground"))
        assertFalse("不可再引用 rootGlass", r.contains("rootGlass"))
    }

    @Test
    fun `进行中只保留主色描边：不再有进度填充、课程色环或 alpha 高亮`() {
        val r = renderer()
        assertTrue("进行中环应为主色（与 App 主页面一致）", r.contains("if (live) palette.primary else palette.edge"))
        assertTrue("FILL 必须隐藏（主页面不画进度填充）", r.contains("rv.setViewVisibility(FILL[i], View.GONE)"))
        assertFalse("不能再给 FILL 着色", r.contains("FILL[i], \"setColorFilter\""))
        assertFalse("不能再有进行中填充 alpha", r.contains("WidgetTokens.FILL_ALPHA"))
        assertFalse("进行中环不可用课程色", r.contains("if (live) color else palette.edge"))
    }

    @Test
    fun `胶囊与标签对齐主页面：开始色为实色混色，结束胶囊与标签为实色底`() {
        val r = renderer()
        assertTrue(r.contains("val pillTint = Accent.mixOn(palette.cardBase, color, WidgetTokens.PILL_TINT_ALPHA)"))
        assertTrue(r.contains("rv.setInt(START_BG[i], \"setColorFilter\", pillTint)"))
        assertFalse("开始胶囊不可透明叠玻璃（主页面是实色混色）", r.contains("rv.setFloat(START_BG[i], \"setAlpha\""))
        assertTrue("结束胶囊底应是 cw_sunken 实色", r.contains("rv.setInt(END_BG[i], \"setColorFilter\", palette.rootBg)"))
        assertTrue("标签底应是 surface 实色", r.contains("rv.setInt(KIND_BG[i], \"setColorFilter\", palette.cardBase)"))
        assertTrue(r.contains("rv.setInt(SRC_BG[i], \"setColorFilter\", palette.cardBase)"))
    }

    @Test
    fun `组件外框对齐 App 主页面：实色 rootBg 加系统圆角，无页面渐变`() {
        val r = renderer()
        assertTrue("外框应回到 Drawables.rootRound + rootBg 实色", r.contains("Drawables.rootRound(context, style.rootRadiusDp())") && r.contains("rv.setInt(R.id.w_bg, \"setColorFilter\", palette.rootBg)"))
        assertTrue("仍保留透明度滑杆的 setAlpha", r.contains("rv.setFloat(R.id.w_bg, \"setAlpha\""))
    }

    @Test
    fun `WidgetPalette 对齐 App 主页面 cw_colors：surface、card_ring、danger、danger_container`() {
        val light = WidgetPalette.of(false, 0)
        val dark = WidgetPalette.of(true, 0)
        assertEquals(0xFFFFFFFF.toInt(), light.cardBase)
        assertEquals(0xFF14181C.toInt(), dark.cardBase)
        assertEquals(0xFFFEF2F2.toInt(), light.dangerCard)
        assertEquals(0xFF2C1214.toInt(), dark.dangerCard)
        assertEquals(0xFFB91C1C.toInt(), light.danger)
        assertEquals(0xFFF87171.toInt(), dark.danger)
        assertEquals(Accent.mixOn(0xFFFFFFFF.toInt(), 0xFF14181C.toInt(), 0.10f), light.edge)
        assertEquals(Accent.mixOn(0xFF14181C.toInt(), 0xFFFFFFFF.toInt(), 0.10f), dark.edge)
    }

    @Test
    fun `旧的玻璃与页面渐变资源和方法已清理`() {
        val dd = drawables()
        assertFalse(dd.contains("fun glass("))
        assertFalse(dd.contains("fun tagGlass("))
        assertFalse(dd.contains("fun rootBackground("))
        val drawableDir = File(mainDir(), "res/drawable")
        val leftovers = drawableDir.listFiles()?.map { it.name }?.filter {
            it.startsWith("cw_glass_") || it.startsWith("cw_tag_glass_") || it.startsWith("cw_page_bg_")
        } ?: emptyList()
        assertTrue("旧玻璃资源应已移除：" + leftovers, leftovers.isEmpty())
    }
}