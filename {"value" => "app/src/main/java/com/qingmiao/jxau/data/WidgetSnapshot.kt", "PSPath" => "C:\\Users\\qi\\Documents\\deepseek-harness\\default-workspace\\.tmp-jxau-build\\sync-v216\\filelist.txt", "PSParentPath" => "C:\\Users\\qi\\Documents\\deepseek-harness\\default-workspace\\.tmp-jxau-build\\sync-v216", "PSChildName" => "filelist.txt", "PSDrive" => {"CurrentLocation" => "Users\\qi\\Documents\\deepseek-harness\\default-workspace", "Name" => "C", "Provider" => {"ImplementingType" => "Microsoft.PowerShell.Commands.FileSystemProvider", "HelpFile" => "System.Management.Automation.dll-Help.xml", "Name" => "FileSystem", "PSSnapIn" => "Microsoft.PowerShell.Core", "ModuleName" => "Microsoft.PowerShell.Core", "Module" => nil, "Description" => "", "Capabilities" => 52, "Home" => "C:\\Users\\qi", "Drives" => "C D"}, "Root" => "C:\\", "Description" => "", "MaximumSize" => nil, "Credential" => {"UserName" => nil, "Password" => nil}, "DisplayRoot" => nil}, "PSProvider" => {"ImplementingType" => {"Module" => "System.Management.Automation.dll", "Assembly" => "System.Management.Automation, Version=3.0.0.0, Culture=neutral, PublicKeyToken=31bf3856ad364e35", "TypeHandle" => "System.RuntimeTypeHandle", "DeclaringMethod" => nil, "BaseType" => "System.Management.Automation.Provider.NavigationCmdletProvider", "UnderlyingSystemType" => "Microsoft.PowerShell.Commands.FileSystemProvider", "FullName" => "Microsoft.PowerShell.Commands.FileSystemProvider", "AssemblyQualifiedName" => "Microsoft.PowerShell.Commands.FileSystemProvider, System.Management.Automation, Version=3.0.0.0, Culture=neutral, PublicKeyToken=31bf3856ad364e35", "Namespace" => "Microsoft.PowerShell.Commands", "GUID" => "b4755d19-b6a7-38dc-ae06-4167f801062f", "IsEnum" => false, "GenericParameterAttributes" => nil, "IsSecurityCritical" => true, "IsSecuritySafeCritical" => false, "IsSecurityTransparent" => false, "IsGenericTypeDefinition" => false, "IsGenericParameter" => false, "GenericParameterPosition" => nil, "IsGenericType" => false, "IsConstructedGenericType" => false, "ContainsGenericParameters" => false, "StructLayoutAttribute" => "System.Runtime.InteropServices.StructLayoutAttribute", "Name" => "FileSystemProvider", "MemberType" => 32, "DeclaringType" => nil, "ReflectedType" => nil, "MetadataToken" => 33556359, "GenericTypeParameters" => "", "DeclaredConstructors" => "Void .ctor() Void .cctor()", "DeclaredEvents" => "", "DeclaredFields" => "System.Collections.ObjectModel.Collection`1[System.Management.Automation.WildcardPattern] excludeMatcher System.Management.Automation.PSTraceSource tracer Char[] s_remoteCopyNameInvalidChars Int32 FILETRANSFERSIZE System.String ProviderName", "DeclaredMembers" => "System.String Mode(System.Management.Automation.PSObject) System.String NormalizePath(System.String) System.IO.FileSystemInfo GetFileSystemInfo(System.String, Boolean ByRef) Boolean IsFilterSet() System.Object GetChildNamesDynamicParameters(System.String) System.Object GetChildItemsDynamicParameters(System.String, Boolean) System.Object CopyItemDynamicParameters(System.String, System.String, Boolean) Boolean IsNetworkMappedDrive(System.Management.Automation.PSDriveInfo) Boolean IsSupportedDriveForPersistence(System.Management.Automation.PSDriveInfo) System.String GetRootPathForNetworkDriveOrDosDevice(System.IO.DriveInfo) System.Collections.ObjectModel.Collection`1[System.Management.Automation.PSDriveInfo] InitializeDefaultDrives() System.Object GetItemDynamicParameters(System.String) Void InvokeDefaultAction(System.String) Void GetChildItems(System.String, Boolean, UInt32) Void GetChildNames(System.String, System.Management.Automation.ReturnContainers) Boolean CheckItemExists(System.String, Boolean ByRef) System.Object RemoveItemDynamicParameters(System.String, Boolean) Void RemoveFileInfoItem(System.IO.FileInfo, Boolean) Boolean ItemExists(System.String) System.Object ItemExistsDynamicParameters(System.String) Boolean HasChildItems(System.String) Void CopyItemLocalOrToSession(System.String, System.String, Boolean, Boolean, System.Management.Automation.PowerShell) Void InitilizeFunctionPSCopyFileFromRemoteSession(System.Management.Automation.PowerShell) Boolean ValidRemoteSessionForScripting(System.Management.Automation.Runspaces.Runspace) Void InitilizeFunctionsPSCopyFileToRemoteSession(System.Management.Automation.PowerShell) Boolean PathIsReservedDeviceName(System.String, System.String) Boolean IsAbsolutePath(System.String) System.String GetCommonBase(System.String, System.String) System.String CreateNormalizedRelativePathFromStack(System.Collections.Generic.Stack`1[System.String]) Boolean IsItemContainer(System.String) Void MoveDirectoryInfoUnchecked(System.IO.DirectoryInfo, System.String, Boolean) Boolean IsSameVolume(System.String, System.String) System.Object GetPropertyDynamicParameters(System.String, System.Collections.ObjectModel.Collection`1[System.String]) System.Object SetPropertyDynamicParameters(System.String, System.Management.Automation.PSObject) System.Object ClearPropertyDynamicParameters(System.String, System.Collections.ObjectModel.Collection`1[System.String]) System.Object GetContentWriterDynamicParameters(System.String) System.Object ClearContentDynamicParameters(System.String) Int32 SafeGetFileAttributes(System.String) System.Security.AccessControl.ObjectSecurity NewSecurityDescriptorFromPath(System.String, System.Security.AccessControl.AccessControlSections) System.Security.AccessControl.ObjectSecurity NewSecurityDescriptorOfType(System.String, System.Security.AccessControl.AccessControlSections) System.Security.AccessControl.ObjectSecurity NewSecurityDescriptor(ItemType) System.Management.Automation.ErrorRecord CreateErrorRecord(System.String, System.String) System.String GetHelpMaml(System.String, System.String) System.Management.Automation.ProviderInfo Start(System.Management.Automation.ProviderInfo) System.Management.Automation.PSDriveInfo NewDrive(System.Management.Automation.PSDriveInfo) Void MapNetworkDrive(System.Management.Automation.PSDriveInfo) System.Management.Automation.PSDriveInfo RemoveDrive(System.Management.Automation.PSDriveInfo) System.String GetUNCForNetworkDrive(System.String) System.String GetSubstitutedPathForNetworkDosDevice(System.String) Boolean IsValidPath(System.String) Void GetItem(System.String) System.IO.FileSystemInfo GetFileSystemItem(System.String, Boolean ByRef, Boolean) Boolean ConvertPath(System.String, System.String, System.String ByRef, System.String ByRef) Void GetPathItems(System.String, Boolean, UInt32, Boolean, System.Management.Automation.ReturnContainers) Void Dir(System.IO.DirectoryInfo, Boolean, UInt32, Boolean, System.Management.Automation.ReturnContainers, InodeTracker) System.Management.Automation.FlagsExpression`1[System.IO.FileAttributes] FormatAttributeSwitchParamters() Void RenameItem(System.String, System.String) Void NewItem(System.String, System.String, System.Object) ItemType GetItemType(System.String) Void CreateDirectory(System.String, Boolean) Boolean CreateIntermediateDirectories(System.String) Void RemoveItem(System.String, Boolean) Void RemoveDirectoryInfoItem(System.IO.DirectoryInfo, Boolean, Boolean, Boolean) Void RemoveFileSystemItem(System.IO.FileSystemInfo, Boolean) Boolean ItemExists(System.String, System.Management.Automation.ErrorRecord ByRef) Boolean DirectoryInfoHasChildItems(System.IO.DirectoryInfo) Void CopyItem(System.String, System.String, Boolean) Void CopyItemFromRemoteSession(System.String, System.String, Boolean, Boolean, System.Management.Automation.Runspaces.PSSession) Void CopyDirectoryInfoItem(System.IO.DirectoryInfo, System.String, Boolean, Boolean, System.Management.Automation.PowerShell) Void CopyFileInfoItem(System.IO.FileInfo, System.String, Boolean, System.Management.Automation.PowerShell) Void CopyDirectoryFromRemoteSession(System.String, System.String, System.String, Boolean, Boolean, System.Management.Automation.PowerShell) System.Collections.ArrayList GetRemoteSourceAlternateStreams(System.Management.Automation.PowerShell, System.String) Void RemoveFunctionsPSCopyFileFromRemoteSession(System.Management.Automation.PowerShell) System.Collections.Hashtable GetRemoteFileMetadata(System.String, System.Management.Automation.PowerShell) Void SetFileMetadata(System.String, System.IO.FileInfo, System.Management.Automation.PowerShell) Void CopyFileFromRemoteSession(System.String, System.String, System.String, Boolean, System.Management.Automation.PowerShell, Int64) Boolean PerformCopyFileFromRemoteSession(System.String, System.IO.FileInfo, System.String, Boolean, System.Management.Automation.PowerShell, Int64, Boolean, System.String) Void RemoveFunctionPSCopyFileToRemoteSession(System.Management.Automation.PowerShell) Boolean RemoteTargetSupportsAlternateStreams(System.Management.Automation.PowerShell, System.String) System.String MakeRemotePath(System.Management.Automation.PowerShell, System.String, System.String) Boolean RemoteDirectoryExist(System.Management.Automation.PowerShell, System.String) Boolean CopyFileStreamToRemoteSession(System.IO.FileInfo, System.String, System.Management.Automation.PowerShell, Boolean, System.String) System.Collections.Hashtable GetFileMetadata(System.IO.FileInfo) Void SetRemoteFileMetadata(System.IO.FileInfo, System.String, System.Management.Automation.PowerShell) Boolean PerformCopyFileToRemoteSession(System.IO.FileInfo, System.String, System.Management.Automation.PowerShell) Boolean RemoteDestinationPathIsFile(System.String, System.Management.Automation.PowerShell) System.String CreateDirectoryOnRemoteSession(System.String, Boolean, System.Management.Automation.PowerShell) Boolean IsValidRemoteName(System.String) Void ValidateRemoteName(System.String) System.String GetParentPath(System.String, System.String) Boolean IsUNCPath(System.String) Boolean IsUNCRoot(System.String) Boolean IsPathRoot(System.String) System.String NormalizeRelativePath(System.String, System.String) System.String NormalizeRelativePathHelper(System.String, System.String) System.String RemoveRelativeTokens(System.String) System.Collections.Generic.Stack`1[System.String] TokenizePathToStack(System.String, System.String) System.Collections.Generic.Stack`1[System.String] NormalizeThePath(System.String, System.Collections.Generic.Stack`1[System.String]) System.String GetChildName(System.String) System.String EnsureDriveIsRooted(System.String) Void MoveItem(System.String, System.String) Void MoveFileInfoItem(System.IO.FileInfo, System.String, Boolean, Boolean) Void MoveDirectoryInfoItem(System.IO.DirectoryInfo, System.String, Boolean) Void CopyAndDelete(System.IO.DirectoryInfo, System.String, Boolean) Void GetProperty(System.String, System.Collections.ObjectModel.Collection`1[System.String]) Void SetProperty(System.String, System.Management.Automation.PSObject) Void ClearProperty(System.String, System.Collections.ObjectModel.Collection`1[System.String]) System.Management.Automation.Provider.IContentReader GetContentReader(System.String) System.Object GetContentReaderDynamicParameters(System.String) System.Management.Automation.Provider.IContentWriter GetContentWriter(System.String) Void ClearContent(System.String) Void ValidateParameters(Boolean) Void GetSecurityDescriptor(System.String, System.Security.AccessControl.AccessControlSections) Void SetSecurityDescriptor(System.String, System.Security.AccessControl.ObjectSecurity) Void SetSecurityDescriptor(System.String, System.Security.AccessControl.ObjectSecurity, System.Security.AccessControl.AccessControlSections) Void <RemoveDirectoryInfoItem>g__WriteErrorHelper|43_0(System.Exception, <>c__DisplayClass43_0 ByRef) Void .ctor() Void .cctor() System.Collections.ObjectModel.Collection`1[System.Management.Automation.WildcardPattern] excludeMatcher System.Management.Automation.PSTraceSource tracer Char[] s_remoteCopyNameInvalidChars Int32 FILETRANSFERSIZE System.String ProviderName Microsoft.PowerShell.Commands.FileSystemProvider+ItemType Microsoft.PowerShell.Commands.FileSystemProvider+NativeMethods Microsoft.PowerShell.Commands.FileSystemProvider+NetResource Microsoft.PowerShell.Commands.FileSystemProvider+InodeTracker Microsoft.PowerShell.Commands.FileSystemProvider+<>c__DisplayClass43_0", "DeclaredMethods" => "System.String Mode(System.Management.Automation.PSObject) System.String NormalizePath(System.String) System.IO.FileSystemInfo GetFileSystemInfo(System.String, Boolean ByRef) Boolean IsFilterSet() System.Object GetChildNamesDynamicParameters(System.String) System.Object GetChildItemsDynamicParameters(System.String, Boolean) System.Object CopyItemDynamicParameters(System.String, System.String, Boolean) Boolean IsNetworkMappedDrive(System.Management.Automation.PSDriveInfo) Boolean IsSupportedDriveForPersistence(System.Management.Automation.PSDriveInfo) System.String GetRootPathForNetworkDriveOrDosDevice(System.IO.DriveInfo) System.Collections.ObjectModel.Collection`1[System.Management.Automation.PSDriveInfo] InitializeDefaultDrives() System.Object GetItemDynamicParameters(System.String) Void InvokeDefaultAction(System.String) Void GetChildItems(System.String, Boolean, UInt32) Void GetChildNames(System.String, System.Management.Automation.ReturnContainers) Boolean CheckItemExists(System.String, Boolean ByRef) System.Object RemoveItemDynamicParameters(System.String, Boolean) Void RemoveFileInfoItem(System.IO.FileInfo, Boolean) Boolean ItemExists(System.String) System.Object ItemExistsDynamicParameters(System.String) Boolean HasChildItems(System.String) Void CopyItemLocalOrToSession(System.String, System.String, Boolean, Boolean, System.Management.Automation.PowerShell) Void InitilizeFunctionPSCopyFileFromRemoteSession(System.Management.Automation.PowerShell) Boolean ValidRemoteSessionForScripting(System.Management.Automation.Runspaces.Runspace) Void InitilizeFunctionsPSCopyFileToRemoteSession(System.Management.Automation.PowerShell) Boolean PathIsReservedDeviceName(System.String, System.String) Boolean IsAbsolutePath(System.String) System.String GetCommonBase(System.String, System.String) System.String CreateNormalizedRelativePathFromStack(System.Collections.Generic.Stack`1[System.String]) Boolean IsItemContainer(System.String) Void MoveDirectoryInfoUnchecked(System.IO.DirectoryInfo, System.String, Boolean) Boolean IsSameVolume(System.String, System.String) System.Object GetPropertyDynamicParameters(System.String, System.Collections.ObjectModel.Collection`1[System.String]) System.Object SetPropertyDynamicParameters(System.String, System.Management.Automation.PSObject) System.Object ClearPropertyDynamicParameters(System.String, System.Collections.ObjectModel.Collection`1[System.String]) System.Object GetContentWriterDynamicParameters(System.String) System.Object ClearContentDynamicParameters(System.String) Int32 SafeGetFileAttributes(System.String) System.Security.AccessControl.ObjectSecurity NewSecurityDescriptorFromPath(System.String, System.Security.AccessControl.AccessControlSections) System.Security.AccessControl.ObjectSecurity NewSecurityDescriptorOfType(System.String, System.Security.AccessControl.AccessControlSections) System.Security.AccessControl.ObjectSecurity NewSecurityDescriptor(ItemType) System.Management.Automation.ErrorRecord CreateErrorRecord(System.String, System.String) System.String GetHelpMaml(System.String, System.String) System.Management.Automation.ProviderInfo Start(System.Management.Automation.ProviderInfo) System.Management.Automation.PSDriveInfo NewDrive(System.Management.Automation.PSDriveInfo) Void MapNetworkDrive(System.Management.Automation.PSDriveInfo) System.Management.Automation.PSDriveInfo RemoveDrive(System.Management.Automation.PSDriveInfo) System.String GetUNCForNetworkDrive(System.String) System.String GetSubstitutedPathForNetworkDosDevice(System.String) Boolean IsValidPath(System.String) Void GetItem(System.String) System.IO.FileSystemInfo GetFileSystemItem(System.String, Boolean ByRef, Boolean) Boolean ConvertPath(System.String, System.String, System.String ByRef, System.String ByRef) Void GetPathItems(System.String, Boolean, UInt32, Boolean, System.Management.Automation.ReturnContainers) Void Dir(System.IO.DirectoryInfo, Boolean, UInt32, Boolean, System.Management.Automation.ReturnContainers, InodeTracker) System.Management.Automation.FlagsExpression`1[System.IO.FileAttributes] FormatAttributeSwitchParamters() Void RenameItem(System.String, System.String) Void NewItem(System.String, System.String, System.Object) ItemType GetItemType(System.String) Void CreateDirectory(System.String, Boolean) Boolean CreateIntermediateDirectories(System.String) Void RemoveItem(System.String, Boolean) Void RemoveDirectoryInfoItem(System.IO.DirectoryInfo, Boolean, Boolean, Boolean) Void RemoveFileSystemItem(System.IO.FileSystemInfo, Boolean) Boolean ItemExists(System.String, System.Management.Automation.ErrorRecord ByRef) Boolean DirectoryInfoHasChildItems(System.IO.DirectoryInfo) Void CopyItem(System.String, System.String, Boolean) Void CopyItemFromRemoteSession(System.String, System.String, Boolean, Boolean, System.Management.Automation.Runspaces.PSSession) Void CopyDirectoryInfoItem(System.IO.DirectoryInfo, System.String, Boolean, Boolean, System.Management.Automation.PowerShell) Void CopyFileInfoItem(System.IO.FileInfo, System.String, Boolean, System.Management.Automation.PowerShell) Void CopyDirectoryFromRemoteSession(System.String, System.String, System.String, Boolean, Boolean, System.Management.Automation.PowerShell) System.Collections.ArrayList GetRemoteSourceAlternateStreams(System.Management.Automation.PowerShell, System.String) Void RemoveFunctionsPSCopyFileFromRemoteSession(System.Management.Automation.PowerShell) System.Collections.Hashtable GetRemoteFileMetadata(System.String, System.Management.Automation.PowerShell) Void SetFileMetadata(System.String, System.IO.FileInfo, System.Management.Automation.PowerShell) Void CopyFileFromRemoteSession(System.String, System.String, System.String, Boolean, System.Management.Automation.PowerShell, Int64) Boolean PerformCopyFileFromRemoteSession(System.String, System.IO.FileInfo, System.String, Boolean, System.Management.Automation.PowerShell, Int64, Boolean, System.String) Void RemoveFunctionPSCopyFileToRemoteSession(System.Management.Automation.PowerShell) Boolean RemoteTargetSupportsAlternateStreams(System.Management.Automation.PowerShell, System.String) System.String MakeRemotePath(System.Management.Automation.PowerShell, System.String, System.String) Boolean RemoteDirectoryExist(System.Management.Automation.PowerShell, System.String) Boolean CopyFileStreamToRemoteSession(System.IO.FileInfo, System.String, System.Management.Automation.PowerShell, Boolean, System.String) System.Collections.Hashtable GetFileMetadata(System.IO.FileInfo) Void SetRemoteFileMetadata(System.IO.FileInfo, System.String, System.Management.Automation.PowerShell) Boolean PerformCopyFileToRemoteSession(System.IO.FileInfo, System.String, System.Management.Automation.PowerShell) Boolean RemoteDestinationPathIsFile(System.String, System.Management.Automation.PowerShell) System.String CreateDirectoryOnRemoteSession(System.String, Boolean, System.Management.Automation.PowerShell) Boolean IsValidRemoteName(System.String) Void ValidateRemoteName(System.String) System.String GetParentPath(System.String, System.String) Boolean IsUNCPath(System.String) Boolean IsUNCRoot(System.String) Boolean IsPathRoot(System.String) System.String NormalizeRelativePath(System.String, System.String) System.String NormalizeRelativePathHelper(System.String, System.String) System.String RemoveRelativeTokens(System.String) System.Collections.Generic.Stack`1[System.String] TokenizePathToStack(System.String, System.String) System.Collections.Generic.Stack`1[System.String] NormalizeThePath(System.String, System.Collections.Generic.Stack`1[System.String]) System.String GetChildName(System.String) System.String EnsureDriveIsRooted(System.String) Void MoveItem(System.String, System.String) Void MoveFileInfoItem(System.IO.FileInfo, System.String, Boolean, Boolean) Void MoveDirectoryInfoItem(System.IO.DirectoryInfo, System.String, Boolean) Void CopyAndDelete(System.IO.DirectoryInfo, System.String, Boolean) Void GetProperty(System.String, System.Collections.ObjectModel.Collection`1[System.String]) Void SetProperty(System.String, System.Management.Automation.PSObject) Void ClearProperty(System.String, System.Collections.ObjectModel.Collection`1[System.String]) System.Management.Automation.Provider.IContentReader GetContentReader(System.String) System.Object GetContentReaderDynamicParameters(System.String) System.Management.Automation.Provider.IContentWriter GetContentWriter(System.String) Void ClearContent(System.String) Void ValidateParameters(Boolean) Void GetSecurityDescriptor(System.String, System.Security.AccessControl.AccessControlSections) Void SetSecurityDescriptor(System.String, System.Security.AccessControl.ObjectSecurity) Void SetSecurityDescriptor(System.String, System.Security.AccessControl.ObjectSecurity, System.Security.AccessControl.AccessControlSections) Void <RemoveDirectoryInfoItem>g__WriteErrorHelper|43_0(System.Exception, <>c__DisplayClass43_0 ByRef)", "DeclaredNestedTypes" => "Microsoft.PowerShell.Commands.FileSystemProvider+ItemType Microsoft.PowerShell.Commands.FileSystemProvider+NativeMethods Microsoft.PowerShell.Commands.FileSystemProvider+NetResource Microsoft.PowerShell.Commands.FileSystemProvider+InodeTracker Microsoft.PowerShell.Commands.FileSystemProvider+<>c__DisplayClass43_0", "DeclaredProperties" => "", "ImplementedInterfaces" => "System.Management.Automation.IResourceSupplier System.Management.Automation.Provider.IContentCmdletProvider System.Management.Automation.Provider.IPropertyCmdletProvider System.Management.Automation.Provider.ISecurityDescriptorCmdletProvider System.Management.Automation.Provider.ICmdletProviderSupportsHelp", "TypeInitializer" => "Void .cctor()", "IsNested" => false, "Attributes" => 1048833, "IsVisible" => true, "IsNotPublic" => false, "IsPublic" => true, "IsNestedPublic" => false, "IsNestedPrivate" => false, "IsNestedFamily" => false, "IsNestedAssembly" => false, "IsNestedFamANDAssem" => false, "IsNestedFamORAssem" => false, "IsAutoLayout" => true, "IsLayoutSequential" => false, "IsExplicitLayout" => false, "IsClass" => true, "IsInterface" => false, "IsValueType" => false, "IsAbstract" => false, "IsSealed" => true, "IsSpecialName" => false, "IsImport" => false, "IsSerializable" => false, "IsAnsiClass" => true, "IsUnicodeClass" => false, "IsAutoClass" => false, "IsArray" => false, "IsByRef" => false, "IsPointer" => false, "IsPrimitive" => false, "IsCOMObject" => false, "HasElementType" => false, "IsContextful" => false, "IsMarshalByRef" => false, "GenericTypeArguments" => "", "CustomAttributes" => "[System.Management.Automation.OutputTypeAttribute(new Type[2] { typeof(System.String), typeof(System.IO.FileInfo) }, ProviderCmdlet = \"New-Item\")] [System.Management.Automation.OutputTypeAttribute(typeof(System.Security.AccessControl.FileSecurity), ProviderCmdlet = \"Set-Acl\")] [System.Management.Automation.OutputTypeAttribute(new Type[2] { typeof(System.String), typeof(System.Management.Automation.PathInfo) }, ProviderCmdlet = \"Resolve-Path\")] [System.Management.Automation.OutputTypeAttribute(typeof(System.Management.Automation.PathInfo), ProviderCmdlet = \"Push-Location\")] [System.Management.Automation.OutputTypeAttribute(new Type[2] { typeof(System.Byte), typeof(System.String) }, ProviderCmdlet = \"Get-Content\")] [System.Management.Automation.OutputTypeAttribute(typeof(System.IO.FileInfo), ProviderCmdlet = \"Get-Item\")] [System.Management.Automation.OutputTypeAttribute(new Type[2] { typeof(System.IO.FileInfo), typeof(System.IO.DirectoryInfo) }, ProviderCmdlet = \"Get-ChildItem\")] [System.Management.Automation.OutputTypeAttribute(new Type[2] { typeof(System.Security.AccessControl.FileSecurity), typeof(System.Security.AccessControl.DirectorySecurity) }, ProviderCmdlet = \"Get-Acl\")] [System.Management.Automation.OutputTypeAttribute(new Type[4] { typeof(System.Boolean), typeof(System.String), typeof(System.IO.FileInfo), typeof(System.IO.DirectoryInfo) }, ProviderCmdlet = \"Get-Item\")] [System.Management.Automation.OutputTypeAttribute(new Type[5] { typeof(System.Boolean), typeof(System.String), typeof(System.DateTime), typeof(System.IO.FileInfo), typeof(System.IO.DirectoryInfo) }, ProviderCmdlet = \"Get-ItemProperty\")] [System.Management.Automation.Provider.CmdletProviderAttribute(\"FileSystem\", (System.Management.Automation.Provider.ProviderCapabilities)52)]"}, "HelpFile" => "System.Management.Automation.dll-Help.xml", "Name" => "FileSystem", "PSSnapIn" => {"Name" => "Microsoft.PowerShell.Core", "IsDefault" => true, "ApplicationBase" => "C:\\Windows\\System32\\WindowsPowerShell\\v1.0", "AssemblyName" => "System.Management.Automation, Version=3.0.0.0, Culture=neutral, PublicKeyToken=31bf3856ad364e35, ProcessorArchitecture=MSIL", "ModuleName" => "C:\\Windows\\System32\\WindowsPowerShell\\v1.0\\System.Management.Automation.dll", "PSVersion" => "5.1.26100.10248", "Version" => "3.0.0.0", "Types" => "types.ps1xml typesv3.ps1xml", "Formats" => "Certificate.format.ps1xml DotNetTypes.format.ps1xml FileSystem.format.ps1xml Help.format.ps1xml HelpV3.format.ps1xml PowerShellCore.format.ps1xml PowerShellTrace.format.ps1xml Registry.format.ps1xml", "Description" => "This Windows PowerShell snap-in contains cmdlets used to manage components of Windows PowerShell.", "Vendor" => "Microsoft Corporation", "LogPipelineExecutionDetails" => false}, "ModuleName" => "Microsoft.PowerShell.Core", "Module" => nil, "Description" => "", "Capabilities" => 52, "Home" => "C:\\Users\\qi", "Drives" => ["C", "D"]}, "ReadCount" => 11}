package com.qingmiao.jxau.data

import java.time.LocalDateTime
import java.time.ZoneId

/** 桌面小组件快照：纯函数生成，方便单元测试。lines 与 footer 保持原有语义，供紧凑卡片使用。 */
data class WidgetSnapshot(
    val dateLabel: String,
    val weekLabel: String,
    val lines: List<String>,
    val footer: String,
    /** 标准卡片用：今日剩余/当前课程（最多 5 节，含时间） */
    val todayLines: List<String> = emptyList(),
    val todayEmptyHint: String = "今天没有课",
    /** 大卡片用：明日课程预览（最多 3 节） */
    val tomorrowLabel: String = "",
    val tomorrowLines: List<String> = emptyList(),
    val todoSummary: String = "",
    val lifeSummary: String = "",
)

fun buildWidgetSnapshot(state: PersistedState, now: LocalDateTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))): WidgetSnapshot {
    val settings = state.settings
    val today = now.toLocalDate()
    val tomorrow = today.plusDays(1)
    val week = DateUtils.currentWeek(settings, fallback = state.semester.currentWeek, today = today)
    val day = today.dayOfWeek.value
    val times = settings.periodTimes
    val todays = state.courses.filter { it.day == day && it.activeIn(week) }.sortedBy { it.start }
    fun minutesOf(hhmm: String): Int = DateUtils.parseMinutes(hhmm) ?: 0
    val nowMinutes = now.hour * 60 + now.minute
    fun formatLine(c: Course): String {
        val start = times.getOrNull(c.start - 1)?.start.orEmpty()
        val end = times.getOrNull(c.end - 1)?.end.orEmpty()
        val room = if (c.room.isBlank()) "" else " @ ${c.room}"
        return "$start-$end ${c.name}$room"
    }
    val lines = todays.take(3).map(::formatLine)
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
    val tomorrowWeek = DateUtils.currentWeek(settings, fallback = state.semester.currentWeek, today = tomorrow)
    val tomorrows = state.courses.filter { it.day == tomorrow.dayOfWeek.value && it.activeIn(tomorrowWeek) }.sortedBy { it.start }
    val tomorrowLines = tomorrows.take(3).map(::formatLine)
    val pendingParcels = state.parcels.count { !it.picked }
    val powerInsight = computePowerInsight(state)
    val powerText = powerInsight.latestBalance?.let {
        if (powerInsight.unit == "kWh") "电量 ${"%.1f".format(it)} 度" else "电费 ${"%.2f".format(it)} 元"
    }.orEmpty()
    val lifeSummary = listOfNotNull(
        powerText.takeIf { it.isNotBlank() },
        if (pendingParcels > 0) "待取 $pendingParcels 件" else null,
    ).joinToString(" · ").ifBlank { "电量与快递暂无快照" }
    return WidgetSnapshot(
        dateLabel = "${today.monthValue}月${today.dayOfMonth}日 $weekday",
        weekLabel = "第${week}周",
        lines = lines,
        footer = footer,
        todayLines = todays.take(5).map(::formatLine),
        todayEmptyHint = "今天没有课",
        tomorrowLabel = "${tomorrow.monthValue}月${tomorrow.dayOfMonth}日 周${"一二三四五六日"[tomorrow.dayOfWeek.value - 1]}",
        tomorrowLines = tomorrowLines,
        todoSummary = if (dueTodos > 0) "$dueTodos 项待办到期" else "今日无到期待办",
        lifeSummary = lifeSummary,
    )
}
