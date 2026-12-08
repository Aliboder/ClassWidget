package com.aliboder.classwidget

import com.aliboder.classwidget.data.Style
import com.aliboder.classwidget.design.Theme
import com.aliboder.classwidget.ui.style.StyleDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleDraftTest {

    private val base = Style()

    @Test
    fun `改透明度只影响草稿`() {
        val d = StyleDraft(base, Theme.AUTO).withAlpha(50)
        assertEquals(50, d.style.alpha)
        assertEquals(93, base.alpha)
    }

    @Test
    fun `圆角档位被夹在 0-3`() {
        val d = StyleDraft(base, Theme.AUTO).withRootStep(9)
        assertTrue(d.style.rootRadiusStep in 0..3)
        assertEquals(32, d.style.rootRadiusDp())
    }

    @Test
    fun `强调色下标被夹在 0-7`() {
        assertEquals(7, StyleDraft(base, Theme.AUTO).withAccent(99).style.accentIndex)
        assertEquals(0, StyleDraft(base, Theme.AUTO).withAccent(-3).style.accentIndex)
    }

    @Test
    fun `开关各自独立`() {
        val d = StyleDraft(base, Theme.AUTO).withPlace(false).withUpcoming(true)
        assertFalse(d.style.place)
        assertTrue(d.style.upcoming)
        assertTrue(d.style.teacher)
    }

    @Test
    fun `预览高度按档位换算`() {
        assertEquals(190, StyleDraft(base, Theme.AUTO).withPreviewSize(1).previewHeightDp())
        assertEquals(344, StyleDraft(base, Theme.AUTO).withPreviewSize(2).previewHeightDp())
        assertEquals(500, StyleDraft(base, Theme.AUTO).withPreviewSize(99).previewHeightDp())
    }

    @Test
    fun `脏标记只看草稿与原件差异`() {
        val d = StyleDraft(base, Theme.AUTO)
        assertFalse(d.isDirty(base, Theme.AUTO))
        assertTrue(d.withAlpha(100).isDirty(base, Theme.AUTO))
        assertTrue(d.withThemeMode(Theme.DARK).isDirty(base, Theme.AUTO))
    }
}
