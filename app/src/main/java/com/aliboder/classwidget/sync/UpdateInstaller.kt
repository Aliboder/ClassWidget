package com.aliboder.classwidget.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * 下载新版本 APK 并拉起系统安装器。
 * ⚠️ 需要 REQUEST_INSTALL_PACKAGES；用户首次会看到系统的「允许安装未知应用」开关。
 */
class UpdateInstaller(private val context: Context) {

    fun downloadAndInstall(info: ReleaseInfo, onLaunched: () -> Unit, onError: (String) -> Unit) {
        val app = context.applicationContext
        io.execute {
            val dir = File(app.cacheDir, "updates").apply { mkdirs() }
            val apk = File(dir, "classwidget-" + info.versionCode + ".apk")
            try {
                download(info, apk)
                if (info.sha256.isNotEmpty() && !sha256Of(apk).equals(info.sha256, ignoreCase = true)) {
                    apk.delete()
                    post(app) { onError("安装包校验失败（sha256 不匹配），已丢弃") }
                    return@execute
                }
                val uri: Uri = FileProvider.getUriForFile(
                    app, app.packageName + ".fileprovider", apk
                )
                val intent = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
                post(app, onLaunched)
            } catch (e: Exception) {
                post(app) { onError("下载失败：" + (e.message ?: e.javaClass.simpleName)) }
            }
        }
    }

    private fun download(info: ReleaseInfo, dest: File) {
        val url = if (info.url.isNotEmpty()) info.url else Endpoints.apkDownload(context)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 60000
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP " + conn.responseCode)
            conn.inputStream.use { input -> dest.outputStream().use { out -> input.copyTo(out) } }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Of(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { String.format("%02x", it) }
    }

    private fun post(app: Context, block: () -> Unit) {
        android.os.Handler(app.mainLooper).post(block)
    }

    private companion object {
        val io = Executors.newSingleThreadExecutor()
    }
}
