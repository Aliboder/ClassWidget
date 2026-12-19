package com.aliboder.classwidget.widget2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 玻璃质感守卫（2026-12-19，7.34）：
 *   · RemoteViews 不能拿壁纸做真 blur；玻璃只能由「半透明渐变 + 亮边 + 顶端高光」三层表达；
 *   · 卡片 / 标签用同一套 light-dark 三档半透明渐变；
 *   · 外框 16/20/24/32 四档都必须是带 1dp 亮边的玻璃，不再回退成不透明实色；
 *   · 外框玻璃不能再走 setColorFilter（SRC_ATOP 会把 alpha 渐变染成实色）。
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

    private fun assertGradient(xml: String, start: String, center: String, end: String, radius: Int, tag: String) {
        assertTrue(tag + " 缺三档渐变 start：" + start, xml.contains("android:startColor=\"$start\""))
        assertTrue(tag + " 缺三档渐变 center：" + center, xml.contains("android:centerColor=\"$center\""))
        assertTrue(tag + " 缺三档渐变 end：" + end, xml.contains("android:endColor=\"$end\""))
        assertTrue(tag + " 圆角应为 " + radius + "dp", xml.contains("android:radius=\"$radius" + "dp\""))
        assertFalse(tag + " 不应依赖 @color/values-night", xml.contains("@color/") || xml.contains("?attr/"))
    }

    @Test
    fun `卡片玻璃是半透明三档渐变（浅深各一套）`() {
        for (r in listOf(4, 8, 12, 16, 20, 24)) {
            assertGradient(res("cw_glass_light_r" + r + ".xml"), "#ADFFFFFF", "#94FFFFFF", "#7AF7FAFF", r, "浅色玻璃 r" + r)
            assertGradient(res("cw_glass_dark_r" + r + ".xml"), "#A8282E39", "#941D242E", "#8512161E", r, "深色玻璃 r" + r)
        }
    }

    @Test
    fun `标签玻璃复用卡片同一套半透明渐变`() {
        assertGradient(res("cw_tag_glass_light.xml"), "#ADFFFFFF", "#94FFFFFF", "#7AF7FAFF", 999, "浅色标签玻璃")
        assertGradient(res("cw_tag_glass_dark.xml"), "#A8282E39", "#941D242E", "#8512161E", 999, "深色标签玻璃")
    }

    @Test
    fun `外框玻璃覆盖四档圆角并带 1dp 亮边`() {
        for (r in listOf(16, 20, 24, 32)) {
            for (dark in listOf(false, true)) {
                val tag = (if (dark) "深色" else "浅色") + "外框玻璃 r" + r
                val xml = res("cw_root_glass_" + (if (dark) "dark" else "light") + "_r" + r + ".xml")
                if (dark) assertGradient(xml, "#A8282E39", "#941D242E", "#8512161E", r, tag)
                else assertGradient(xml, "#ADFFFFFF", "#94FFFFFF", "#7AF7FAFF", r, tag)
                assertTrue(tag + " 缺 1dp 亮边:", xml.contains("android:width=\"1dp\""))
                assertTrue(tag + " 缺亮边颜色", xml.contains("<stroke android:width=\"1dp\" android:color="))
            }
        }
    }

    @Test
    fun `外框玻璃由 renderer 直接换图，不再 setColorFilter`() {
        val renderer = File(mainDir(), "java/com/aliboder/classwidget/widget2/render/WidgetRenderer.kt").readText(Charsets.UTF_8)
        assertTrue("renderer 应使用 Drawables.rootGlass(...) 下发外框玻璃", renderer.contains("Drawables.rootGlass(context, style.rootRadiusDp(), palette.dark)"))
        assertFalse("外框玻璃不能再 setColorFilter(palette.rootBg)（会染实）", renderer.contains("\"setColorFilter\", palette.rootBg"))
    }

    @Test
    fun `rootGlass 四档资源存在且映射到 16 20 24 32`() {
        val drawables = File(mainDir(), "java/com/aliboder/classwidget/design/Drawables.kt").readText(Charsets.UTF_8)
        assertTrue("应声明 ROOT_GLASS_RADII = 16/20/24/32", drawables.contains("ROOT_GLASS_RADII = intArrayOf(16, 20, 24, 32)"))
        for (r in listOf(16, 20, 24, 32)) {
            assertTrue("浅色外框玻璃资源缺 r" + r, drawables.contains("R.drawable.cw_root_glass_light_r" + r))
            assertTrue("深色外框玻璃资源缺 r" + r, drawables.contains("R.drawable.cw_root_glass_dark_r" + r))
        }
        assertTrue("rootGlass 应仍跟系统圆角（API 31+）", drawables.contains("system_app_widget_background_radius"))
    }

    @Test
    fun `深色顶部高光比旧版更可见`() {
        assertTrue(res("cw_sheen_dark.xml").contains("#3DFFFFFF"))
        assertTrue(res("cw_sheen_light.xml").contains("#E0FFFFFF"))
    }
}