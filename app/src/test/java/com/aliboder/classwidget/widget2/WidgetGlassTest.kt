package com.aliboder.classwidget.widget2

import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.WidgetPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 玻璃对齐守卫（2026-12-19，7.35）：
 *   · 以小程序 timeline 现行 ui-glass regular 为唯一基准，不自行创造「更亮的外框玻璃」；
 *   · 卡面 / 标签只用 --c-lab-glass-regular-a/b 两段（浅 #ADFFFFFF→#7AF7FAFF，深 #A8282E39→#8512161E）；
 *   · 外框用 .home 的 --c-glass-bg-a/b 页面背景渐变（浅 #FCFDFF→#E2E9F3，深 #0F1418→#080A0D），不是玻璃描边；
 *   · 时间线标准玻璃现已删 sheen，组件也不再画顶部高光；环的 edge 对齐 lab-edge（浅 80%白+20%主题，深 #2B3138）。
 */
class WidgetGlassTest {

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

    private fun res(name: String): String = File(mainDir(), "res/drawable/" + name).readText(Charsets.UTF_8)
    private fun renderer(): String = File(mainDir(), "java/com/aliboder/classwidget/widget2/render/WidgetRenderer.kt").readText(Charsets.UTF_8)

    private fun assertTwoStop(xml: String, start: String, end: String, radius: Int, tag: String) {
        assertTrue(tag + " start 必须是 " + start, xml.contains("android:startColor=\"$start\""))
        assertTrue(tag + " end 必须是 " + end, xml.contains("android:endColor=\"$end\""))
        assertFalse(tag + " 不可自创第三档 centerColor", xml.contains("android:centerColor"))
        assertTrue(tag + " 圆角应为 " + radius + "dp", xml.contains("android:radius=\"$radius" + "dp\""))
        assertFalse(tag + " 不应依赖 @color/values-night", xml.contains("@color/") || xml.contains("?attr/"))
    }

    @Test
    fun `卡面玻璃只取小程序 regular 的两段渐变（150deg 取最近 135deg）`() {
        for (r in listOf(4, 8, 12, 16, 20, 24)) {
            val light = res("cw_glass_light_r" + r + ".xml")
            val dark = res("cw_glass_dark_r" + r + ".xml")
            assertTwoStop(light, "#ADFFFFFF", "#7AF7FAFF", r, "浅色卡面 r" + r)
            assertTwoStop(dark, "#A8282E39", "#8512161E", r, "深色卡面 r" + r)
            assertTrue("卡面渐变角度应为 Android 可用的最近值 135deg", light.contains("android:angle=\"135\""))
        }
    }

    @Test
    fun `标签玻璃与卡面同一套两段渐变`() {
        assertTwoStop(res("cw_tag_glass_light.xml"), "#ADFFFFFF", "#7AF7FAFF", 999, "浅色标签玻璃")
        assertTwoStop(res("cw_tag_glass_dark.xml"), "#A8282E39", "#8512161E", 999, "深色标签玻璃")
    }

    @Test
    fun `外框对齐时间线页背景渐变而不是自创玻璃描边`() {
        for (r in listOf(16, 20, 24, 32)) {
            for (dark in listOf(false, true)) {
                val tag = (if (dark) "深色" else "浅色") + "页背景 r" + r
                val xml = res("cw_page_bg_" + (if (dark) "dark" else "light") + "_r" + r + ".xml")
                if (dark) assertTwoStop(xml, "#0F1418", "#080A0D", r, tag)
                else assertTwoStop(xml, "#FCFDFF", "#E2E9F3", r, tag)
                assertTrue(tag + " 应对齐 .home 的 180deg（Android angle=270）", xml.contains("android:angle=\"270\""))
                assertFalse(tag + " 不应加自创亮边/玻璃描边", xml.contains("<stroke"))
            }
        }
        assertFalse("自创 cw_root_glass 资源应已移除", File(mainDir(), "res/drawable/cw_root_glass_light_r16.xml").exists())
    }

    @Test
    fun `renderer 用页面背景 rootBackground 且不再有顶部 sheen`() {
        val r = renderer()
        assertTrue("renderer 应使用 Drawables.rootBackground(...)", r.contains("Drawables.rootBackground(context, style.rootRadiusDp(), palette.dark)"))
        assertFalse("自创 rootGlass 调用应清除", r.contains("rootGlass"))
        assertFalse("renderer 不应再设置 SHEEN", r.contains("SHEEN"))
        assertFalse("renderer 不应引用 Drawables.sheen", r.contains("Drawables.sheen"))
        val layout = File(mainDir(), "res/layout/widget_schedule.xml").readText(Charsets.UTF_8)
        assertFalse("layout 不应再保留 w_sheenN 层", layout.contains("w_sheen"))
        assertFalse("cw_sheen 资源应移出（小程序玻璃已删 sheen）", File(mainDir(), "res/drawable/cw_sheen_light.xml").exists())
    }

    @Test
    fun `rootBackground 四档资源映射到 16 20 24 32 并继续跟随系统圆角`() {
        val d = File(mainDir(), "java/com/aliboder/classwidget/design/Drawables.kt").readText(Charsets.UTF_8)
        assertTrue(d.contains("ROOT_BG_RADII = intArrayOf(16, 20, 24, 32)"))
        for (r in listOf(16, 20, 24, 32)) {
            assertTrue("浅色页背景资源缺 r" + r, d.contains("R.drawable.cw_page_bg_light_r" + r))
            assertTrue("深色页背景资源缺 r" + r, d.contains("R.drawable.cw_page_bg_dark_r" + r))
        }
        assertTrue(d.contains("system_app_widget_background_radius"))
    }

    @Test
    fun `环描边 edge 对齐时间线 lab-edge 主题混色`() {
        val accent = Accent.color(0)
        val light = WidgetPalette.of(false, 0)
        val dark = WidgetPalette.of(true, 0)
        assertEquals(Accent.mixOn(0xFFFFFFFF.toInt(), accent, 0.20f), light.edge)
        assertEquals(0xFF2B3138.toInt(), dark.edge)
        assertEquals("edge 仍必须不透明（setColorFilter 限制）", 0xFF, (light.edge ushr 24) and 0xFF)
    }

    @Test
    fun `进行中高亮对齐时间线：fill 用课程色 38 透明、ring 用课程色而非主题主色`() {
        val r = renderer()
        assertTrue("进度填充应直接用课程色", r.contains("rv.setInt(FILL[i], \"setColorFilter\", color)"))
        assertTrue("进度填充应 setAlpha(0.38) 透出玻璃", r.contains("rv.setFloat(FILL[i], \"setAlpha\", WidgetTokens.FILL_ALPHA)"))
        assertFalse("不可再预混成不透明 cardBase 色", r.contains("Accent.mixOn(palette.cardBase, color, WidgetTokens.FILL_ALPHA)"))
        assertTrue("进行中环应为课程色", r.contains("rv.setInt(RING[i], \"setColorFilter\", if (live) color else palette.edge)"))
        assertFalse("进行中环不可用 primary", r.contains("if (live) palette.primary else palette.edge"))
    }

    @Test
    fun `开始胶囊对齐时间线：原色加 30 透明而非玻璃或预混实色`() {
        val r = renderer()
        assertTrue(r.contains("rv.setInt(START_BG[i], \"setColorFilter\", color)"))
        assertTrue(r.contains("rv.setFloat(START_BG[i], \"setAlpha\", WidgetTokens.PILL_TINT_ALPHA)"))
        assertFalse(r.contains("val pillTint = Accent.mixOn(palette.cardBase, color, WidgetTokens.PILL_TINT_ALPHA)"))
    }

    @Test
    fun `考试身份色对齐 timeline 的固定 EXAM #B91C1C（深浅相同）`() {
        assertEquals(0xFFB91C1C.toInt(), WidgetPalette.of(false, 0).danger)
        assertEquals(0xFFB91C1C.toInt(), WidgetPalette.of(true, 0).danger)
    }

    @Test
    fun `nowHint 已设置粗体与时间线 600 和 700 字重一致`() {
        val layout = File(mainDir(), "res/layout/widget_schedule.xml").readText(Charsets.UTF_8)
        val i = layout.indexOf("android:id=\"@+id/w_nowhint\"")
        assertTrue(i > 0)
        val block = layout.substring(i, Math.min(layout.length, i + 700))
        assertTrue("w_nowhint 应 android:textStyle=\"bold\"（对齐 600/700）", block.contains("android:textStyle=\"bold\""))
    }
}