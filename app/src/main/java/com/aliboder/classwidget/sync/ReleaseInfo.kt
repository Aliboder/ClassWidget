package com.aliboder.classwidget.sync

import org.json.JSONObject

/**
 * `apk?meta=1` 的返回体（**只有元数据，不含包体**）。
 * 解析放在这里且是纯函数 → 可以直接单测。
 */
data class ReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val sha256: String,
    val size: Long,
    /** 下载地址；为空时回落 Endpoints.apkDownload() */
    val url: String = ""
) {
    companion object {
        fun parse(body: String): ReleaseInfo? {
            return try {
            val o = JSONObject(body)
            if (!o.optBoolean("ok", false)) return null
            val code = o.optInt("versionCode", 0)
            if (code <= 0) return null
            ReleaseInfo(
                versionCode = code,
                versionName = o.optString("versionName", ""),
                sha256 = o.optString("sha256", ""),
                size = o.optLong("size", 0L),
                url = o.optString("url", "")
            )
            } catch (e: Exception) {
                null
            }
        }

        /** 远端版本是否比当前新 */
        fun isNewer(currentCode: Int, latest: ReleaseInfo?): Boolean =
            latest != null && latest.versionCode > currentCode
    }
}
