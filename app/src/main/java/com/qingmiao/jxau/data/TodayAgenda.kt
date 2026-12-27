package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime

/** 首页「今日/本周」聚合面板的一行。 */
data class AgendaLine(
    val kind: String,
    val text: String,
    val detail: String,
    val route: String,
    val urgent: Boolean,
)

data class TodayAgenda(
    val lines: List<AgendaLine>,
    val pendingWorks: Int,
    val dueTodos: Int,
    val upcomingExams: Int,
    val upcomingCountdowns: Int,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

/**
 * 聚合未来 7 天内需要处理的事项：学习通作业、待办、考试、倒计时与电费低余额。
 * 纯函数，便于单元测试；所有计算只基于本机已保存的数据。
 */
fun buildTodayAgenda(
    state: PersistedState,
    works: List<XxtWork>,
    today: LocalDate = LocalDate.now(),
    now: java.time.LocalDateTime = if (today == LocalDate.now()) java.time.LocalDateTime.now() else today.atStartOfDay(),
): TodayAgenda {
    val lines = mutableListOf<Pair<Int, AgendaLine>>()
    fun add(order: Int, line: AgendaLine) = lines.add(order to line)

    works.filter { it.pending }.forEach { work ->
        val urgent = work.urgent
        val detail = work.remaining.ifBlank { "待完成" } + if (work.course.isNotBlank()) " · ${work.course}" else ""
        add(if (urgent) 0 else 5, AgendaLine("学习通作业", work.title.ifBlank { "未命名作业" }, detail, "xxt", urgent))
    }

    state.todos.filter { !it.done }.forEach { todo ->
        val due = DateUtils.parseDate(todo.dueDate) ?: return@forEach
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, due)
        when {
            days < 0 -> add(1, AgendaLine("待办逾期", todo.title, "已逾期 ${-days} 天", "life", true))
            days == 0L -> add(2, AgendaLine("待办到期", todo.title, "今天到期", "life", true))
            days <= 7 -> add(8, AgendaLine("待办", todo.title, "$days 天后到期", "life", false))
        }
    }

    state.exams.forEach { exam ->
        val end = DateUtils.examEndDateTime(exam) ?: return@forEach
        if (end.isBefore(now)) return@forEach
        val time: LocalDateTime = DateUtils.examStartDateTime(exam) ?: return@forEach
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, time.toLocalDate())
        if (days >= 0 && days <= 14) {
            val detail = "${time.monthValue}月${time.dayOfMonth}日 ${String.format("%02d:%02d", time.hour, time.minute)}" +
                if (exam.room.isNotBlank()) " · ${exam.room}" else ""
            add(if (days <= 3) 3 else 9, AgendaLine("考试", exam.name.ifBlank { "考试安排" }, detail, "exams", days <= 3))
        }
    }

    state.countdowns.forEach { event ->
        val days = countdownDays(event.targetDate, today) ?: return@forEach
        if (days >= 0 && days <= 14) {
            add(if (days <= 3) 4 else 10, AgendaLine("倒计时", event.title, if (days == 0L) "就是今天" else "还有 $days 天", "countdown", days <= 3))
        }
    }

    val powerInsight = computePowerInsight(state, now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
    if (powerInsight.lowBalance && powerInsight.latestBalance != null) {
        val unit = if (powerInsight.unit == "kWh") "度" else "元"
        val balanceText = if (powerInsight.unit == "kWh") {
            String.format(java.util.Locale.US, "%.2f", powerInsight.latestBalance)
        } else {
            formatMoney(powerInsight.latestBalance)
        }
        val detail = "当前 $balanceText $unit" +
            (powerInsight.daysLeft?.let { "，预计可用 ${String.format(java.util.Locale.US, "%.1f", it)} 天" } ?: "")
        add(6, AgendaLine("电费", "宿舍电费余额偏低", detail, "electricity", true))
    }

    val sorted = lines.sortedWith(compareBy<Pair<Int, AgendaLine>> { it.first }.thenBy { it.second.kind }).map { it.second }
    return TodayAgenda(
        lines = sorted.take(5),
        pendingWorks = works.count { it.pending },
        dueTodos = state.todos.count { todo ->
            if (todo.done) false else DateUtils.parseDate(todo.dueDate)?.let { !it.isAfter(today) } == true
        },
        upcomingExams = state.exams.count { exam ->
            val start = DateUtils.examStartDateTime(exam) ?: return@count false
            val end = DateUtils.examEndDateTime(exam) ?: start
            if (end.isBefore(now)) return@count false
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, start.toLocalDate())
            days >= 0 && days <= 14
        },
        upcomingCountdowns = state.countdowns.count { event ->
            val days = countdownDays(event.targetDate, today) ?: return@count false
            days >= 0 && days <= 14
        },
    )
}
