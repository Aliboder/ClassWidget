package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.ui.style.StyleDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleDraftTest {

    private val base = Style()

    @Test
    fun `改透明度只影响草稿`() {
        val d = StyleDraft(base).withAlpha(50)
        assertEquals(50, d.style.alpha)
        assertEquals(93, base.alpha)
    }

    @Test
    fun `圆角档位被夹在 0-3`() {
        val d = StyleDraft(base).withRootStep(9)
        assertTrue(d.style.rootRadiusStep in 0..3)
        assertEquals(32, d.style.rootRadiusDp())
    }

    @Test
    fun `强调色下标被夹在 0-7`() {
        assertEquals(7, StyleDraft(base).withAccent(99).style.accentIndex)
        assertEquals(0, StyleDraft(base).withAccent(-3).style.accentIndex)
    }

    @Test
    fun `开关各自独立`() {
        val d = StyleDraft(base).withPlace(false).withUpcoming(true)
        assertFalse(d.style.place)
        assertTrue(d.style.upcoming)
        assertTrue(d.style.teacher)
    }

    @Test
    fun `预览高度按档位换算`() {
        assertEquals(190, StyleDraft(base).withPreviewSize(1).previewHeightDp())
        assertEquals(344, StyleDraft(base).withPreviewSize(2).previewHeightDp())
        assertEquals(500, StyleDraft(base).withPreviewSize(99).previewHeightDp())
    }

    @Test
    fun `脏标记只看草稿与原件差异`() {
        val d = StyleDraft(base)
        assertFalse(d.isDirty(base))
        assertTrue(d.withAlpha(100).isDirty(base))
        assertTrue(d.withThemeMode(2).isDirty(base))
    }

    @Test
    fun `校准和恢复自动尺寸不影响字号主题和原始配置`() {
        val draft = StyleDraft(base).withFontFine(true).withFontCourse(115).withThemeMode(2)
        val calibrated = draft.withSize(340, 590)
        assertEquals(340, calibrated.style.sizeOverrideW)
        assertEquals(590, calibrated.style.sizeOverrideH)
        assertEquals(0, base.sizeOverrideH)
        assertEquals(draft, calibrated.withSize(0, 0))
    }
}
