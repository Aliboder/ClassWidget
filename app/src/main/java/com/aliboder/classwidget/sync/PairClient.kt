package com.aliboder.classwidget.sync

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * 配对码拉取：GET /pair?code=，取走即删（服务端一次性）。
 * ⛔ 网络必须离开主线程：对外只暴露 [fetchAsync]（回调在主线程）。
 */
class PairClient(private val context: Context) {

    fun fetchAsync(code: String, onDone: (PairPayload) -> Unit) {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        io.execute {
            val result = fetch(app, code)
            main.post { onDone(result) }
        }
    }

    private fun fetch(app: Context, code: String): PairPayload {
        val url = Endpoints.pairUrl(app) + "?code=" + code
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 20000
                setRequestProperty("Accept", "application/json")
            }
            val status = conn.responseCode
            val stream: InputStream? = if (status in 200..399) conn.inputStream else conn.errorStream
            val body = stream?.let { readAll(it) } ?: ""
            PairPayload.parse(body, status)
        } catch (e: Exception) {
            PairPayload(false, reason = "NETWORK", message = "网络异常：" + shortMessage(e))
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

    private fun shortMessage(e: Exception): String {
        val s = e.message ?: e.javaClass.simpleName
        return if (s.length > 60) s.substring(0, 60) else s
    }

    private companion object {
        val io = Executors.newSingleThreadExecutor()
    }
}
