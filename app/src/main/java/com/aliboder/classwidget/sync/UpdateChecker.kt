package com.aliboder.classwidget.sync

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** 更新检查：GET apk?meta=1 → 比版本号。网络一律离开主线程。 */
class UpdateChecker(private val context: Context) {

    sealed class Result {
        data class Newer(val info: ReleaseInfo) : Result()
        object Latest : Result()
        data class Failed(val message: String) : Result()
    }

    fun checkAsync(currentCode: Int, onDone: (Result) -> Unit) {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        io.execute {
            val result = check(app, currentCode)
            main.post { onDone(result) }
        }
    }

    private fun check(app: Context, currentCode: Int): Result {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(Endpoints.apkMetaUrl(app)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 12000
                setRequestProperty("Accept", "application/json")
            }
            val status = conn.responseCode
            if (status == 404) return Result.Failed("服务器还没有发布版本信息（请先按发版清单生成 meta）")
            if (status !in 200..299) return Result.Failed("服务器无响应（" + status + "）")
            val body = readAll(conn.inputStream)
            val info = ReleaseInfo.parse(body) ?: return Result.Failed("版本信息解析失败（返回体不是 meta JSON）")
            if (ReleaseInfo.isNewer(currentCode, info)) Result.Newer(info) else Result.Latest
        } catch (e: Exception) {
            Result.Failed("网络异常：" + (e.message ?: e.javaClass.simpleName))
        } finally {
            conn?.disconnect()
        }
    }

    private fun readAll(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        input.use {
            while (true) {
                val n = it.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
            }
        }
        return out.toString("UTF-8")
    }

    private companion object {
        val io = Executors.newSingleThreadExecutor()
    }
}
