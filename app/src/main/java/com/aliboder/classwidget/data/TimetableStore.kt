package com.aliboder.classwidget.data

import android.content.Context
import android.util.Log
import com.aliboder.classwidget.core.model.Timetable
import java.io.File

/**
 * 课表落盘：filesDir/timetable.json（原子写 + .bak 备份 + 旧 events.json 自动迁移）。
 * ⛔ 不许直接覆写：先写 .tmp → rename，断电不会留下半个文件；旧文件留一份 .bak。
 */
class TimetableStore(context: Context) {
    private val dir: File = context.applicationContext.filesDir
    private val file = File(dir, FILE)
    private val backup = File(dir, "$FILE.bak")
    private val legacy = File(dir, "events.json")

    /** 旧版数据仍在写入（重写过渡期：旧 UI 还走 EventStore）→ 取**较新**的一份 */
    fun load(): Timetable {
        return enrich(loadRaw())
    }

    /** 没有 ICS 下发色时，用「整学期课名集合」贪心分配（与小程序同一算法） */
    private fun enrich(t: Timetable): Timetable {
        if (t.sessions.isEmpty()) return t
        if (t.sessions.none { it.color.isEmpty() }) return t
        val map = com.aliboder.classwidget.design.CourseColors.buildColorMap(
            t.sessions.map { it.title }.distinct()
        )
        val fixed = t.sessions.map { s ->
            if (s.color.isNotEmpty()) s
            else s.copy(color = formatHex(map[s.title] ?: 0))
        }
        return t.copy(sessions = fixed)
    }

    private fun formatHex(c: Int): String = String.format("#%06X", c and 0xFFFFFF)

    private fun loadRaw(): Timetable {
        val newTime = maxOf(file.lastModified(), backup.lastModified())
        val legacyTime = if (legacy.exists()) legacy.lastModified() else 0L
        if (legacy.exists() && legacyTime > newTime) {
            val migrated = migrateLegacy()
            if (migrated != null) {
                save(migrated)
                return migrated
            }
        }
        read(file)?.let { return it }
        read(backup)?.let { return it }
        val migrated = migrateLegacy()
        if (migrated != null) {
            save(migrated)
            return migrated
        }
        return Timetable()
    }

    fun save(t: Timetable) {
        // 学期开始日：优先用 ICS 的 X-CW-SEMESTER-START（IcsReader.parse 返回，导入时传入）；
        // 没有才退回「最早一节课所在周的周一」兜底。不再读全局 IcsMeta（会串上一次的起点）；
        // 也不能直接用最早一节课的日期（若首课不是周一，整学期周次会偏 1 周）。
        val fixed = if (t.semesterStart.isNotEmpty()) t else {
            val start = t.sessions.minOfOrNull { it.start }?.let {
                com.aliboder.classwidget.core.time.Dates.dayIso(
                    com.aliboder.classwidget.core.time.Dates.mondayOf(it)
                )
            } ?: ""
            t.copy(semesterStart = start)
        }
        saveInternal(fixed)
    }

    private fun saveInternal(t: Timetable) {
        val payload = TimetableJson.encode(t)
        try {
            if (file.exists()) {
                file.copyTo(backup, overwrite = true)
            }
            val tmp = File(dir, "$FILE.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (file.exists() && !file.delete()) Log.w(TAG, "旧文件删除失败，直接覆盖")
            if (!tmp.renameTo(file)) {
                file.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "保存课表失败", e)
        }
    }

    fun clear() {
        file.delete()
        backup.delete()
        legacy.delete()
    }

    fun exists(): Boolean = file.exists() || backup.exists() || legacy.exists()

    private fun read(f: File): Timetable? {
        if (!f.exists()) return null
        return try {
            TimetableJson.decode(f.readText(Charsets.UTF_8))?.takeIf { it.sessions.isNotEmpty() }
        } catch (e: Exception) {
            Log.e(TAG, "读取课表失败：${f.name}", e)
            null
        }
    }

    private fun migrateLegacy(): Timetable? {
        if (!legacy.exists()) return null
        return try {
            val t = TimetableJson.decodeLegacy(legacy.readText(Charsets.UTF_8))
            if (t != null && t.sessions.isNotEmpty()) {
                // ⚠️ 不重命名/不删除：重写过渡期旧 UI 还要读它；等 S3 删掉旧 UI 后再清理
                t
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "旧数据迁移失败（保留原文件）", e)
            null
        }
    }

    companion object {
        private const val TAG = "TimetableStore"
        private const val FILE = "timetable.json"
    }
}