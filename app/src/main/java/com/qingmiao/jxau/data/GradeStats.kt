package com.qingmiao.jxau.data

data class GradeStats(
    val weightedAverage: Double?,
    val simpleAverage: Double?,
    val usesCredits: Boolean,
    val earnedCredits: Double,
    val totalCourses: Int,
    val failedCourses: Int,
    val numericCourses: Int,
) {
    val headlineAverage: Double? get() = weightedAverage ?: simpleAverage
    val averageLabel: String get() = if (weightedAverage != null) "加权平均分" else "平均分"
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
    )
}
