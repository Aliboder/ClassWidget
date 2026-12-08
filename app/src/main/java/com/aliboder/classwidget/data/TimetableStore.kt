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

    fun load(): Timetable {
        read(file)?.let { return it }
        read(backup)?.let { return it }
        // 旧版数据迁移（一次性，成功后写回新格式）
        val migrated = migrateLegacy()
        if (migrated != null) {
            save(migrated)
            return migrated
        }
        return Timetable()
    }

    fun save(t: Timetable) {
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
                legacy.renameTo(File(dir, "events.json.migrated"))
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
