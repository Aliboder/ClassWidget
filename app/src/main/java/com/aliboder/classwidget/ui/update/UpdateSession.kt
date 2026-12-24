package com.aliboder.classwidget.ui.update

import com.aliboder.classwidget.sync.ReleaseInfo
import com.aliboder.classwidget.sync.UpdateChecker

/** 仅随 App 进出前台开启一轮检查。页面切换、主题重建和手动检查共用同一请求。 */
internal class UpdateSession(private val currentCode: Int, cachedCode: Int) {
    private var started = 0
    private var foreground = false
    private var checking = false
    private var manual = false
    private var promptOnSuccess = false
    private var pending: ReleaseInfo? = null
    var latestCode = cachedCode.takeIf { it > currentCode } ?: 0
        private set
    val hasUpdate get() = latestCode > currentCode

    /** 返回 true 才需要发起请求。上次弹窗还在时允许刷新角标，不再叠一层弹窗。 */
    fun onStart(dialogVisible: Boolean): Boolean {
        started++
        if (foreground) return false
        foreground = true
        promptOnSuccess = !dialogVisible
        return begin()
    }

    fun onStop(changingConfiguration: Boolean) {
        started--
        if (started == 0 && !changingConfiguration) {
            foreground = false
            pending = null
            manual = false
        }
    }

    fun checkManually(): Boolean {
        manual = true
        promptOnSuccess = true
        return begin()
    }

    private fun begin(): Boolean {
        if (checking) return false
        checking = true
        return true
    }

    /** 返回是否需要给手动操作反馈。网络失败保留上次确认过的升级标记。 */
    fun complete(result: UpdateChecker.Result): Boolean {
        checking = false
        val feedback = foreground && manual
        manual = false
        pending = null
        when (result) {
            is UpdateChecker.Result.Newer -> {
                latestCode = result.info.versionCode
                if (foreground && hasUpdate && promptOnSuccess) pending = result.info
            }
            UpdateChecker.Result.Latest -> latestCode = 0
            is UpdateChecker.Result.Failed -> Unit
        }
        return feedback
    }

    fun takePrompt(): ReleaseInfo? = pending.also { pending = null }
}
