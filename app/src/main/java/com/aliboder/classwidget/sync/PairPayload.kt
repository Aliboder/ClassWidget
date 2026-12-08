package com.aliboder.classwidget.sync

import org.json.JSONObject

/** /pair 的返回体（v1：只有 ics）。字段缺失一律按失败处理，不猜。 */
data class PairPayload(
    val ok: Boolean,
    val ics: String = "",
    val name: String = "课表.ics",
    val reason: String = "",
    val message: String = ""
) {
    companion object {
        fun parse(body: String, httpStatus: Int): PairPayload {
            if (body.isBlank()) {
                return fail(httpStatus, if (httpStatus == 404) "NOT_FOUND" else "HTTP_$httpStatus")
            }
            return try {
                val o = JSONObject(body)
                if (o.optBoolean("ok", false)) {
                    val ics = o.optString("ics", "")
                    if (ics.isEmpty()) PairPayload(false, reason = "EMPTY", message = "服务器返回的课表是空的")
                    else PairPayload(true, ics = ics, name = o.optString("name", "课表.ics"))
                } else {
                    val reason = o.optString("reason", "")
                    val message = o.optString("message", "").ifEmpty { defaultMessage(reason, httpStatus) }
                    PairPayload(false, reason = reason, message = message)
                }
            } catch (e: Exception) {
                fail(httpStatus, "BAD_BODY")
            }
        }

        private fun fail(status: Int, reason: String) =
            PairPayload(false, reason = reason, message = defaultMessage(reason, status))

        private fun defaultMessage(reason: String, status: Int): String = when (reason) {
            "EXPIRED" -> "配对码已过期，请在小程序里重新生成"
            "NOT_FOUND" -> "配对码不存在或已被使用"
            "BAD_CODE" -> "配对码应为 6 位数字"
            "EMPTY" -> "服务器返回的课表是空的"
            "NOT_FOUND_HTTP" -> "服务器无响应（$status）"
            else -> "获取失败（$status）"
        }
    }
}
