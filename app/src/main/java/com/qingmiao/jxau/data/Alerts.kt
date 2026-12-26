package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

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
 * 待办逾期/今日到期、7 天内考试、7 天内倒计时事件、学习通 24 小时内截止作业、电费低余额。
 */
object AlertEvaluator {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

    fun evaluate(
        state: PersistedState,
        works: List<XxtWork> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): List<CampusAlert> {
        val today = java.time.Instant.ofEpochMilli(now).atZone(SHANGHAI).toLocalDate()
        return evaluate(state, works, today)
    }

    fun evaluate(state: PersistedState, works: List<XxtWork>, today: LocalDate): List<CampusAlert> {
        val alerts = mutableListOf<CampusAlert>()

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

        state.electricityReadings.maxByOrNull { it.recordedAt }?.let { reading ->
            val threshold = state.lifeSettings.lowBalanceThreshold
            if (threshold > 0.0 && reading.balance <= threshold) {
                val unit = when (reading.unit) {
                    "kWh" -> "度"
                    "CNY" -> "元"
                    else -> reading.unit
                }
                alerts += CampusAlert(
                    id = "power:${reading.id}:${reading.recordedAt}", kind = "electricity", title = "电费余额偏低",
                    body = "${reading.note.ifBlank { "当前房间" }} 剩余 ${String.format(Locale.US, "%.2f", reading.balance)} $unit（提醒阈值 ${String.format(Locale.US, "%.2f", threshold)}）",
                    route = "electricity", priority = 2,
                )
            }
        }

        return alerts.sortedWith(compareByDescending<CampusAlert> { it.priority }.thenBy { it.id })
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
}
