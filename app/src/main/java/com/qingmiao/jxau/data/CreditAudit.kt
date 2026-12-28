package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CreditBucket(
    val key: String,
    val label: String,
    val target: Double,
    val keywords: List<String>,
    val categories: List<String>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("key", key)
        .put("label", label)
        .put("target", target)
        .put("keywords", JSONArray(keywords))
        .put("categories", JSONArray(categories))

    companion object {
        fun fromJson(o: JSONObject): CreditBucket {
            val kw = mutableListOf<String>()
            o.optJSONArray("keywords")?.let { a -> for (i in 0 until a.length()) kw += a.optString(i).trim() }
            val cat = mutableListOf<String>()
            o.optJSONArray("categories")?.let { a -> for (i in 0 until a.length()) cat += a.optString(i).trim() }
            return CreditBucket(
                key = o.optString("key"),
                label = o.optString("label"),
                target = o.optDouble("target", 0.0).coerceIn(0.0, 300.0),
                keywords = kw.filter { it.isNotEmpty() },
                categories = cat.filter { it.isNotEmpty() },
            )
        }
    }
}

data class CreditTemplate(val key: String, val name: String, val buckets: List<CreditBucket>)

data class CreditBucketResult(
    val bucket: CreditBucket,
    val earned: Double,
    val inProgress: Double,
    val earnedCourses: List<GradeRecord>,
    val inProgressCourses: List<Course>,
) {
    val gap: Double get() = (bucket.target - earned).coerceAtLeast(0.0)
    val projected: Double get() = earned + inProgress
    val projectedGap: Double get() = (bucket.target - projected).coerceAtLeast(0.0)
    val progress: Float get() = if (bucket.target <= 0.0) (if (earned > 0.0) 1f else 0f) else (earned / bucket.target).coerceIn(0.0, 1.0).toFloat()
}

data class CreditAuditResult(
    val buckets: List<CreditBucketResult>,
    val uncategorizedEarned: List<GradeRecord>,
    val uncategorizedInProgress: List<Course>,
    val failedOnly: List<GradeRecord>,
    val unestimatedInProgress: List<Course>,
    val totalEarned: Double,
    val totalInProgress: Double,
    val totalTarget: Double,
    val overallTargetFromSettings: Double,
    val duplicateRecordsIgnored: Int,
) {
    val overallGap: Double get() = (totalTarget - totalEarned).coerceAtLeast(0.0)
}

/**
 * 学分审计引擎（纯 Kotlin）：
 *  - 按课程主名（去掉括号备注）去重，已及格记录按学分最大值只算一次，多次修读不重复计学分；
 *  - 仅有不及格记录且从未及格的课程列入 failedOnly 提醒重修，不计入已获得学分；
 *  - 分类顺序：先按成绩单的 category 字段命中 bucket.categories，再按课程名命中 bucket.keywords（按桶顺序）；
 *  - 在修课程优先取课表自带学分，未标学分的课不乱估学分而是单列 unestimatedInProgress 提醒用户补充；
 *  - 完全纯估算，不代表学校官方毕业资格审核。
 */
object CreditAuditEngine {

    fun templates(): List<CreditTemplate> = listOf(
        CreditTemplate(
            "general",
            "通用本科参考模板（示例）",
            listOf(
                CreditBucket("major_req", "专业必修", 65.0, listOf("专业", "导论", "原理", "设计"), listOf("专业必修", "学科基础必修", "大类必修")),
                CreditBucket("major_elec", "专业选修", 20.0, listOf("专业选修", "方向"), listOf("专业选修", "方向选修", "限选")),
                CreditBucket("public_req", "公共必修（思政/外语/数学/计算机/军理）", 40.0, listOf("思政", "马克思", "毛泽东", "思想道德", "中国近现代史", "习近平", "形势与政策", "大学英语", "英语", "高等数学", "线性代数", "概率论", "计算机", "军事", "体育"), listOf("公共必修", "通识必修", "公共基础")),
                CreditBucket("public_elec", "通识/公共选修", 12.0, listOf("通识", "公选", "素质", "美育", "艺术鉴赏", "创新创业", "职业规划", "心理健康", "劳动教育", "安全教育"), listOf("通识选修", "公共选修", "素质拓展", "通识教育选修")),
                CreditBucket("practice", "实践教学环节（实习/实训/毕设）", 28.0, listOf("实习", "实训", "课程设计", "毕业设计", "毕业论文", "毕业实习", "生产实习", "认识实习", "社会实践"), listOf("实践教学", "集中实践", "实践环节")),
                CreditBucket("second", "第二课堂（赣青二课）", 6.0, emptyList(), listOf("第二课堂", "二课", "第二课堂成绩单")),
            ),
        ),
        CreditTemplate(
            "sci",
            "理工农类参考模板（示例）",
            listOf(
                CreditBucket("sci_math", "数学与自然科学基础", 28.0, listOf("高等数学", "微积分", "线性代数", "概率论", "大学物理", "物理实验", "化学", "离散数学", "复变函数"), listOf("自然科学", "数学与物理", "学科基础")),
                CreditBucket("sci_major_req", "专业核心必修", 42.0, listOf("原理", "系统", "结构", "算法", "设计", "工程", "技术基础"), listOf("专业必修", "专业核心")),
                CreditBucket("sci_major_elec", "专业方向选修", 18.0, listOf("选修", "前沿", "专题"), listOf("专业选修", "限选")),
                CreditBucket("sci_pub", "公共课（思政/英语/体育等）", 38.0, listOf("英语", "思政", "马克思", "毛泽东", "思想道德", "体育", "军事", "形势与政策"), listOf("公共必修")),
                CreditBucket("sci_pub_elec", "通识公选课", 12.0, listOf("通识", "公选", "美育", "人文", "素质"), listOf("通识选修", "公共选修")),
                CreditBucket("sci_practice", "实验/实习/毕业设计", 32.0, listOf("实验", "实习", "实训", "课程设计", "毕业设计", "毕业论文", "综合实践"), listOf("实践", "实验教学")),
                CreditBucket("second", "第二课堂", 6.0, emptyList(), listOf("第二课堂")),
            ),
        ),
        CreditTemplate(
            "econ",
            "经管文法类参考模板（示例）",
            listOf(
                CreditBucket("ec_base", "学科基础课（经济学/管理学/法学/统计）", 30.0, listOf("经济学", "管理学", "会计", "统计", "金融学", "法学", "市场营销", "财政"), listOf("学科基础", "大类基础")),
                CreditBucket("ec_major", "专业核心课", 40.0, listOf("管理", "财务", "审计", "投资", "贸易", "人力资源", "物流", "行政", "理论"), listOf("专业必修", "专业核心")),
                CreditBucket("ec_elec", "专业选修课", 20.0, listOf("选修"), listOf("专业选修")),
                CreditBucket("ec_pub", "公共必修", 38.0, listOf("英语", "思政", "马克思", "思想道德", "体育", "军事", "计算机", "高等数学"), listOf("公共必修")),
                CreditBucket("ec_pub_elec", "通识选修课", 12.0, listOf("通识", "公选", "素质"), listOf("通识选修", "公共选修")),
                CreditBucket("ec_practice", "实习实训与毕业论文", 26.0, listOf("实习", "实训", "毕业设计", "毕业论文", "社会调查", "学年论文"), listOf("实践")),
                CreditBucket("second", "第二课堂", 6.0, emptyList(), listOf("第二课堂")),
            ),
        ),
    )

    fun classifyCategory(category: String, courseName: String, buckets: List<CreditBucket>): String {
        val cat = category.trim()
        if (cat.isNotEmpty()) {
            for (b in buckets) {
                if (b.categories.any { kw -> kw.isNotBlank() && cat.contains(kw, ignoreCase = true) }) return b.key
            }
        }
        for (b in buckets) {
            if (b.key == "second") continue
            if (b.keywords.any { kw -> kw.isNotBlank() && courseName.contains(kw, ignoreCase = true) }) return b.key
        }
        return "other"
    }

    fun audit(
        grades: List<GradeRecord>,
        courses: List<Course>,
        buckets: List<CreditBucket>,
        manualSecondCredits: Double = 0.0,
        settingsTargetCredits: Double = 0.0,
    ): CreditAuditResult {
        // 1. 分组按主课程名去重
        val grouped = grades.groupBy { AcademicInsights.courseKey(it.courseName) }
        val passedRecords = mutableListOf<GradeRecord>()
        val failedOnly = mutableListOf<GradeRecord>()
        var duplicatesIgnored = 0

        for ((_, list) in grouped) {
            if (list.isEmpty()) continue
            val passedList = list.filter { it.passed && it.credits > 0.0 }
            if (passedList.isNotEmpty()) {
                val best = passedList.maxByOrNull { it.credits }!!
                passedRecords += best
                duplicatesIgnored += list.size - 1
            } else {
                // 及格但学分为 0 的课（如部分讲座）保留第一条
                val zeroCreditPassed = list.firstOrNull { it.passed }
                if (zeroCreditPassed != null) {
                    passedRecords += zeroCreditPassed
                    duplicatesIgnored += list.size - 1
                } else {
                    failedOnly += list.maxByOrNull { it.numericScore ?: -1.0 }!!
                    duplicatesIgnored += list.size - 1
                }
            }
        }

        val earnedBucket = buckets.associate { it.key to mutableListOf<GradeRecord>() }.toMutableMap()
        val uncategorized = mutableListOf<GradeRecord>()
        for (g in passedRecords) {
            val bKey = classifyCategory(g.category, g.courseName, buckets)
            if (bKey == "other") uncategorized += g else earnedBucket[bKey]?.add(g)
        }

        val passedKeys = passedRecords.map { AcademicInsights.courseKey(it.courseName) }.toSet()
        val seenCourseKeys = mutableSetOf<String>()
        val inProgressAll = courses.filter { c ->
            val k = AcademicInsights.courseKey(c.name)
            k.isNotBlank() && k !in passedKeys && seenCourseKeys.add(k)
        }
        val inProgressCredited = inProgressAll.filter { (it.credits ?: 0.0) > 0.0 }
        val unestimated = inProgressAll.filter { (it.credits ?: 0.0) <= 0.0 }
        val inProgressBucket = buckets.associate { it.key to mutableListOf<Course>() }.toMutableMap()
        val uncategorizedInProgress = mutableListOf<Course>()
        for (c in inProgressCredited) {
            val bKey = classifyCategory("", c.name, buckets)
            if (bKey == "other") uncategorizedInProgress += c else inProgressBucket[bKey]?.add(c)
        }

        val bucketResults = buckets.map { b ->
            val earnedFromCourses = earnedBucket[b.key].orEmpty().sumOf { it.credits }
            val secondExtra = if (b.key == "second") manualSecondCredits.coerceAtLeast(0.0) else 0.0
            CreditBucketResult(
                bucket = b,
                earned = earnedFromCourses + secondExtra,
                inProgress = inProgressBucket[b.key].orEmpty().sumOf { it.credits ?: 0.0 },
                earnedCourses = earnedBucket[b.key].orEmpty().sortedBy { it.semester },
                inProgressCourses = inProgressBucket[b.key].orEmpty().sortedBy { it.start },
            )
        }

        val uncEarned = uncategorized.sumOf { it.credits }
        val uncInProg = uncategorizedInProgress.sumOf { it.credits ?: 0.0 }
        val totalEarned = bucketResults.sumOf { it.earned } + uncEarned
        val totalInProg = bucketResults.sumOf { it.inProgress } + uncInProg
        val totalTarget = buckets.sumOf { it.target }

        return CreditAuditResult(
            buckets = bucketResults,
            uncategorizedEarned = uncategorized,
            uncategorizedInProgress = uncategorizedInProgress,
            failedOnly = failedOnly.sortedBy { it.courseName },
            unestimatedInProgress = unestimated,
            totalEarned = totalEarned,
            totalInProgress = totalInProg,
            totalTarget = totalTarget,
            overallTargetFromSettings = settingsTargetCredits,
            duplicateRecordsIgnored = duplicatesIgnored,
        )
    }
}

class CreditAuditStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var selectedTemplateKey: String
        get() = prefs.getString("template_key", "general") ?: "general"
        set(v) { prefs.edit().putString("template_key", v).apply() }

    var manualSecondCredits: Double
        get() = prefs.getFloat("second_credits", 0f).toDouble()
        set(v) { prefs.edit().putFloat("second_credits", v.toFloat()).apply() }

    fun buckets(): List<CreditBucket> {
        val template = CreditAuditEngine.templates().firstOrNull { it.key == selectedTemplateKey } ?: CreditAuditEngine.templates().first()
        val saved = prefs.getString("custom_buckets_${template.key}", null) ?: return template.buckets
        val arr = runCatching { JSONArray(saved) }.getOrNull() ?: return template.buckets
        val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(CreditBucket::fromJson) }
        return if (list.map { it.key }.toSet() == template.buckets.map { it.key }.toSet()) {
            list.sortedBy { b -> template.buckets.indexOfFirst { it.key == b.key } }
        } else template.buckets
    }

    fun saveBuckets(list: List<CreditBucket>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("custom_buckets_$selectedTemplateKey", arr.toString()).apply()
    }

    fun resetCurrentTemplate() {
        prefs.edit().remove("custom_buckets_$selectedTemplateKey").apply()
    }

    fun putRuleTarget(templateKey: String, bucketKey: String, target: Double) {
        val prevKey = selectedTemplateKey
        selectedTemplateKey = templateKey
        val list = buckets().map { if (it.key == bucketKey) it.copy(target = target.coerceIn(0.0, 300.0)) else it }
        saveBuckets(list)
        selectedTemplateKey = prevKey
    }

    companion object {
        const val PREFS_NAME = "jxau_credit_audit"
    }
}
