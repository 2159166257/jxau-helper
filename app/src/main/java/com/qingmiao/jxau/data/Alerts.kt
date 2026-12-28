package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** 一条可展示、可点击跳转的提醒；前台首页面板与后台通知共用同一套判定逻辑。 */
data class CampusAlert(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val route: String,
    val priority: Int = 0,
)

/**
 * 纯 Kotlin 提醒判定，便于单元测试：
 * 待办逾期/今日到期、7 天内考试、7 天内倒计时事件、学习通 24 小时内截止作业、电费低余额、
 * 上课前提醒、备份过期提醒；支持按类型过滤与免打扰时段，并按 20 小时去重。
 */
object AlertEvaluator {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")
    const val DEDUPE_WINDOW_MS = 20L * 60 * 60 * 1000

    fun evaluate(
        state: PersistedState,
        works: List<XxtWork> = emptyList(),
        now: Long = System.currentTimeMillis(),
        ujingRunningOrders: List<UJingOrder> = emptyList(),
    ): List<CampusAlert> {
        val zoned = java.time.Instant.ofEpochMilli(now).atZone(SHANGHAI)
        return evaluate(state, works, zoned.toLocalDate(), zoned.toLocalTime(), now, ujingRunningOrders = ujingRunningOrders)
    }

    /** 纯日期重载，保留给单测与前台面板使用。 */
    fun evaluate(state: PersistedState, works: List<XxtWork>, today: LocalDate): List<CampusAlert> =
        evaluate(state, works, today, LocalTime.NOON, System.currentTimeMillis())

    /** 完整判定：课程上课前提醒 + 既有规则 + 备份过期，再按设置过滤。
     * @param lastBackupAt 最近一次备份时间戳（毫秒）；0 表示尚无备份，Long.MAX_VALUE 表示刚备份过（单测可用）。
     */
    fun evaluate(
        state: PersistedState,
        works: List<XxtWork>,
        today: LocalDate,
        time: LocalTime,
        now: Long = System.currentTimeMillis(),
        lastBackupAt: Long = 0L,
        ujingRunningOrders: List<UJingOrder> = emptyList(),
    ): List<CampusAlert> {
        val alerts = mutableListOf<CampusAlert>()
        val settings = state.settings

        val before = settings.classBeforeMinutes
        if (before > 0) {
            val currentMinutes = time.hour * 60 + time.minute
            val week = DateUtils.currentWeek(settings, state.semester.currentWeek, today)
            val dayOfWeek = today.dayOfWeek.value
            val targetDay = today.plusDays(1)
            val targetWeek = if (dayOfWeek == 7) week + 1 else week
            state.courses.filter { it.activeIn(week) && it.day == dayOfWeek && it.start in 1..12 }.forEach { course ->
                val start = settings.periodTimes.getOrNull(course.start - 1)?.let { DateUtils.parseMinutes(it.start) } ?: return@forEach
                val diff = start - currentMinutes
                if (diff in 1..before) {
                    val room = course.room.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                    alerts += CampusAlert(
                        id = "class:${course.id}:$today:${course.start}",
                        kind = "class",
                        title = "$diff 分钟后上课",
                        body = "${course.name} · 第 ${course.start} 节${room}",
                        route = "timetable",
                        priority = 5,
                    )
                }
            }
            // 当天深夜提前提醒次日早课（仅当目标日仍在学期周数内）。
            if (currentMinutes >= 22 * 60 && targetWeek <= settings.totalWeeks) {
                state.courses.filter { it.activeIn(targetWeek) && it.day == targetDay.dayOfWeek.value && it.start in 1..12 }.forEach { course ->
                    val start = settings.periodTimes.getOrNull(course.start - 1)?.let { DateUtils.parseMinutes(it.start) } ?: return@forEach
                    val diff = (24 * 60 - currentMinutes) + start
                    if (diff in 1..before) {
                        val room = course.room.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                        alerts += CampusAlert(
                            id = "class:${course.id}:$targetDay:${course.start}",
                            kind = "class",
                            title = "明天 $diff 分钟后上课",
                            body = "${course.name} · 第 ${course.start} 节${room}",
                            route = "timetable",
                            priority = 5,
                        )
                    }
                }
            }
        }

        val backupDays = settings.backupReminderDays
        if (backupDays > 0) {
            val days = if (lastBackupAt <= 0L || lastBackupAt == Long.MAX_VALUE) Int.MAX_VALUE else ChronoUnit.DAYS.between(
                java.time.Instant.ofEpochMilli(lastBackupAt).atZone(SHANGHAI).toLocalDate(), today,
            ).toInt()
            if (days >= backupDays) {
                alerts += CampusAlert(
                    id = "backup:stale:$today",
                    kind = "backup",
                    title = "数据备份已过期",
                    body = if (lastBackupAt <= 0L) "尚无自动或手动备份，建议在「我的」导出一份" else "最近一次备份距今 $days 天，建议打开 App 或手动创建快照",
                    route = "backup",
                    priority = 1,
                )
            }
        }
        alerts += legacyAlerts(state, works, today, now, ujingRunningOrders)
        return filterAndSort(alerts, settings, time)
    }

    private fun legacyAlerts(
        state: PersistedState,
        works: List<XxtWork>,
        today: LocalDate,
        now: Long = System.currentTimeMillis(),
        ujingRunningOrders: List<UJingOrder> = emptyList(),
    ): List<CampusAlert> {
        val alerts = mutableListOf<CampusAlert>()
        val settings = state.settings

        state.todos.filter { !it.done && it.dueDate.isNotBlank() }.forEach { todo ->
            val due = DateUtils.parseDate(todo.dueDate) ?: return@forEach
            val days = ChronoUnit.DAYS.between(today, due)
            when {
                days < 0L -> alerts += CampusAlert(
                    id = "todo:${todo.id}:${todo.dueDate}", kind = "todo", title = "待办已逾期",
                    body = "${todo.title} · 原定 ${todo.dueDate}", route = "life", priority = 3,
                )
                days == 0L -> alerts += CampusAlert(
                    id = "todo:${todo.id}:${todo.dueDate}", kind = "todo", title = "今日待办到期",
                    body = "${todo.title} · 截止今天", route = "life", priority = 2,
                )
            }
        }

        state.exams.forEach { exam ->
            val date = DateUtils.examStartDateTime(exam)?.toLocalDate() ?: return@forEach
            val days = ChronoUnit.DAYS.between(today, date)
            if (days in 0L..7L) {
                val whenText = when (days) {
                    0L -> "今天"
                    1L -> "明天"
                    else -> "${days} 天后"
                }
                alerts += CampusAlert(
                    id = "exam:${exam.id}:$date", kind = "exam", title = "考试提醒 · $whenText",
                    body = listOf(exam.name, exam.time, exam.room).filter { it.isNotBlank() }.joinToString(" · "),
                    route = "exams", priority = 4,
                )
            }
        }

        state.warnings.filter { it.contains(UpstreamDetector.WARNING_TAG) || it.contains("上游") || it.contains("防清空") || it.contains("同步保护") }
            .distinct().take(3).forEachIndexed { idx, warning ->
                alerts += CampusAlert(
                    id = "upstream:${warning.hashCode()}:$idx", kind = "upstream",
                    title = "教务上游数据异常，已回退缓存",
                    body = warning.take(90), route = "diagnostics", priority = 4,
                )
            }

        state.countdowns.forEach { event ->
            val date = DateUtils.parseDate(event.targetDate) ?: return@forEach
            val days = ChronoUnit.DAYS.between(today, date)
            if (days in 0L..7L) {
                alerts += CampusAlert(
                    id = "countdown:${event.id}:${event.targetDate}", kind = "countdown",
                    title = event.title.ifBlank { "倒计时" },
                    body = if (days == 0L) "就是今天" else "还有 $days 天 · ${event.targetDate}",
                    route = "countdown", priority = 1,
                )
            }
        }

        works.filter { it.pending && it.urgent }.forEach { work ->
            val prefix = if (work.course.isBlank()) "" else "${work.course} · "
            alerts += CampusAlert(
                id = "xxt:${work.id}", kind = "xxt", title = "学习通作业即将截止",
                body = "$prefix${work.title} · ${work.remaining}", route = "xxt", priority = 4,
            )
        }

        // 动态低电量：有快照或足够读数时按「余额 < 日均用量 × 3 天」判断，否则回退到固定阈值。
        val powerInsight = computePowerInsight(state, now)
        if (powerInsight.lowBalance && powerInsight.latestBalance != null) {
            val dayKey = java.time.Instant.ofEpochMilli(now).atZone(SHANGHAI).toLocalDate()
            alerts += CampusAlert(
                id = "power:${powerInsight.source}:${powerInsight.roomKey}:$dayKey",
                kind = "electricity",
                title = if (powerInsight.daysLeft != null && powerInsight.daysLeft < POWER_LOW_DAYS) "电量即将耗尽" else "电费余额偏低",
                body = powerInsight.alertBody(),
                route = "electricity",
                priority = 2,
            )
        }
        // 用电突增：最新一天用量 ≥ 前 7 日均值 2 倍且 ≥ 3 度时提醒，同一天同一房间只提醒一次。
        if (powerInsight.usageSurge && powerInsight.surgeDay != null) {
            val dayKey = java.time.Instant.ofEpochMilli(now).atZone(SHANGHAI).toLocalDate()
            val name = powerInsight.roomName.ifBlank { "当前房间" }
            alerts += CampusAlert(
                id = "power_surge:${powerInsight.source}:${powerInsight.roomKey}:$dayKey",
                kind = "electricity",
                title = "用电量异常增加",
                body = "$name ${powerInsight.surgeDay} 用电 ${String.format(java.util.Locale.US, "%.2f", powerInsight.surgeKwh ?: 0.0)} 度，" +
                    "约为前 7 日均值的 ${String.format(java.util.Locale.US, "%.1f", powerInsight.surgeMultiple ?: 0.0)} 倍，请留意电器是否忘记关闭",
                route = "electricity",
                priority = 3,
            )
        }

        val remindMs = settings.parcelReminderHours.toLong() * 3_600_000L
        if (remindMs > 0L) {
            state.parcels.filter { !it.picked && now - it.createdAt >= remindMs }.forEach { p ->
                val ageH = ((now - p.createdAt) / 3_600_000L).coerceAtLeast(1)
                alerts += CampusAlert(
                    id = "parcel:${p.id}:${p.createdAt / 3_600_000L}",
                    kind = "parcel",
                    title = "快递待取已超过 ${ageH} 小时",
                    body = "取件码 ${p.pickupCode}" + (if (p.station.isNotBlank()) " · ${p.station}" else "") + "，记得及时去驿站取件",
                    route = "parcels",
                    priority = 3,
                )
            }
        }
        // U净进行中订单：按订单号做状态跃迁去重，覆盖「即将结束 / 已完成 / 异常暂停」闭环。
        val ujing = ujingRunningOrders
        if (ujing.isNotEmpty()) {
            val active = ujing.filter { it.isActive }
            val soon = active.filter { it.remainSeconds in 1..600 }
            if (soon.isNotEmpty()) {
                val first = soon.minByOrNull { it.remainSeconds }!!
                val minutes = (first.remainSeconds + 59) / 60
                alerts += CampusAlert(
                    id = "ujing:finish:${first.orderKey.ifBlank { first.id.toString() }}",
                    kind = "ujing",
                    title = "U净订单约 $minutes 分钟后结束",
                    body = listOfNotNull(first.storeName.takeIf { it.isNotBlank() }, "${first.deviceName.ifBlank { "洗衣设备" }} ${first.deviceNo}".takeIf { it.isNotBlank() }, "记得及时下机/取衣").joinToString(" · "),
                    route = "ujing",
                    priority = 3,
                )
            }
            active.filter { it.paused }.forEach { order ->
                alerts += CampusAlert(
                    id = "ujing:paused:${order.orderKey.ifBlank { order.id.toString() }}",
                    kind = "ujing",
                    title = "U净订单已暂停",
                    body = listOfNotNull(order.storeName.takeIf { it.isNotBlank() }, "${order.deviceName.ifBlank { "洗衣设备" }} ${order.deviceNo}".takeIf { it.isNotBlank() }, "请查看设备状态").joinToString(" · "),
                    route = "ujing",
                    priority = 3,
                )
            }
        }

        return alerts.sortedWith(compareByDescending<CampusAlert> { it.priority }.thenBy { it.id })
    }

    /** 按提醒类型开关、免打扰时段与基础优先级排序过滤。 */
    private fun filterAndSort(
        alerts: List<CampusAlert>,
        settings: AppSettings,
        time: LocalTime,
    ): List<CampusAlert> {
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        val inQuiet = if (start < 0 || end < 0 || start == end) false else {
            if (start < end) time.hour in start until end else time.hour >= start || time.hour < end
        }
        return alerts
            .filter { it.kind in settings.alertKinds }
            .filter { !inQuiet || it.kind == "session" }
            .sortedWith(compareByDescending<CampusAlert> { it.priority }.thenBy { it.id })
    }

    private fun gradeKey(g: GradeRecord): String =
        listOf(g.courseName.trim(), g.semester.trim(), g.scoreText.trim()).joinToString("|")

    /** 对比前后两次同步结果，只对新增或成绩发生变化的课程生成提醒。 */
    fun gradeAlerts(previous: List<GradeRecord>, current: List<GradeRecord>): List<CampusAlert> {
        val old = previous.map(::gradeKey).toSet()
        return current.filter { gradeKey(it) !in old && it.courseName.isNotBlank() }.map { g ->
            val semester = g.semester.takeIf { it.isNotBlank() }?.let { " · ${DateUtils.semesterLabel(it)}" } ?: ""
            CampusAlert(
                id = "grade:${gradeKey(g)}", kind = "grade", title = "成绩更新",
                body = "${g.courseName} · ${g.scoreText}$semester", route = "grades", priority = 3,
            )
        }
    }

    /** 学业进度：按成绩记录计算已获学分、平均绩点与距目标学分进度。 */
    fun academicProgress(state: PersistedState): AcademicProgress {
        val stats = computeGradeStats(state.grades)
        val target = state.settings.targetCredits
        return AcademicProgress(
            earnedCredits = stats.earnedCredits,
            gpa = stats.gpa4 ?: 0.0,
            gradedCourses = stats.numericCourses,
            targetCredits = target,
            progress = if (target > 0.0) (stats.earnedCredits / target * 100.0).roundToInt().coerceIn(0, 100) else 0,
        )
    }
}

data class AcademicProgress(
    val earnedCredits: Double = 0.0,
    val gpa: Double = 0.0,
    val gradedCourses: Int = 0,
    val targetCredits: Double = 0.0,
    val progress: Int = 0,
)
