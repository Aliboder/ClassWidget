package com.aliboder.classwidget

import com.aliboder.classwidget.sync.ReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInfoTest {

    private val ok = """{"ok":true,"versionCode":26120801,"versionName":"6.0","sha256":"abc","size":251439}"""

    @Test
    fun `解析正常返回`() {
        val info = ReleaseInfo.parse(ok)!!
        assertEquals(26120801, info.versionCode)
        assertEquals("6.0", info.versionName)
        assertEquals("abc", info.sha256)
        assertEquals(251439L, info.size)
    }

    @Test
    fun `失败响应返回 null`() {
        assertNull(ReleaseInfo.parse("""{"ok":false,"reason":"NO_META"}"""))
        assertNull(ReleaseInfo.parse("not json"))
        assertNull(ReleaseInfo.parse(""))
    }

    @Test
    fun `没有版本号视为无效`() {
        assertNull(ReleaseInfo.parse("""{"ok":true}"""))
    }

    @Test
    fun `比较版本号`() {
        val info = ReleaseInfo(100, "1.0", "", 0)
        assertTrue(ReleaseInfo.isNewer(99, info))
        assertFalse(ReleaseInfo.isNewer(100, info))
        assertFalse(ReleaseInfo.isNewer(101, info))
        assertFalse(ReleaseInfo.isNewer(1, null))
    }
}
