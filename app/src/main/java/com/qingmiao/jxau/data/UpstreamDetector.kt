package com.qingmiao.jxau.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 教务上游接口变更检测：区分「业务真的为空（本周无考试/还没出成绩）」与「上游改了字段结构/返回结构」。
 * 纯 Kotlin 实现，不依赖 Android SDK，可直接跑 JVM 单测。
 */
object UpstreamDetector {
    const val WARNING_TAG = "[上游变更]"

    private val KNOWN_CONTAINER_KEYS = listOf("Data", "data", "List", "list", "rows", "Rows", "ResultData")
    private val COURSE_NAME_KEYS = listOf("KcMc", "Kcmc", "KCNAME", "CourseName", "KcName", "courseName", "course_name")
    private val COURSE_DAY_KEYS = listOf("XingQi", "XQJ", "xqj", "Skxq", "WeekDay", "Week", "weekday")
    private val GRADE_NAME_KEYS = listOf("Kcmc", "KcMc", "CourseName", "KcName", "courseName", "course_name")
    private val EXAM_NAME_KEYS = listOf("Kcmc", "KcMc", "CourseName", "ExamName", "ksmc", "Ksmc", "courseName")

    /** 与 JxauApi.dataArray 相同的容器解析，支持嵌套 {Data:{rows:[...]}}。 */
    private fun dataArrayLike(root: JSONObject): JSONArray? {
        root.optJSONArray("Data")?.let { return it }
        root.optJSONArray("data")?.let { return it }
        root.optJSONArray("rows")?.let { return it }
        root.optJSONArray("list")?.let { return it }
        val obj = root.optJSONObject("Data") ?: root.optJSONObject("data")
        if (obj != null) {
            for (k in listOf("rows", "list", "items", "data", "Data")) {
                obj.optJSONArray(k)?.let { return it }
            }
        }
        return null
    }

    fun detectCourses(root: JSONObject, parsedCount: Int): String? =
        checkArrayShape(root, "课表", parsedCount, COURSE_NAME_KEYS, COURSE_DAY_KEYS)

    fun detectGrades(root: JSONObject, parsedCount: Int): String? =
        checkArrayShape(root, "成绩", parsedCount, GRADE_NAME_KEYS)

    fun detectExams(root: JSONObject, parsedCount: Int): String? =
        checkArrayShape(root, "考试安排", parsedCount, EXAM_NAME_KEYS)

    private fun checkArrayShape(
        root: JSONObject,
        action: String,
        parsedCount: Int,
        nameKeys: List<String>,
        extraKeys: List<String> = emptyList(),
    ): String? {
        // 兼容学校升级后返回 {Data: {rows: [...]}} 双层包装：解析器也能读，则按正常数据处理
        val arr = dataArrayLike(root)
        if (arr == null) {
            val obj = root.optJSONObject("Data") ?: root.optJSONObject("data")
            if (obj != null && obj.length() == 0) return null // Data: {} 视为无数据
            val keys = root.keys().asSequence().take(6).joinToString(", ")
            return "${WARNING_TAG}${action}接口响应缺少列表字段（现有键：${keys.ifBlank { "空对象" }}），已保留上次缓存"
        }
        if (arr.length() == 0) return null // 合法空结果：无考试/无成绩/停课
        var hasCourseField = 0
        var hasAnyName = 0
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (nameKeys.any { item.has(it) && !item.isNull(it) }) hasAnyName++
            if (extraKeys.any { item.has(it) && !item.isNull(it) }) hasCourseField++
        }
        if (parsedCount == 0 && hasAnyName < arr.length() * 0.5) {
            val sampleKeys = arr.optJSONObject(0)?.keys()?.asSequence()?.take(8)?.joinToString(", ").orEmpty()
            return "${WARNING_TAG}${action}接口字段疑似改名（原始 ${arr.length()} 条但未能解析课程名，首条字段：$sampleKeys），已回退上次缓存"
        }
        if (extraKeys.isNotEmpty() && parsedCount > 0 && hasCourseField < arr.length() * 0.5) {
            return "${WARNING_TAG}${action}接口星期/节次字段名疑似变更，部分课程可能被遗漏，请在设置-上游诊断查看原始样本"
        }
        return null
    }
}
