package com.aliboder.classwidget

import android.app.Application

/**
 * 应用入口。
 * ⛔ 不要在这里调 UiModeManager.setApplicationNightMode：
 *    它会把模式持久化钉死，系统切换深浅色时应用反而收不到配置变更。
 *    App 界面跟随系统即可（values / values-night 自动生效）。
 */
class ClassWidgetApp : Application()
