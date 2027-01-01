package com.qingmiao.jxau.data

import java.time.LocalDateTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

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
    /** v2.25.0：最近一场考试、乐跑进度、照明/空调电量与自习建议。 */
    val examText: String = "",
    /** v2.33.0：明日正式考试提示（非空时小组件优先展示，如「明日考试：高等数学…」）。 */
    val examTomorrowText: String = "",
    val runText: String = "",
    val powerText: String = "",
    val studyHintText: String = "",
)

private data class ExamSummaryCandidate(val date: LocalDate, val title: String, val reference: Boolean)

/** 合并教务考试与考试日历条目，优先展示官方/自定义考试；仅剩参考窗口时明确标注「参考」。 */
fun nextExamSummary(exams: List<ExamRecord>, plans: List<ExamPlanItem>, today: LocalDate): String {
    fun cleanTitle(raw: String): String = raw.trim().ifBlank { "考试安排" }
    fun isReference(item: ExamPlanItem): Boolean =
        !item.official && (item.id.startsWith("ref_") || item.title.contains("参考"))

    val schoolExams = exams.mapNotNull { exam ->
        val date = DateUtils.examStartDateTime(exam)?.toLocalDate()
            ?: DateUtils.parseDate(exam.time)
            ?: DateUtils.parseDate(exam.dateHint)
            ?: return@mapNotNull null
        if (date.isBefore(today)) null else ExamSummaryCandidate(date, cleanTitle(exam.name), false)
    }
    val planExams = plans.mapNotNull { item ->
        val date = item.localDate() ?: return@mapNotNull null
        if (date.isBefore(today)) null else ExamSummaryCandidate(date, cleanTitle(item.title), isReference(item))
    }
    val all = schoolExams + planExams
    val preferred = all.filterNot { it.reference }
    val pool = if (preferred.isNotEmpty()) preferred else all
    val next = pool.minWithOrNull(compareBy<ExamSummaryCandidate> { it.date }.thenBy { it.title }) ?: return ""
    val days = ChronoUnit.DAYS.between(today, next.date)
    val whenText = when (days) {
        0L -> "今天开考"
        1L -> "明天考试"
        else -> "${days}天后"
    }
    val suffix = if (next.reference) "（参考）" else ""
    return "最近考试：${next.title} · ${whenText}（${next.date.monthValue}月${next.date.dayOfMonth}日）$suffix"
}

fun runProgressSummary(completedKm: Double, targetKm: Double): String {
    val target = if (targetKm.isFinite() && targetKm > 0.0) targetKm else 0.0
    val done = if (completedKm.isFinite()) completedKm.coerceAtLeast(0.0) else 0.0
    if (target <= 0.0) return "乐跑自查 已达标"
    val doneLabel = String.format(Locale.US, "%.1f", done)
    val targetLabel = String.format(Locale.US, "%.1f", target)
    if (done >= target) return "乐跑自查 $doneLabel/${targetLabel}km · 已达标"
    val percent = (done / target * 100.0).roundToInt().coerceIn(0, 100)
    return "乐跑自查 $doneLabel/${targetLabel}km ($percent%)"
}

/** 纯函数：按来源最新快照拼接照明/空调余量，无两路读数时回退到最新一条快照。 */
fun powerSnapshotSummary(state: PersistedState): String {
    val snapshots = state.electricitySnapshots.filter { it.remainingKwh.isFinite() && it.remainingKwh >= 0.0 }
    fun latestOf(source: String): ElectricitySnapshot? = snapshots
        .filter { it.source == source }
        .maxByOrNull { it.capturedAt }
    fun labelOf(source: String): String = when (source) {
        "lighting" -> "照明"
        "cloud_aircon" -> "空调"
        "energy" -> "能源"
        "wanxiao" -> "校园电"
        "aircon" -> "空调"
        else -> "电量"
    }
    fun format(snapshot: ElectricitySnapshot): String =
        "${labelOf(snapshot.source)} ${String.format(Locale.US, "%.1f", snapshot.remainingKwh)}度"

    val lighting = latestOf("lighting")
    val aircon = latestOf("cloud_aircon")
    if (lighting != null || aircon != null) {
        return listOfNotNull(lighting, aircon).joinToString(" · ") { format(it) }
    }
    val latest = snapshots.maxByOrNull { it.capturedAt } ?: return ""
    return format(latest)
}

/** 依据今日课程与当前时间给出保守的两节自习空档建议；不联网、不依赖 Android。 */
fun studyHintSummary(courses: List<Course>, now: LocalDateTime, periodTimes: List<PeriodTime>): String {
    val total = periodTimes.size.coerceAtMost(12)
    if (total <= 0) return "暂无节次时间，可自行安排自习"
    val occupied = BooleanArray(total)
    courses.forEach { course ->
        val from = (course.start - 1).coerceIn(0, total - 1)
        val to = (course.end - 1).coerceIn(from, total - 1)
        for (i in from..to) occupied[i] = true
    }
    if (occupied.none { it }) return "今天没有课 · 可安排自习"

    val nowMinutes = now.hour * 60 + now.minute
    val spans = periodTimes.take(total).map { DateUtils.parseMinutes(it.start) to DateUtils.parseMinutes(it.end) }
    fun sectionLabel(index: Int): String = when {
        index < 4 -> "上午"
        index < 8 -> "午后"
        else -> "晚间"
    }
    val currentIndex = spans.indexOfFirst { (start, end) ->
        start != null && end != null && nowMinutes in start until end
    }
    if (currentIndex >= 0 && !occupied[currentIndex]) {
        var right = currentIndex
        while (right < total - 1 && !occupied[right + 1]) right++
        return if (currentIndex == right) {
            "第${currentIndex + 1}节空闲，可安排自习"
        } else {
            "第${currentIndex + 1}-${currentIndex + 2}节空闲，可安排自习"
        }
    }

    val startIndex = if (currentIndex >= 0) {
        currentIndex + 1
    } else {
        spans.indexOfFirst { (start, _) -> start != null && start > nowMinutes }.let { if (it >= 0) it else total }
    }
    var singleIndex = -1
    var index = startIndex
    while (index < total) {
        if (occupied[index]) {
            index++
            continue
        }
        var end = index
        while (end + 1 < total && !occupied[end + 1]) end++
        if (end - index + 1 >= 2) {
            return "${sectionLabel(index)}第${index + 1}-${index + 2}节可安排自习"
        }
        if (singleIndex < 0) singleIndex = index
        index = end + 1
    }
    if (singleIndex >= 0) return "${sectionLabel(singleIndex)}第${singleIndex + 1}节空闲，可安排自习"
    val lastEnd = spans.mapNotNull { it.second }.maxOrNull() ?: 0
    return if (nowMinutes >= lastEnd) "今日课程已结束，可安排复习" else "今日课程较多，可安排课后复习"
}

fun buildWidgetSnapshot(
    state: PersistedState,
    now: LocalDateTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai")),
    holidayRules: Map<String, Int> = emptyMap(),
    weekOverrides: Map<String, Int> = emptyMap(),
    skipOfficialBreaks: Boolean = false,
    examItems: List<ExamPlanItem> = emptyList(),
    runCompletedKm: Double? = null,
    runTargetKm: Double = 40.0,
    powerTextOverride: String? = null,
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
    val snapshotPowerText = powerTextOverride ?: powerSnapshotSummary(state)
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
        examText = nextExamSummary(state.exams, examItems, today),
        examTomorrowText = MorningBriefingLogic.tomorrowExamSummary(state.exams, examItems, today.plusDays(1)),
        runText = runCompletedKm?.let { runProgressSummary(it, runTargetKm) }.orEmpty(),
        powerText = snapshotPowerText,
        studyHintText = studyHintSummary(todays, now, times),
    )
}
