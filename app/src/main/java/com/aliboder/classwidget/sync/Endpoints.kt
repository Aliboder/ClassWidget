package com.aliboder.classwidget.sync

import android.content.Context

/**
 * 服务端地址。默认值编译进包；需要换环境时用户不必等发版 —— 可在 prefs 里覆盖（排障用）。
 * ⚠️ 小程序接口不变：仍然是 GET /pair?code= 取 ICS。
 */
object Endpoints {
    private const val HOST = "https://stable-d4gw6sm881fb66040-1477658038.ap-shanghai.app.tcloudbase.com"

    const val PAIR = "$HOST/pair"

    /** 更新检查（S5 使用；apk 云函数加 ?meta=1） */
    const val APK_META = "$HOST/apk?meta=1"

    private const val PREFS = "classwidget_net"
    private const val KEY_HOST = "host"

    fun pairUrl(context: Context): String = host(context) + "/pair"

    fun apkMetaUrl(context: Context): String = host(context) + "/apk?meta=1"

    fun apkDownload(context: Context): String = host(context) + "/apk"

    private fun host(context: Context): String {
        val custom = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HOST, null)
        return if (custom.isNullOrBlank()) HOST else custom.trimEnd('/')
    }
}
