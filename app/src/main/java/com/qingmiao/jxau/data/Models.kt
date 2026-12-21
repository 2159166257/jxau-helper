package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class WeekMode { ALL, ODD, EVEN }

data class PeriodTime(val start: String = "08:00", val end: String = "08:45") {
    fun toJson(): JSONObject = JSONObject().put("start", start).put("end", end)

    companion object {
        fun fromJson(o: JSONObject?) = PeriodTime(
            start = o?.optString("start", "08:00")?.ifBlank { "08:00" } ?: "08:00",
            end = o?.optString("end", "08:45")?.ifBlank { "08:45" } ?: "08:45",
        )
    }
}

data class Course(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val room: String = "",
    val teacher: String = "",
    val day: Int,
    val start: Int,
    val end: Int,
    val weeks: List<Int> = (1..16).toList(),
    val colorIndex: Int = 0,
    val credits: Double? = null,
    val note: String = "",
    val source: String = SOURCE_MANUAL,
) {
    fun activeIn(week: Int): Boolean = week in weeks

    fun weeksLabel(): String {
        val w = weeks.distinct().sorted()
        if (w.isEmpty()) return "未设置周次"
        if (w.size >= 3) {
            val oddSeq = w.first() % 2 == 1 && w.zipWithNext().all { (a, b) -> b - a == 2 }
            val evenSeq = w.first() % 2 == 0 && w.zipWithNext().all { (a, b) -> b - a == 2 }
            if (oddSeq) return "${w.first()}-${w.last()}单周"
            if (evenSeq) return "${w.first()}-${w.last()}双周"
        }
        val parts = mutableListOf<String>()
        var i = 0
        while (i < w.size) {
            var j = i
            while (j + 1 < w.size && w[j + 1] == w[j] + 1) j++
            parts += if (i == j) "${w[i]}" else "${w[i]}-${w[j]}"
            i = j + 1
        }
        return parts.joinToString(",") + "周"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("room", room)
        .put("teacher", teacher)
        .put("day", day)
        .put("start", start)
        .put("end", end)
        .put("weeks", JSONArray(weeks.distinct().sorted()))
        .put("colorIndex", colorIndex)
        .put("credits", credits ?: JSONObject.NULL)
        .put("note", note)
        .put("source", source)

    companion object {
        const val SOURCE_JW = "jw"
        const val SOURCE_MANUAL = "manual"

        fun fromJson(o: JSONObject): Course {
            val weeks = mutableListOf<Int>()
            o.optJSONArray("weeks")?.let { a -> for (i in 0 until a.length()) weeks += a.optInt(i) }
            val cr = if (o.isNull("credits")) null else o.optDouble("credits").takeIf { !it.isNaN() }
            return Course(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = o.optString("name"),
                room = o.optString("room"),
                teacher = o.optString("teacher"),
                day = o.optInt("day", 1).coerceIn(1, 7),
                start = o.optInt("start", 1).coerceIn(1, 12),
                end = o.optInt("end", 1).coerceIn(1, 12),
                weeks = weeks.distinct().sorted().ifEmpty { (1..16).toList() },
                colorIndex = o.optInt("colorIndex", 0).coerceIn(0, 9),
                credits = cr,
                note = o.optString("note"),
                source = o.optString("source", SOURCE_MANUAL),
            )
        }
    }
}

fun weeksFor(startWeek: Int, endWeek: Int, mode: WeekMode): List<Int> {
    val from = startWeek.coerceIn(1, 30)
    val to = endWeek.coerceIn(from, 30)
    return (from..to).filter {
        when (mode) {
            WeekMode.ALL -> true
            WeekMode.ODD -> it % 2 == 1
            WeekMode.EVEN -> it % 2 == 0
        }
    }
}

fun weekModeFor(weeks: List<Int>): WeekMode {
    val w = weeks.distinct()
    return when {
        w.isNotEmpty() && w.all { it % 2 == 1 } -> WeekMode.ODD
        w.isNotEmpty() && w.all { it % 2 == 0 } -> WeekMode.EVEN
        else -> WeekMode.ALL
    }
}

/**
 * 合并一次教务同步结果：真实账号下保留用户手动添加的课程，教务课程以本次远端结果为准；
 * 演示数据永远不会混入真实课表。
 */
fun mergeSyncedCourses(previous: PersistedState, remoteCourses: List<Course>): List<Course> {
    val manual = if (!previous.isDemo) previous.courses.filter { it.source == Course.SOURCE_MANUAL } else emptyList()
    return manual + remoteCourses
}

data class StudentProfile(
    val studentId: String = "",
    val name: String = "",
    val className: String = "",
    val major: String = "",
    val college: String = "",
) {
    val displayName: String get() = name.ifBlank { "江农同学" }
    fun toJson(): JSONObject = JSONObject()
        .put("studentId", studentId)
        .put("name", name)
        .put("className", className)
        .put("major", major)
        .put("college", college)

    companion object {
        fun fromJson(o: JSONObject?) = StudentProfile(
            studentId = o?.optString("studentId").orEmpty(),
            name = o?.optString("name").orEmpty(),
            className = o?.optString("className").orEmpty(),
            major = o?.optString("major").orEmpty(),
            college = o?.optString("college").orEmpty(),
        )
    }
}

data class SemesterInfo(
    val academicYear: String = "",
    val termName: String = "",
    val currentWeek: Int = 1,
    val totalWeeks: Int = 20,
    val currentXq: String = "",
    val planXq: String = "",
    val schoolName: String = "江西农业大学",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("academicYear", academicYear)
        .put("termName", termName)
        .put("currentWeek", currentWeek)
        .put("totalWeeks", totalWeeks)
        .put("currentXq", currentXq)
        .put("planXq", planXq)
        .put("schoolName", schoolName)

    companion object {
        fun fromJson(o: JSONObject?) = SemesterInfo(
            academicYear = o?.optString("academicYear").orEmpty(),
            termName = o?.optString("termName").orEmpty(),
            currentWeek = o?.optInt("currentWeek", 1)?.coerceIn(1, 30) ?: 1,
            totalWeeks = o?.optInt("totalWeeks", 20)?.coerceIn(1, 30) ?: 20,
            currentXq = o?.optString("currentXq").orEmpty(),
            planXq = o?.optString("planXq").orEmpty(),
            schoolName = o?.optString("schoolName")?.ifBlank { "江西农业大学" } ?: "江西农业大学",
        )
    }
}

data class GradeRecord(
    val id: String = UUID.randomUUID().toString(),
    val semester: String = "",
    val courseName: String = "",
    val scoreText: String = "",
    val usualScore: String = "",
    val examScore: String = "",
    val makeupScore: String = "",
    val retakeScore: String = "",
    val credits: Double = 0.0,
    val category: String = "",
    val hours: String = "",
) {
    val numericScore: Double? get() = scoreText.trim().toDoubleOrNull()
    val passed: Boolean
        get() {
            val n = numericScore
            if (n != null) return n >= 60.0
            val t = scoreText.trim()
            return t.isNotEmpty() && listOf("不及格", "不合格", "未通过", "缺考", "作弊").none { t.contains(it) }
        }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("semester", semester)
        .put("courseName", courseName)
        .put("scoreText", scoreText)
        .put("usualScore", usualScore)
        .put("examScore", examScore)
        .put("makeupScore", makeupScore)
        .put("retakeScore", retakeScore)
        .put("credits", credits)
        .put("category", category)
        .put("hours", hours)

    companion object {
        fun fromJson(o: JSONObject) = GradeRecord(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            semester = o.optString("semester"),
            courseName = o.optString("courseName"),
            scoreText = o.optString("scoreText"),
            usualScore = o.optString("usualScore"),
            examScore = o.optString("examScore"),
            makeupScore = o.optString("makeupScore"),
            retakeScore = o.optString("retakeScore"),
            credits = o.optDouble("credits", 0.0).let { if (it.isNaN()) 0.0 else it },
            category = o.optString("category"),
            hours = o.optString("hours"),
        )
    }
}

data class ExamRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val time: String = "",
    val room: String = "",
    val invigilator: String = "",
    val type: String = "",
    val audience: String = "",
    val category: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("time", time)
        .put("room", room)
        .put("invigilator", invigilator)
        .put("type", type)
        .put("audience", audience)
        .put("category", category)

    companion object {
        fun fromJson(o: JSONObject) = ExamRecord(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name"),
            time = o.optString("time"),
            room = o.optString("room"),
            invigilator = o.optString("invigilator"),
            type = o.optString("type"),
            audience = o.optString("audience"),
            category = o.optString("category"),
        )
    }
}

val DEFAULT_PERIOD_TIMES = listOf(
    PeriodTime("08:00", "08:45"),
    PeriodTime("08:55", "09:40"),
    PeriodTime("10:00", "10:45"),
    PeriodTime("10:55", "11:40"),
    PeriodTime("14:00", "14:45"),
    PeriodTime("14:55", "15:40"),
    PeriodTime("16:00", "16:45"),
    PeriodTime("16:55", "17:40"),
    PeriodTime("19:00", "19:45"),
    PeriodTime("19:55", "20:40"),
    PeriodTime("20:50", "21:35"),
    PeriodTime("21:45", "22:30"),
)

data class AppSettings(
    val darkMode: String = "system",
    val semesterStartDate: String = "",
    val totalWeeks: Int = 20,
    val periodTimes: List<PeriodTime> = DEFAULT_PERIOD_TIMES,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("darkMode", darkMode)
        .put("semesterStartDate", semesterStartDate)
        .put("totalWeeks", totalWeeks)
        .put("periodTimes", JSONArray().also { a -> periodTimes.forEach { a.put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject?): AppSettings {
            val periods = mutableListOf<PeriodTime>()
            o?.optJSONArray("periodTimes")?.let { a ->
                for (i in 0 until a.length()) periods += PeriodTime.fromJson(a.optJSONObject(i))
            }
            while (periods.size < 12) periods += DEFAULT_PERIOD_TIMES[periods.size]
            return AppSettings(
                darkMode = o?.optString("darkMode", "system")?.takeIf { it in setOf("system", "light", "dark") } ?: "system",
                semesterStartDate = o?.optString("semesterStartDate").orEmpty(),
                totalWeeks = o?.optInt("totalWeeks", 20)?.coerceIn(1, 30) ?: 20,
                periodTimes = periods.take(12),
            )
        }
    }
}

data class PersistedState(
    val profile: StudentProfile = StudentProfile(),
    val semester: SemesterInfo = SemesterInfo(),
    val courses: List<Course> = emptyList(),
    val grades: List<GradeRecord> = emptyList(),
    val exams: List<ExamRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isDemo: Boolean = false,
    val lastSyncAt: Long = 0L,
    val warnings: List<String> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("schema", 1)
        .put("profile", profile.toJson())
        .put("semester", semester.toJson())
        .put("courses", JSONArray().also { a -> courses.forEach { a.put(it.toJson()) } })
        .put("grades", JSONArray().also { a -> grades.forEach { a.put(it.toJson()) } })
        .put("exams", JSONArray().also { a -> exams.forEach { a.put(it.toJson()) } })
        .put("settings", settings.toJson())
        .put("isDemo", isDemo)
        .put("lastSyncAt", lastSyncAt)
        .put("warnings", JSONArray(warnings))

    companion object {
        fun fromJson(text: String): PersistedState? = runCatching {
            val o = JSONObject(text)
            val courses = mutableListOf<Course>()
            o.optJSONArray("courses")?.let { a -> for (i in 0 until a.length()) courses += Course.fromJson(a.getJSONObject(i)) }
            val grades = mutableListOf<GradeRecord>()
            o.optJSONArray("grades")?.let { a -> for (i in 0 until a.length()) grades += GradeRecord.fromJson(a.getJSONObject(i)) }
            val exams = mutableListOf<ExamRecord>()
            o.optJSONArray("exams")?.let { a -> for (i in 0 until a.length()) exams += ExamRecord.fromJson(a.getJSONObject(i)) }
            val warnings = mutableListOf<String>()
            o.optJSONArray("warnings")?.let { a -> for (i in 0 until a.length()) warnings += a.optString(i) }
            PersistedState(
                profile = StudentProfile.fromJson(o.optJSONObject("profile")),
                semester = SemesterInfo.fromJson(o.optJSONObject("semester")),
                courses = courses,
                grades = grades,
                exams = exams,
                settings = AppSettings.fromJson(o.optJSONObject("settings")),
                isDemo = o.optBoolean("isDemo", false),
                lastSyncAt = o.optLong("lastSyncAt", 0L),
                warnings = warnings,
            )
        }.getOrNull()
    }
}
