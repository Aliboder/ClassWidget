package com.aliboder.classwidget.design

/**
 * 课程色（1:1 移植小程序 miniprogram/theme/palette.js）。
 *
 * 为什么必须原样移植：小程序不是"课名取模"，而是**学期内贪心分配** ——
 *   课名 hash 定起点、冲突往后线性探测，结果取决于"该学期有哪些课"。
 * 端上若用别的算法，同一门课就会换色（物理在小程序是红、在 App 是橙）。
 * 优先级：ICS 下发的 X-CW-COLOR > 本文件的映射 > 单课名取模。
 */
object CourseColors {

    /** 18 色，顺序与小程序一致（红→橙→黄→绿→青→蓝→紫→品红） */
    private val PALETTE = intArrayOf(
        0xFF96003A.toInt(), 0xFFC00021.toInt(), 0xFFD62200.toInt(), 0xFF990000.toInt(),
        0xFFAE3600.toInt(), 0xFFB15E00.toInt(), 0xFF696A00.toInt(), 0xFF006200.toInt(),
        0xFF007B3F.toInt(), 0xFF005583.toInt(), 0xFF0065C0.toInt(), 0xFF2467F2.toInt(),
        0xFF3C27C0.toInt(), 0xFF6D37D2.toInt(), 0xFF9840D5.toInt(), 0xFF7F0090.toInt(),
        0xFFA9008E.toInt(), 0xFFCB1981.toInt()
    )

    /** 课名规范化（全角→半角、去空白/零宽）—— 与小程序 normalizeName 完全一致 */
    fun normalizeName(raw: String?): String {
        var s = raw ?: ""
        s = s.replace(Regex("[\u200B-\u200D\uFEFF\u00A0]"), "")
        s = s.replace("（", "(").replace("）", ")")
        s = s.replace("：", ":").replace("，", ",")
        s = s.replace("；", ";").replace("、", ",")
        val sb = StringBuilder()
        for (ch in s) {
            val c = ch.code
            sb.append(if (c in 0xFF01..0xFF5E) (c - 0xFEE0).toChar() else ch)
        }
        return sb.toString().replace(Regex("\\s+"), "")
    }

    private fun mix32(x: Int): Int {
        var h = x
        h = h xor (h ushr 16)
        h *= -0x7A143595   // 0x85ebca6b
        h = h xor (h ushr 13)
        h *= -0x3D4D51CB   // 0xc2b2ae35
        h = h xor (h ushr 16)
        return h
    }

    fun hashOfName(name: String): Int {
        val s = normalizeName(name)
        var h = 0
        for (ch in s) h = h * 131 + ch.code
        return mix32(h)
    }

    fun colorOfName(name: String): Int {
        val idx = (hashOfName(name) % PALETTE.size + PALETTE.size) % PALETTE.size
        return PALETTE[idx]
    }

    /** 学期内贪心分配：与小程序 buildColorMap 同结果（同名同色、尽量不撞色） */
    fun buildColorMap(names: List<String>): Map<String, Int> {
        val uniq = ArrayList<String>()
        val seen = HashSet<String>()
        for (n in names) {
            if (n.isEmpty() || normalizeName(n).isEmpty()) continue
            if (seen.add(n)) uniq.add(n)
        }
        uniq.sortWith(compareBy({ hashOfName(it) }, { it }))
        val used = HashSet<Int>()
        val map = HashMap<String, Int>()
        for (name in uniq) {
            val start = (hashOfName(name) % PALETTE.size + PALETTE.size) % PALETTE.size
            var picked = PALETTE[start]
            for (k in PALETTE.indices) {
                val c = PALETTE[(start + k) % PALETTE.size]
                if (!used.contains(c)) { picked = c; break }
            }
            used.add(picked)
            map[name] = picked
        }
        return map
    }
}
