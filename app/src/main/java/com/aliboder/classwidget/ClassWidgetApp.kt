package com.aliboder.classwidget

import android.app.Application
import android.content.Context
import com.aliboder.classwidget.design.ThemeMode
import com.aliboder.classwidget.ui.update.AppUpdates

/** 应用入口：给 Application 套上用户选的主题（AUTO 时原样返回，跟随系统）。 */
class ClassWidgetApp : Application() {
    val updates by lazy { AppUpdates(this) }

    override fun onCreate() {
        super.onCreate()
        // 桌面组件在后台刷新不会触发网络检查，只有 Activity 进入前台才会触发。
        registerActivityLifecycleCallbacks(updates)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(ThemeMode.wrap(base))
    }
}
