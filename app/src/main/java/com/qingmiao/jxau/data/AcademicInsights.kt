package com.qingmiao.jxau.data

/**
 * v2.16.0 教务深度分析：
 *  - 可配置 GPA 口径（全部课程 / 按学分 / 剔除通识与素质拓展）；
 *  - 挂科与重修/补考标记；
 *  - 课表按周次与星期检测时间冲突。
 * 纯函数实现，供 JVM 单测与界面共同使用。
 */
object AcademicInsights {
    enum class GpaScope(val label: String) {
        ALL("全部课程"),
        CREDITED("仅计学分课程"),
        MAJOR("剔除通识/公选"),
    }

    const val GENERAL_EDUCATION_KEYWORD = "通识"
    private val GENERAL_KEYWORDS = listOf("通识", "公选", "选修", "素质拓展", "创新创业", "体育", "军事理论", "职业生涯", "心理健康", "劳动教育")
    private val RETAKE_KEYWORDS = listOf("重修", "补考", "补考成绩")
    private val GENERAL_CATEGORY_KEYWORDS = listOf("通识", "公选", "选修", "素质", "公共")

    fun isGeneralEducation(grade: GradeRecord): Boolean {
        val text = (grade.category + " " + grade.courseName).lowercase()
        return GENERAL_KEYWORDS.any { text.contains(it.lowercase()) }
    }

    fun isRetakeOrMakeup(grade: GradeRecord): Boolean {
        val text = (grade.makeupScore + " " + grade.retakeScore).trim()
        return text.isNotEmpty() || RETAKE_KEYWORDS.any { grade.courseName.contains(it) }
    }

    fun failedGrades(grades: List<GradeRecord>): List<GradeRecord> = grades.filter { !it.passed }

    fun retakeGrades(grades: List<GradeRecord>): List<GradeRecord> = grades.filter(::isRetakeOrMakeup)

    fun courseKey(courseName: String): String = courseName.trim().replace(Regex("[（(].*?[）)]"), "").trim()

    fun gradeGroups(grades: List<GradeRecord>): Map<String, List<GradeRecord>> =
        grades.groupBy { courseKey(it.courseName) }.filterValues { it.size > 1 }

    fun scopeGrades(grades: List<GradeRecord>, scope: GpaScope): List<GradeRecord> = when (scope) {
        GpaScope.ALL -> grades.filter { it.numericScore != null }
        GpaScope.CREDITED -> grades.filter { it.numericScore != null && it.credits > 0.0 }
        GpaScope.MAJOR -> grades.filter { it.numericScore != null && it.credits > 0.0 && !isGeneralEducation(it) }
    }

    data class GpaResult(
        val scope: GpaScope,
        val courses: Int,
        val credits: Double,
        val weightedAverage: Double?,
        val simpleAverage: Double?,
        val gpa4: Double?,
        val gpa5: Double?,
    )

    fun computeGpa(grades: List<GradeRecord>, scope: GpaScope): GpaResult {
        val pool = scopeGrades(grades, scope)
        val numeric = pool.mapNotNull { it.numericScore }
        val credited = pool.filter { it.credits > 0.0 }
        val creditSum = credited.sumOf { it.credits }
        fun avg(point: (Double) -> Double): Double? =
            if (credited.isEmpty() || creditSum <= 0.0) null else credited.sumOf { point(it.numericScore ?: 0.0) * it.credits } / creditSum
        return GpaResult(
            scope = scope,
            courses = pool.size,
            credits = creditSum,
            weightedAverage = if (numeric.isEmpty()) null else if (credited.isNotEmpty() && creditSum > 0.0) credited.sumOf { (it.numericScore ?: 0.0) * it.credits } / creditSum else numeric.average(),
            simpleAverage = if (numeric.isEmpty()) null else numeric.average(),
            gpa4 = avg(::gradePoint4),
            gpa5 = avg(::gradePoint5),
        )
    }

    data class Conflict(
        val day: Int,
        val week: Int,
        val start: Int,
        val end: Int,
        val first: Course,
        val second: Course,
    ) {
        val description: String get() = "周${"一二三四五六日"[day - 1]} 第$start-$end 节：${
            listOf(first.name, second.name).distinct().joinToString(" / ")
        }"
    }

    /** 同一天、同一周、节次区间重叠即为冲突；结果按周与节次排序去重。 */
    fun detectCourseConflicts(courses: List<Course>): List<Conflict> {
        val result = mutableListOf<Conflict>()
        val activeWeeks = courses.flatMap { it.weeks }.distinct().sorted()
        for (day in 1..7) {
            val dayCourses = courses.filter { it.day == day }
            for (week in activeWeeks) {
                val active = dayCourses.filter { it.activeIn(week) }.sortedBy { it.start }
                for (i in active.indices) {
                    for (j in i + 1 until active.size) {
                        val a = active[i]; val b = active[j]
                        if (b.start < a.end) {
                            result += Conflict(
                                day = day,
                                week = week,
                                start = maxOf(a.start, b.start),
                                end = minOf(a.end, b.end),
                                first = a,
                                second = b,
                            )
                        }
                    }
                }
            }
        }
        return result
            .sortedWith(compareBy<Conflict> { it.week }.thenBy { it.day }.thenBy { it.start }.thenBy { it.first.name }.thenBy { it.second.name })
            .distinctBy { listOf(it.week, it.day, it.start, it.end, it.first.id, it.second.id) }
    }
}
