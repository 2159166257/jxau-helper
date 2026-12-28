package com.qingmiao.jxau.data

/** 冲突解决选择：保留本地、采用远端或两者都保留（新增副本）。 */
enum class ConflictChoice { KEEP_LOCAL, USE_REMOTE, KEEP_BOTH }

data class MergeConflict(
    val key: String,
    val category: String,
    val label: String,
    val localSummary: String,
    val remoteSummary: String,
)

data class ConflictResolution(
    val merged: PersistedState,
    val conflicts: List<MergeConflict>,
    val autoMergedCount: Int,
)

/**
 * 三方合并引擎（base = 共同基线，local = 本机当前数据，incoming = 新拉取或备份数据）。
 * 规则：
 *  - 双方一致或仅一方相对基线修改 → 自动采用；
 *  - 双方都改且结果不同、或一边改一边删 → 进入 conflicts，交由用户选择；
 *  - 未提供 choices 时默认保留本地。
 * 课程使用业务键（教务课按 名称|星期|起始节，手动课按 id）匹配，避免重复解析生成新 UUID 导致重复课程。
 */
object ThreeWayMerge {
    fun courseKey(c: Course): String =
        if (c.source == Course.SOURCE_MANUAL) "m:${c.id}" else "jw:${c.name}|${c.day}|${c.start}"

    fun mergeIntoState(
        base: PersistedState?,
        local: PersistedState,
        incoming: PersistedState,
        choices: Map<String, ConflictChoice> = emptyMap(),
    ): Pair<PersistedState, List<MergeConflict>> {
        val conflicts = mutableListOf<MergeConflict>()

        val (mergedCourses, courseConflicts) = mergeCoursesInternal(
            base?.courses.orEmpty(), local.courses, incoming.courses, choices,
        )
        conflicts += courseConflicts

        val mergedTodos = mergeGeneric(base?.todos.orEmpty(), local.todos, incoming.todos, { it.id }, choices, conflicts, "待办", { "${it.title} · ${it.dueDate.ifBlank { "无日期" }}" }, "todo") { item, newId -> item.copy(id = newId) }
        val mergedLedger = mergeGeneric(base?.ledgerEntries.orEmpty(), local.ledgerEntries, incoming.ledgerEntries, { it.id }, choices, conflicts, "账单", { "${it.category} ¥${it.amount}" }, "ledger") { item, newId -> item.copy(id = newId) }
        val mergedCountdowns = mergeGeneric(base?.countdowns.orEmpty(), local.countdowns, incoming.countdowns, { it.id }, choices, conflicts, "倒计时", { "${it.title} · ${it.targetDate}" }, "cd") { item, newId -> item.copy(id = newId) }

        val mergedGrades = (incoming.grades + local.grades).distinctBy { "${it.semester}|${it.courseName}|${it.scoreText}" }
        val mergedExams = (incoming.exams + local.exams).distinctBy { "${it.name}|${it.time}|${it.room}" }

        val merged = incoming.copy(
            // 个人主页自定义（昵称、签名、头像、隐藏开关）优先保留本机；本机尚未自定义时允许从备份恢复。
            profile = incoming.profile.withCustomizationFrom(local.profile.takeIf { it.hasCustomization }),
            courses = mergedCourses.distinctBy { it.id },
            grades = mergedGrades,
            exams = mergedExams,
            todos = mergedTodos.distinctBy { it.id },
            ledgerEntries = mergedLedger.distinctBy { it.id },
            countdowns = mergedCountdowns.distinctBy { it.id },
            electricitySnapshots = (incoming.electricitySnapshots + local.electricitySnapshots)
                .distinctBy { it.id }
                .sortedBy { it.capturedAt }
                .takeLast(MAX_POWER_SNAPSHOTS),
            settings = local.settings,
            isDemo = false,
        )
        return merged to conflicts
    }

    private const val MAX_POWER_SNAPSHOTS = 240

    private fun mergeCoursesInternal(
        base: List<Course>,
        local: List<Course>,
        remote: List<Course>,
        choices: Map<String, ConflictChoice>,
    ): Pair<List<Course>, List<MergeConflict>> {
        val b = base.associateBy(::courseKey)
        val l = local.associateBy(::courseKey)
        val r = remote.associateBy(::courseKey)
        val out = LinkedHashMap<String, Course>()
        val conflicts = mutableListOf<MergeConflict>()
        for (k in (b.keys + l.keys + r.keys).distinct()) {
            val bv = b[k]; val lv = l[k]; val rv = r[k]
            when {
                lv == rv -> if (lv != null) out[k] = lv
                bv == null && rv == null -> lv?.let { out[k] = it }
                bv == null && lv == null -> rv?.let { out[k] = it }
                lv == bv -> rv?.let { out[k] = it }
                rv == bv -> lv?.let { out[k] = it }
                else -> {
                    val label = (rv ?: lv)?.name.orEmpty()
                    val isDel = lv == null || rv == null
                    conflicts += MergeConflict(
                        k, "课程", label,
                        if (lv == null) "本地已删除" else if (isDel) "本地保留" else summarize(lv),
                        if (rv == null) "新数据已删除" else if (isDel) "新数据保留" else summarize(rv),
                    )
                    applyCourseChoice(k, lv, rv, choices[k], out)
                }
            }
        }
        return out.values.toList() to conflicts
    }

    private fun applyCourseChoice(k: String, lv: Course?, rv: Course?, choice: ConflictChoice?, out: MutableMap<String, Course>) {
        when (choice) {
            ConflictChoice.USE_REMOTE -> if (rv != null) out[k] = rv
            ConflictChoice.KEEP_BOTH -> {
                lv?.let { out["${k}_l"] = it }
                rv?.let { r -> out["${k}_r"] = r.copy(id = "${r.id}_r_${(r.name + r.day).hashCode().toUInt().toString(16)}", name = "${r.name}（导入）") }
            }
            else -> if (lv != null) out[k] = lv
        }
    }

    private fun <T> mergeGeneric(
        base: List<T>,
        local: List<T>,
        remote: List<T>,
        keyOf: (T) -> String,
        choices: Map<String, ConflictChoice>,
        conflicts: MutableList<MergeConflict>,
        category: String,
        labelOf: (T) -> String,
        keyPrefix: String,
        withNewId: (T, String) -> T,
    ): List<T> {
        val b = base.associateBy(keyOf)
        val l = local.associateBy(keyOf)
        val r = remote.associateBy(keyOf)
        val out = LinkedHashMap<String, T>()
        var seq = 0
        for (k in (b.keys + l.keys + r.keys).distinct()) {
            val bv = b[k]; val lv = l[k]; val rv = r[k]
            when {
                lv == rv -> if (lv != null) out[k] = lv
                bv == null && rv == null -> lv?.let { out[k] = it }
                bv == null && lv == null -> rv?.let { out[k] = it }
                lv == bv -> rv?.let { out[k] = it }
                rv == bv -> lv?.let { out[k] = it }
                else -> {
                    conflicts += MergeConflict(
                        "${keyPrefix}:$k", category, labelOf((lv ?: rv)!!),
                        if (lv == null) "本地已删除" else labelOf(lv),
                        if (rv == null) "新数据已删除" else labelOf(rv),
                    )
                    val ck = "${keyPrefix}:$k"
                    when (choices[ck]) {
                        ConflictChoice.USE_REMOTE -> if (rv != null) out[k] = rv
                        ConflictChoice.KEEP_BOTH -> {
                            lv?.let { out[k] = it }
                            rv?.let { seq++; out["${k}_extra_$seq"] = withNewId(it, "${keyPrefix}_${it.hashCode()}_$seq") }
                        }
                        else -> if (lv != null) out[k] = lv
                    }
                }
            }
        }
        return out.values.toList()
    }

    private fun summarize(c: Course): String =
        "${DateUtils.weekdayShort(c.day)} 第${c.start}-${c.end}节${if (c.room.isNotBlank()) " @${c.room}" else ""}"
}

data class CourseMergeOutcome(val courses: List<Course>, val warning: String? = null, val protectedByFallback: Boolean = false)

/**
 * 课表同步合并：保留用户手动课程，采用教务最新课程；
 * 当远端课表异常骤减（此前 >=4 门教务课，本次不足 25%）时启用防清空保护，保留旧课表并给出提示。
 */
fun mergeCoursesSafely(previous: PersistedState, remoteCourses: List<Course>): CourseMergeOutcome {
    val manual = if (!previous.isDemo) previous.courses.filter { it.source == Course.SOURCE_MANUAL } else emptyList()
    val previousJw = if (!previous.isDemo) previous.courses.filter { it.source != Course.SOURCE_MANUAL } else emptyList()
    val remoteJw = remoteCourses.map { it.copy(source = Course.SOURCE_JW) }
    if (!previous.isDemo && previousJw.size >= 4 && remoteJw.size < (previousJw.size * 0.25).coerceAtLeast(1.0)) {
        return CourseMergeOutcome(
            courses = manual + previousJw,
            warning = "课表同步保护：教务本次仅返回 ${remoteJw.size} 条课程（此前 ${previousJw.size} 条），疑似上游返回异常，已保留原课表。若学校刚大范围清课属正常，可在「我的-备份与恢复」导入或稍后重新同步。",
            protectedByFallback = true,
        )
    }
    return CourseMergeOutcome(courses = manual + remoteJw)
}
