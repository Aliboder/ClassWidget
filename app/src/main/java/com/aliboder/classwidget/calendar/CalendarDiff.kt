package com.aliboder.classwidget.calendar

import com.aliboder.classwidget.core.model.Session

/** 以「最新课表」为准算差异：新 key 插入、已有 key 更新、旧 key 不在新表里删除。 */
object CalendarDiff {

    data class Plan(
        val inserts: List<Session>,
        val updates: List<Session>,
        val deletes: List<String>
    )

    fun plan(sessions: List<Session>, known: List<String>): Plan {
        val knownSet = known.toSet()
        val nowKeys = sessions.map { SessionKey.of(it) }.toSet()
        val inserts = ArrayList<Session>()
        val updates = ArrayList<Session>()
        for (s in sessions) {
            if (knownSet.contains(SessionKey.of(s))) updates.add(s) else inserts.add(s)
        }
        return Plan(inserts, updates, known.filter { !nowKeys.contains(it) })
    }
}
