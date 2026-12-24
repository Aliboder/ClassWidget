package com.aliboder.classwidget.ui.update

import android.app.Activity
import android.app.Dialog
import android.widget.ScrollView
import android.widget.TextView
import com.aliboder.classwidget.BuildConfig
import com.aliboder.classwidget.data.StyleStore
import com.aliboder.classwidget.design.Accent
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.design.WidgetPalette
import com.aliboder.classwidget.sync.ReleaseInfo
import com.aliboder.classwidget.sync.UpdateInstaller
import com.aliboder.classwidget.ui.common.Sheet
import com.aliboder.classwidget.ui.common.pill

/** 自动提醒与手动检查共用。只有用户确认才下载，说明只展示服务端实际返回的版本信息。 */
object UpdateSheet {
    fun show(activity: Activity, info: ReleaseInfo): Dialog {
        val palette = WidgetPalette.of(ThemeMode.isDark(activity), StyleStore(activity).load().accentIndex)
        val version = info.versionName.ifBlank { info.versionCode.toString() }
        val size = if (info.size > 0) "  ·  " + android.text.format.Formatter.formatShortFileSize(activity, info.size) else ""
        val status = TextView(activity).apply {
            textSize = 14f
            setTextColor(palette.textVariant)
            text = "当前版本 " + BuildConfig.VERSION_NAME + size
        }
        lateinit var dialog: Dialog
        lateinit var action: TextView
        val view = Sheet.Builder(activity)
            .title("发现新版本 $version")
            .content(status)
            .buttons(
                primary = "立即更新",
                onPrimary = {
                    action.isEnabled = false
                    status.text = "正在下载安装包…"
                    UpdateInstaller(activity).downloadAndInstall(info, onLaunched = { dialog.dismiss() }) { message ->
                        action.isEnabled = true
                        status.text = message
                    }
                },
                secondary = "稍后",
                onSecondary = { dialog.dismiss() },
                onReady = {
                    action = it
                    it.background = activity.pill(palette.primary)
                    it.setTextColor(Accent.pickOn(palette.primary))
                }
            ).build()
        dialog = Sheet.show(activity, ScrollView(activity).apply { addView(view) })
        return dialog
    }
}
