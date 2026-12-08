package com.aliboder.classwidget

import android.app.Application
import android.content.Context
import com.aliboder.classwidget.design.ThemeMode

/** 应用入口：给 Application 套上用户选的主题（AUTO 时原样返回，跟随系统）。 */
class ClassWidgetApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(ThemeMode.wrap(base))
    }
}
