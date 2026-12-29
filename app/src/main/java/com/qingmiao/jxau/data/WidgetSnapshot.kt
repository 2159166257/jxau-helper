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
    /** v2.24.0 增强：当前/下一节课动态提示（含剩余分钟或倒计时）。 */
    val focusText: String = "",
    /** v2.24.0 增强：学期周次进度（如「第12周/20周 · 学期已过 60%」）。 */
    val progressText: String = "",
)

fun buildWidgetSnapshot(
    state: PersistedState,
    now: LocalDateTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai")),
    holidayRules: Map<String, Int> = emptyMap(),
    weekOverrides: Map<String, Int> = emptyMap(),
    skipOfficialBreaks: Boolean = false,
): WidgetSnapshot {
    val settings = state.settings
    val today = now.toLocalDate()
    val tomorrow = today.plusDays(1)
    val day = HolidayAdjust.effectiveDayOfWeek(today, holidayRules, skipOfficialBreaks)
    val week = HolidayAdjust.effectiveWeek(settings, state.semester.currentWeek, today, weekOverrides)
    val times = settings.periodTimes
    val todays = state.courses.filter { day != HolidayAdjust.OFF && it.day == day && it.activeIn(week) }.sortedBy { it.start }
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
    val isAdjusted = day != today.dayOfWeek.value || (holidayRules.containsKey(today.toString()) && day == 0)
    val nextText = when {
        next != null -> "下一节 ${times.getOrNull(next.start - 1)?.start.orEmpty()} ${next.name}"
        day == HolidayAdjust.OFF -> if (isAdjusted) "今日调休放假" else "今天没有课"
        todays.isEmpty() -> if (isAdjusted) "调休日无排课" else "今天没有课"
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
    val tomorrowWeek = HolidayAdjust.effectiveWeek(settings, state.semester.currentWeek, tomorrow, weekOverrides)
    val tomorrowDow = HolidayAdjust.effectiveDayOfWeek(tomorrow, holidayRules, skipOfficialBreaks)
    val tomorrows = state.courses.filter { tomorrowDow != HolidayAdjust.OFF && it.day == tomorrowDow && it.activeIn(tomorrowWeek) }.sortedBy { it.start }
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
    val current = todays.firstOrNull { c ->
        val start = times.getOrNull(c.start - 1)?.start.orEmpty()
        val end = times.getOrNull(c.end - 1)?.end.orEmpty()
        nowMinutes in minutesOf(start) until minutesOf(end)
    }
    val focusText = when {
        current != null -> {
            val end = minutesOf(times.getOrNull(current.end - 1)?.end.orEmpty())
            "正在上课 ${current.name}" + (current.room.takeIf { it.isNotBlank() }?.let { " @ $it" } ?: "") + " · 剩 ${(end - nowMinutes).coerceAtLeast(0)} 分钟"
        }
        next != null -> {
            val start = minutesOf(times.getOrNull(next.start - 1)?.start.orEmpty())
            "下一节 ${times.getOrNull(next.start - 1)?.start.orEmpty()} ${next.name}" + (next.room.takeIf { it.isNotBlank() }?.let { " @ $it" } ?: "") + " · ${(start - nowMinutes).coerceAtLeast(0)} 分钟后"
        }
        day == HolidayAdjust.OFF -> if (isAdjusted) "今日调休放假 · 好好休息" else "今天没有课 · 可安排自习"
        else -> "今日课程已结束 · 可安排复习"
    }
    val totalWeeks = settings.totalWeeks.coerceAtLeast(1)
    val progressText = if (week in 1..totalWeeks) "第${week}周 / 共${totalWeeks}周 · 学期进度 ${(week * 100 / totalWeeks).coerceIn(0, 100)}%" else "假期 · 暂无教学周进度"
    return WidgetSnapshot(
        dateLabel = "${today.monthValue}月${today.dayOfMonth}日 $weekday",
        weekLabel = (if (isAdjusted) "调休·" else "") + if (week in 1..30) "第${week}周" else "假期",
        lines = lines,
        footer = footer,
        todayLines = todays.take(5).map(::formatLine),
        todayEmptyHint = nextText.takeIf { todays.isEmpty() } ?: "今天没有课",
        tomorrowLabel = "${tomorrow.monthValue}月${tomorrow.dayOfMonth}日 " + if (tomorrowDow in 1..7) "周${"一二三四五六日"[tomorrowDow - 1]}" + (if (tomorrowDow != tomorrow.dayOfWeek.value) "（调休）" else "") else "放假",
        tomorrowLines = tomorrowLines,
        todoSummary = if (dueTodos > 0) "$dueTodos 项待办到期" else "今日无到期待办",
        lifeSummary = lifeSummary,
        focusText = focusText,
        progressText = progressText,
    )
}
