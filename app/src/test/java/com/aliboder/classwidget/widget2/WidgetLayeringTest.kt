package com.aliboder.classwidget.widget2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * 分层守卫（用源码 grep 断言，防止以后又写回魔法值）：
 *   · 渲染器不得出现 Color.rgb / 魔法色值（颜色只从 WidgetPalette / CourseColors 取）；
 *   · 尺寸下发只允许 COMPLEX_UNIT_DIP（换成 PX 会在换密度宿主上错位）。
 */
class WidgetLayeringTest {

    private fun widget2Dir(): File {
        listOf(
            File("src/main/java/com/aliboder/classwidget/widget2"),
            File("app/src/main/java/com/aliboder/classwidget/widget2")
        ).firstOrNull { it.isDirectory }?.let { return it }

        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val inApp = File(dir, "src/main/java/com/aliboder/classwidget/widget2")
            if (inApp.isDirectory) return inApp
            val inRoot = File(dir, "app/src/main/java/com/aliboder/classwidget/widget2")
            if (inRoot.isDirectory) return inRoot
            dir = dir.parentFile
        }
        throw AssertionError("找不到 widget2 源码目录，user.dir=" + (System.getProperty("user.dir") ?: "."))
    }

    private fun allSources(): List<File> =
        widget2Dir().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    @Test
    fun `渲染器不得出现魔法色值`() {
        val renderer = File(widget2Dir(), "render/WidgetRenderer.kt")
        assertTrue("渲染器文件不存在：" + renderer.absolutePath, renderer.isFile)
        val text = renderer.readText(Charsets.UTF_8)
        assertFalse("渲染器不得直接调用 Color.rgb", text.contains("Color.rgb"))
        assertFalse("渲染器不得 parseColor", text.contains("parseColor"))
        assertFalse("渲染器不得 import android.graphics.Color", text.contains("android.graphics.Color"))
        val magic = Regex("0x[0-9A-Fa-f]{6,8}")
        val found = magic.find(text)
        if (found != null) fail("渲染器出现魔法色值：" + found.value)
    }

    @Test
    fun `尺寸下发只允许 DIP`() {
        var calls = 0
        for (file in allSources()) {
            file.readLines(Charsets.UTF_8).forEachIndexed { index, line ->
                if (line.contains("COMPLEX_UNIT_PX")) {
                    fail(file.name + ":" + (index + 1) + " 出现 COMPLEX_UNIT_PX：" + line.trim())
                }
                if (line.contains("setViewLayoutWidth(") || line.contains("setViewLayoutHeight(")) {
                    calls++
                    assertTrue(
                        file.name + ":" + (index + 1) + " 的尺寸下发必须显式用 COMPLEX_UNIT_DIP：" + line.trim(),
                        line.contains("COMPLEX_UNIT_DIP")
                    )
                }
            }
        }
        assertTrue("没有扫描到任何 setViewLayoutWidth/Height，测试失效", calls > 0)
    }
}
