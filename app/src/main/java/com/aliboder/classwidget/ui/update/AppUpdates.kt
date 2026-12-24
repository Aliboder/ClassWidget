package com.aliboder.classwidget.ui.update

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.os.Bundle
import android.view.ViewTreeObserver
import android.widget.Toast
import com.aliboder.classwidget.BuildConfig
import com.aliboder.classwidget.sync.UpdateChecker

/** 在主线程合并检查结果。只持有当前可交互的页面，后台、其他弹窗上方都不弹更新。 */
class AppUpdates(app: Application) : Application.ActivityLifecycleCallbacks {
    interface Host {
        fun showUpgradeHint(visible: Boolean)
    }

    private val prefs = app.getSharedPreferences("app_updates", Application.MODE_PRIVATE)
    private val session = UpdateSession(BuildConfig.VERSION_CODE, prefs.getInt("newer_code", 0))
    private val checker = UpdateChecker(app)
    private var resumed: Activity? = null
    private var dialog: Dialog? = null
    private val focus = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (focused) showPending()
    }

    fun checkManually() {
        if (dialog?.isShowing == true) return
        toast("正在检查更新…")
        if (session.checkManually()) check()
    }

    private fun check() {
        checker.checkAsync(BuildConfig.VERSION_CODE) { result ->
            val feedback = session.complete(result)
            if (result !is UpdateChecker.Result.Failed) {
                prefs.edit().putInt("newer_code", session.latestCode).apply()
            }
            (resumed as? Host)?.showUpgradeHint(session.hasUpdate)
            when (result) {
                is UpdateChecker.Result.Newer -> showPending()
                UpdateChecker.Result.Latest -> if (feedback) toast("已经是最新版本（" + BuildConfig.VERSION_NAME + "）")
                is UpdateChecker.Result.Failed -> if (feedback) toast(result.message)
            }
        }
    }

    private fun toast(text: String) {
        resumed?.let { Toast.makeText(it, text, Toast.LENGTH_SHORT).show() }
    }

    private fun showPending() {
        val activity = resumed ?: return
        if (activity.isFinishing || activity.isDestroyed || !activity.hasWindowFocus() || dialog?.isShowing == true) return
        val info = session.takePrompt() ?: return
        dialog = UpdateSheet.show(activity, info).apply {
            setOwnerActivity(activity)
            setOnDismissListener { if (dialog === it) dialog = null }
        }
    }

    override fun onActivityStarted(activity: Activity) {
        if (session.onStart(dialog?.isShowing == true)) check()
    }

    override fun onActivityResumed(activity: Activity) {
        resumed = activity
        (activity as? Host)?.showUpgradeHint(session.hasUpdate)
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        showPending()
    }

    override fun onActivityPaused(activity: Activity) {
        activity.window.decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
        if (resumed === activity) resumed = null
    }

    override fun onActivityStopped(activity: Activity) {
        session.onStop(activity.isChangingConfigurations)
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (dialog?.ownerActivity === activity) {
            dialog?.dismiss()
            dialog = null
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
