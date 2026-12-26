package com.qingmiao.jxau.data

data class GradeStats(
    val weightedAverage: Double?,
    val simpleAverage: Double?,
    val usesCredits: Boolean,
    val earnedCredits: Double,
    val totalCourses: Int,
    val failedCourses: Int,
    val numericCourses: Int,
    val gpa4: Double? = null,
    val gpa5: Double? = null,
) {
    val headlineAverage: Double? get() = weightedAverage ?: simpleAverage
    val averageLabel: String get() = if (weightedAverage != null) "加权平均分" else "平均分"
}

/** 单学期趋势：仅统计有百分制成绩的课程，绩点按学分加权。 */
data class SemesterStat(
    val semester: String,
    val gpa4: Double?,
    val gpa5: Double?,
    val weightedAverage: Double?,
    val earnedCredits: Double,
    val courses: Int,
)

/**
 * 4.0 制绩点换算（国内高校常见分段，结果仅供参考，以教务系统为准）：
 * 90–100→4.0，85–89→3.7，82–84→3.3，78–81→3.0，75–77→2.7，72–74→2.3，
 * 68–71→2.0，64–67→1.5，60–63→1.0，<60→0。
 */
fun gradePoint4(score: Double): Double = when {
    score >= 90.0 -> 4.0
    score >= 85.0 -> 3.7
    score >= 82.0 -> 3.3
    score >= 78.0 -> 3.0
    score >= 75.0 -> 2.7
    score >= 72.0 -> 2.3
    score >= 68.0 -> 2.0
    score >= 64.0 -> 1.5
    score >= 60.0 -> 1.0
    else -> 0.0
}

/** 5.0 制绩点：百分制 ≥60 按 score/10-5 线性换算（60→1.0，100→5.0），<60→0。 */
fun gradePoint5(score: Double): Double = if (score >= 60.0) ((score.coerceAtMost(100.0) / 10.0) - 5.0) else 0.0

private fun weightedGpa(pool: List<GradeRecord>, point: (Double) -> Double): Double? {
    if (pool.isEmpty()) return null
    val credits = pool.sumOf { it.credits }
    if (credits <= 0.0) return null
    return pool.sumOf { point(it.numericScore ?: 0.0) * it.credits } / credits
}

fun computeGradeStats(grades: List<GradeRecord>): GradeStats {
    val numeric = grades.filter { it.numericScore != null }
    val weightedPool = numeric.filter { it.credits > 0.0 }
    val weighted = if (weightedPool.isNotEmpty()) {
        weightedPool.sumOf { (it.numericScore ?: 0.0) * it.credits } / weightedPool.sumOf { it.credits }
    } else null
    val simple = if (numeric.isNotEmpty()) numeric.mapNotNull { it.numericScore }.average() else null
    return GradeStats(
        weightedAverage = weighted,
        simpleAverage = simple,
        usesCredits = weightedPool.isNotEmpty(),
        earnedCredits = grades.filter { it.passed && it.credits > 0.0 }.sumOf { it.credits },
        totalCourses = grades.size,
        failedCourses = grades.count { !it.passed },
        numericCourses = numeric.size,
        gpa4 = weightedGpa(weightedPool, ::gradePoint4),
        gpa5 = weightedGpa(weightedPool, ::gradePoint5),
    )
}

/** 按学期分组统计，学期字符串按倒序（最新在前）；无学分的课程不参与绩点，但有百分制成绩时参与均分。 */
fun computeSemesterStats(grades: List<GradeRecord>): List<SemesterStat> =
    grades.groupBy { it.semester.trim() }
        .map { (semester, list) ->
            val numeric = list.filter { it.numericScore != null }
            val pool = numeric.filter { it.credits > 0.0 }
            SemesterStat(
                semester = semester,
                gpa4 = weightedGpa(pool, ::gradePoint4),
                gpa5 = weightedGpa(pool, ::gradePoint5),
                weightedAverage = if (pool.isNotEmpty()) pool.sumOf { (it.numericScore ?: 0.0) * it.credits } / pool.sumOf { it.credits } else null,
                earnedCredits = list.filter { it.passed && it.credits > 0.0 }.sumOf { it.credits },
                courses = list.size,
            )
        }
        .sortedByDescending { it.semester }
