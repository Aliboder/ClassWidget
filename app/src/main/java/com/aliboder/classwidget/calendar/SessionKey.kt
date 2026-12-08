package com.aliboder.classwidget.calendar

import com.aliboder.classwidget.core.model.Session

/** 课程身份键：标题 + 起止 + 地点 + 教师（与 ICS UID 同思路，跨设备稳定） */
object SessionKey {

    fun of(s: Session): String {
        val raw = listOf(s.title, s.start.toString(), s.end.toString(), s.place, s.teacher)
            .joinToString("|")
        return md5(raw)
    }

    private fun md5(text: String): String {
        return try {
            val md = java.security.MessageDigest.getInstance("MD5")
            md.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }
}
