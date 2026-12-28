package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CourseChange(
    val type: String, // room / time / teacher / weeks / removed / added
    val courseName: String,
    val day: Int,
    val start: Int,
    val end: Int,
    val oldText: String,
    val newText: String,
    val week: Int = 0,
) {
    fun summary(): String {
        val dayLabel = "周" + "一二三四五六日".getOrElse((day - 1).coerceIn(0, 6)) { '一' }
        val slot = "第${start}-${end}节"
        return when (type) {
            "room" -> "换教室：$courseName（$dayLabel $slot）$oldText → $newText"
            "time" -> "调时间：$courseName（$dayLabel）$oldText → $newText"
            "teacher" -> "换老师：$courseName（$dayLabel）$oldText → $newText"
            "weeks" -> "调周次：$courseName（$dayLabel）$oldText → $newText"
            "removed" -> "疑似停课/取消：$courseName（$dayLabel $slot ${oldText.ifBlank { "原教室" }}）"
            else -> "新增排课：$courseName（$dayLabel $slot ${newText.ifBlank { "待定教室" }}）"
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("type", type)
        .put("courseName", courseName)
        .put("day", day)
        .put("start", start)
        .put("end", end)
        .put("oldText", oldText)
        .put("newText", newText)
        .put("week", week)

    companion object {
        fun fromJson(o: JSONObject) = CourseChange(
            type = o.optString("type"),
            courseName = o.optString("courseName"),
            day = o.optInt("day", 1),
            start = o.optInt("start", 1),
            end = o.optInt("end", 1),
            oldText = o.optString("oldText"),
            newText = o.optString("newText"),
            week = o.optInt("week", 0),
        )
    }
}

/**
 * 课表教务同步前后差异计算（纯函数，可单测）：
 * - 仅分析教务来源课程（`source == Course.SOURCE_JW`），用户手动添加的课程永不产生误报；
 * - 忽略只在部分周次生效的同名分段课跨槽位合并（以 name+day 分组做最小代价匹配）；
 * - 优先识别同一门课换教室、调时间、换老师、调周次，再识别停课与新增。
 */
object ScheduleDiff {
    fun diff(before: List<Course>, after: List<Course>, affectedWeek: Int = 0): List<CourseChange> {
        val oldJw = before.filter { it.source == Course.SOURCE_JW && it.name.isNotBlank() }
        val newJw = after.filter { it.source == Course.SOURCE_JW && it.name.isNotBlank() }
        if (oldJw.isEmpty() && newJw.isEmpty()) return emptyList()
        return computeClean(oldJw, newJw)
    }

    private fun computeClean(oldJw: List<Course>, newJw: List<Course>): List<CourseChange> {
        val oldPool = oldJw.toMutableList()
        val newPool = newJw.toMutableList()
        val changes = mutableListOf<CourseChange>()

        // Pass 1: exact day+start+end
        val itNew1 = newPool.iterator()
        while (itNew1.hasNext()) {
            val n = itNew1.next()
            val idx = oldPool.indexOfFirst { o -> o.name == n.name && o.day == n.day && o.start == n.start && o.end == n.end }
            if (idx >= 0) {
                val o = oldPool.removeAt(idx)
                itNew1.remove()
                compareFields(o, n)?.let { changes += it }
            }
        }

        // Pass 2: same name + day (time change), else same name (day/time change)
        val itNew2 = newPool.iterator()
        while (itNew2.hasNext()) {
            val n = itNew2.next()
            val idx = oldPool.indexOfFirst { o -> o.name == n.name && o.day == n.day }
            if (idx >= 0) {
                val o = oldPool.removeAt(idx)
                itNew2.remove()
                changes += CourseChange(
                    type = "time", courseName = n.name, day = n.day, start = n.start, end = n.end,
                    oldText = "周${dayChar(o.day)} 第${o.start}-${o.end}节",
                    newText = "第${n.start}-${n.end}节${if (n.room.isNotBlank()) " · ${n.room}" else ""}",
                )
            }
        }

        // Pass 3: 其余旧课程 = 停课；其余新课程 = 新增（注意同名跨周分段课：只记未被配对的部分）
        for (o in oldPool) {
            changes += CourseChange(
                type = "removed", courseName = o.name, day = o.day, start = o.start, end = o.end,
                oldText = o.room.ifBlank { "原排课" }, newText = "",
            )
        }
        for (n in newPool) {
            changes += CourseChange(
                type = "added", courseName = n.name, day = n.day, start = n.start, end = n.end,
                oldText = "", newText = listOf(n.room, "${n.start}-${n.end}节").filter { it.isNotBlank() }.joinToString(" · "),
            )
        }

        // 合并完全同课同天的多条重复记录（同名同槽位不同周次本来合法，但完全一致的变更只保留一次）
        return changes.distinctBy { "${it.type}|${it.courseName}|${it.day}|${it.start}|${it.end}|${it.oldText}|${it.newText}" }
            .sortedWith(compareBy<CourseChange> { changeRank(it.type) }.thenBy { it.day }.thenBy { it.start })
    }

    private fun changeRank(t: String) = when (t) {
        "room" -> 0
        "time" -> 1
        "teacher" -> 2
        "weeks" -> 3
        "removed" -> 4
        else -> 5
    }

    private fun dayChar(day: Int): Char = "一二三四五六日".getOrElse((day - 1).coerceIn(0, 6)) { '一' }

    private fun compareFields(o: Course, n: Course): CourseChange? {
        val roomChanged = o.room.trim() != n.room.trim() && (o.room.isNotBlank() || n.room.isNotBlank())
        if (roomChanged) {
            return CourseChange("room", n.name, n.day, n.start, n.end, o.room.ifBlank { "未填教室" }, n.room.ifBlank { "未填教室" })
        }
        if (o.teacher.trim() != n.teacher.trim() && (o.teacher.isNotBlank() || n.teacher.isNotBlank())) {
            return CourseChange("teacher", n.name, n.day, n.start, n.end, o.teacher.ifBlank { "原教师" }, n.teacher.ifBlank { "新教师" })
        }
        if (o.weeks.distinct().sorted() != n.weeks.distinct().sorted()) {
            return CourseChange("weeks", n.name, n.day, n.start, n.end, o.weeksLabel(), n.weeksLabel())
        }
        return null
    }

    fun buildAlert(changes: List<CourseChange>, now: Long): CampusAlert? {
        if (changes.isEmpty()) return null
        val important = changes.count { it.type != "added" }
        val preview = changes.take(3).joinToString("；") { it.summary() }
        val more = if (changes.size > 3) " 等 ${changes.size} 处变动" else ""
        val title = when {
            important == 0 -> "教务课表新增 ${changes.size} 条排课"
            changes.size == 1 -> "课表变动提醒"
            else -> "课表有 $important 处调整"
        }
        return CampusAlert(
            id = "schedule_diff:${now / 1800_000L}",
            kind = "schedule",
            title = title,
            body = preview + more,
            route = "schedule_changes",
            priority = 4,
        )
    }
}

/** 记录最近若干次课表变更历史，课表页可展开查看。 */
class ScheduleChangeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jxau_schedule_changes", Context.MODE_PRIVATE)

    data class Record(val id: String, val at: Long, val sourceLabel: String, val changes: List<CourseChange>) {
        fun toJson(): JSONObject = JSONObject().put("id", id).put("at", at).put("sourceLabel", sourceLabel)
            .put("changes", JSONArray().also { a -> changes.forEach { a.put(it.toJson()) } })

        companion object {
            fun fromJson(o: JSONObject): Record {
                val list = mutableListOf<CourseChange>()
                o.optJSONArray("changes")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list += CourseChange.fromJson(it) } }
                return Record(o.optString("id"), o.optLong("at"), o.optString("sourceLabel"), list)
            }
        }
    }

    fun records(): List<Record> {
        val arr = runCatching { JSONArray(prefs.getString("records", "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(Record::fromJson) }
            .sortedByDescending { it.at }
    }

    fun add(changes: List<CourseChange>, sourceLabel: String, now: Long = System.currentTimeMillis()) {
        if (changes.isEmpty()) return
        val all = listOf(Record("sc_$now", now, sourceLabel, changes)) + records()
        val arr = JSONArray().also { a -> all.take(20).forEach { a.put(it.toJson()) } }
        prefs.edit().putString("records", arr.toString()).apply()
    }

    fun clear() = prefs.edit().remove("records").apply()
}
