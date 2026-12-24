package com.aliboder.classwidget

import com.aliboder.classwidget.sync.ReleaseInfo
import com.aliboder.classwidget.sync.UpdateChecker
import com.aliboder.classwidget.ui.update.UpdateSession
import org.junit.Assert.*
import org.junit.Test

class UpdateSessionTest {
    private val session = UpdateSession(100, 0)
    private val version = ReleaseInfo(101, "7.42", "abc", 299422)
    private val newer = UpdateChecker.Result.Newer(version)

    @Test
    fun `冷启动和重新进入各弹一次切换页面不重复`() {
        assertTrue(session.onStart(false))
        assertFalse(session.complete(newer))
        assertEquals(version, session.takePrompt())
        assertNull(session.takePrompt())
        assertTrue(session.hasUpdate)
        assertFalse(session.onStart(false))
        session.onStop(false)
        assertFalse(session.onStart(false))
        session.onStop(false)
        assertNull(session.takePrompt())
        session.onStop(false)
        assertTrue(session.onStart(false))
        session.complete(newer)
        assertEquals(version, session.takePrompt())
    }

    @Test
    fun `旋转和主题重建不再触发检查`() {
        session.onStart(false)
        session.onStop(true)
        session.complete(newer)
        assertFalse(session.onStart(false))
        assertEquals(version, session.takePrompt())
        session.onStop(true)
        assertFalse(session.onStart(false))
        assertNull(session.takePrompt())
    }

    @Test
    fun `慢请求合并手动检查且稍后仍可主动打开`() {
        session.onStart(false)
        assertFalse(session.checkManually())
        assertTrue(session.complete(newer))
        assertEquals(version, session.takePrompt())
        assertNull(session.takePrompt())
        assertTrue(session.checkManually())
        assertTrue(session.complete(newer))
        assertEquals(version, session.takePrompt())
    }

    @Test
    fun `后台完成不弹窗已有弹窗不叠加`() {
        session.onStart(false)
        session.onStop(false)
        session.complete(newer)
        assertNull(session.takePrompt())
        assertTrue(session.hasUpdate)
        session.onStart(true)
        session.complete(newer)
        assertNull(session.takePrompt())
    }

    @Test
    fun `断网保留可用更新且安装或服务端撤回后清除`() {
        val cached = UpdateSession(100, 101)
        assertTrue(cached.hasUpdate)
        cached.onStart(false)
        assertFalse(cached.complete(UpdateChecker.Result.Failed("离线")))
        assertTrue(cached.hasUpdate)
        assertNull(cached.takePrompt())
        cached.checkManually()
        assertTrue(cached.complete(UpdateChecker.Result.Latest))
        assertFalse(cached.hasUpdate)
        assertFalse(UpdateSession(101, 101).hasUpdate)
        assertFalse(UpdateSession(102, 101).hasUpdate)
    }

    @Test
    fun `离开再进入时复用未完成的检查`() {
        assertTrue(session.onStart(false))
        session.onStop(false)
        assertFalse(session.onStart(false))
        session.complete(newer)
        assertEquals(version, session.takePrompt())
        assertNull(session.takePrompt())
    }
}
