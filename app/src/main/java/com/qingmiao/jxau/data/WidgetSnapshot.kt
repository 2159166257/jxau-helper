package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 桌面小组件快照：纯函数生成，方便单元测试。 */
data class WidgetSnapshot(
    val dateLabel: String,
    val weekLabel: String,
    val lines: List<String>,
    val footer: String,
)

fun buildWidgetSnapshot(state: PersistedState, now: LocalDateTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))): WidgetSnapshot {
    val settings = state.settings
    val today = now.toLocalDate()
    val week = DateUtils.currentWeek(settings, fallback = state.semester.currentWeek, today = today)
    val day = today.dayOfWeek.value
    val times = settings.periodTimes
    val todays = state.courses.filter { it.day == day && it.activeIn(week) }.sortedBy { it.start }
    fun minutesOf(hhmm: String): Int = DateUtils.parseMinutes(hhmm) ?: 0
    val nowMinutes = now.hour * 60 + now.minute
    val lines = todays.take(3).map { c ->
        val start = times.getOrNull(c.start - 1)?.start.orEmpty()
        val end = times.getOrNull(c.end - 1)?.end.orEmpty()
        val room = if (c.room.isBlank()) "" else " @ ${c.room}"
        "$start-$end ${c.name}$room"
    }
    val next = todays.firstOrNull { c ->
        val end = times.getOrNull(c.end - 1)?.end.orEmpty()
        minutesOf(end) > nowMinutes
    }
    val nextText = when {
        next != null -> "下一节 ${times.getOrNull(next.start - 1)?.start.orEmpty()} ${next.name}"
        todays.isEmpty() -> "今天没有课"
        else -> "今日课程已结束"
    }
    val dueTodos = state.todos.count { todo ->
        if (todo.done) false else {
            val due = DateUtils.parseDate(todo.dueDate)
            due != null && !due.isAfter(today)
        }
    }
    val footer = if (dueTodos > 0) "$nextText · $dueTodos 项待办到期" else nextText
    val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[today.dayOfWeek.value - 1]
    return WidgetSnapshot(
        dateLabel = "${today.monthValue}月${today.dayOfMonth}日 $weekday",
        weekLabel = "第${week}周",
        lines = lines,
        footer = footer,
    )
}
