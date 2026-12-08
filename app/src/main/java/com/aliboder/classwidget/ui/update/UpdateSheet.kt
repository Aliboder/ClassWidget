package com.aliboder.classwidget.ui.update

import android.app.Activity
import android.app.Dialog
import android.widget.TextView
import com.aliboder.classwidget.BuildConfig
import com.aliboder.classwidget.R
import com.aliboder.classwidget.sync.ReleaseInfo
import com.aliboder.classwidget.sync.UpdateInstaller
import com.aliboder.classwidget.ui.common.Sheet

/**
 * 发现新版本（2026-12-08 整体重做）：
 *   标题 / 版本对比 / 包大小 / 更新说明 / 主按钮「立即更新」（点击后原地显示下载进度）/ 次按钮「稍后」。
 */
object UpdateSheet {

    fun show(activity: Activity, info: ReleaseInfo) {
        val dp = { v: Int -> Sheet.dp(activity, v) }
        var dlg: Dialog? = null
        var status: TextView? = null

        val sizeText = if (info.size > 0) String.format("%.1f MB", info.size / 1048576.0) else "未知大小"
        val sub = "当前 " + BuildConfig.VERSION_NAME + " → 新版本 " + info.versionName + "（" + sizeText + "）"

        val builder = Sheet.Builder(activity)
            .title("发现新版本")
            .subtitle(sub)
            .content(TextView(activity).apply {
                text = "更新内容：修复已知问题、优化桌面组件与样式同步。" + System.lineSeparator() + "安装包将安全下载并校验后再安装。"
                textSize = 13f
                setTextColor(activity.getColor(R.color.cw_on_surface_variant))
                setLineSpacing(dp(3).toFloat(), 1f)
            })

        val statusView = TextView(activity).apply {
            textSize = 12f
            setTextColor(activity.getColor(R.color.cw_primary))
            setPadding(0, dp(10), 0, 0)
        }
        status = statusView
        builder.content(statusView)

        val view = builder.buttons(
            primary = "立即更新",
            onPrimary = {
                statusView.text = "正在下载…"
                UpdateInstaller(activity).downloadAndInstall(info) { msg ->
                    statusView.text = msg
                }
            },
            secondary = "稍后",
            onSecondary = { dlg?.dismiss() },
            onReady = { }
        ).build()

        dlg = Sheet.show(activity, view)
    }
}
