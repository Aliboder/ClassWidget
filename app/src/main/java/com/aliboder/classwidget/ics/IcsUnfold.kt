package com.aliboder.classwidget.ics

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale

/** ICS 文本的语法层：折行还原 + 属性名/值/参数提取。 */
object IcsUnfold {

    /** 折行还原：以空格或制表符开头的行是上一行的续行 */
    fun unfold(input: InputStream): List<String> {
        val out = ArrayList<String>()
        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        var cur: StringBuilder? = null
        reader.use { r ->
            while (true) {
                val raw = r.readLine() ?: break
                if (cur != null && (raw.startsWith(" ") || raw.startsWith("\t"))) {
                    cur.append(raw.substring(1))
                    continue
                }
                if (cur != null) out.add(cur.toString())
                cur = StringBuilder(raw)
            }
        }
        if (cur != null) out.add(cur.toString())
        return out
    }

    /** 'DTSTART;TZID=X:VALUE' → 'DTSTART' */
    fun nameOf(line: String): String {
        val colon = line.indexOf(':')
        if (colon < 0) return line.trim().uppercase(Locale.US)
        val head = line.substring(0, colon)
        val semi = head.indexOf(';')
        return (if (semi < 0) head else head.substring(0, semi)).trim().uppercase(Locale.US)
    }

    fun valueOf(line: String): String {
        val colon = line.indexOf(':')
        return if (colon < 0) "" else line.substring(colon + 1)
    }

    /** 取参数（如 TZID / VALUE）；没有返回 null */
    fun paramOf(line: String?, param: String): String? {
        if (line == null) return null
        val colon = line.indexOf(':')
        val head = if (colon < 0) line else line.substring(0, colon)
        val parts = head.split(";")
        for (i in 1 until parts.size) {
            val p = parts[i]
            val eq = p.indexOf('=')
            if (eq > 0 && p.substring(0, eq).trim().equals(param, ignoreCase = true)) {
                var v = p.substring(eq + 1).trim()
                if (v.length > 1 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length - 1)
                return v
            }
        }
        return null
    }

    /** ICS 转义还原：\\n → 换行，\\, \\; \\\\ → 原字符 */
    fun unescape(s: String?): String {
        if (s == null) return ""
        val b = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val n = s[i + 1]) {
                    'n', 'N' -> { b.append('\n'); i += 2 }
                    ',', ';', '\\' -> { b.append(n); i += 2 }
                    else -> { b.append(c); i++ }
                }
            } else {
                b.append(c)
                i++
            }
        }
        return b.toString()
    }
}
