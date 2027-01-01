package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 每日早报（v2.33.0，纯 Kotlin 逻辑可单测）：
 * - 聚合「今天课表 / 今天或明天考试（教务考试安排 + 考证日历）/ 待办 / 电量 / 快递 / 最近倒计时」；
 * - 与桌面小组件的「明日考试」预测共用同一套 examOnDate 判定，口径一致。
 */
data class MorningBriefing(
    val id: String,
    val title: String,
    val body: String,
    val route: String = "home",
    val generatedAt: Long,
)

object MorningBriefingLogic {
    const val KIND = "morning_brief"
    const val DEFAULT_HOUR = 7
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

    fun examCandidates(exams: List<ExamRecord>, plans: List<ExamPlanItem>): List<Pair<LocalDate, String>> {
        val out = mutableListOf<Pair<LocalDate, String>>()
        exams.forEach { exam ->
            val date = DateUtils.examStartDateTime(exam)?.toLocalDate()
                ?: DateUtils.parseDate(exam.time)
                ?: DateUtils.parseDate(exam.dateHint)
                ?: return@forEach
            val label = exam.name.trim().ifBlank { "考试" }
            out += date to label
        }
        plans.forEach { item ->
            val date = item.localDate() ?: return@forEach
            // 参考窗口（如“2026年6月参考”）不算正式考试，不进入早报/明日考试提醒
            val reference = !item.official && (item.id.startsWith("ref_") || item.title.contains("参考"))
            if (reference) return@forEach
            out += date to item.title.trim().ifBlank { "考试" }
        }
        return out
    }

    /** 某一天有哪些考试（去重同名），返回 "名称（时间）" 文本列表。 */
    fun examsOn(
        exams: List<ExamRecord>,
        plans: List<ExamPlanItem>,
        date: LocalDate,
    ): List<String> {
        val seen = LinkedHashSet<String>()
        exams.forEach { exam ->
            val d = DateUtils.examStartDateTime(exam)?.toLocalDate()
                ?: DateUtils.parseDate(exam.time)
                ?: DateUtils.parseDate(exam.dateHint)
                ?: return@forEach
            if (d == date) {
                val time = DateUtils.examStartDateTime(exam)?.format(TIME_FMT).orEmpty()
                val room = exam.room.trim()
                val suffix = listOf(time, room).filter { it.isNotBlank() }.joinToString(" ")
                val name = exam.name.trim().ifBlank { "考试" }
                seen += if (suffix.isNotBlank()) "$name $suffix" else name
            }
        }
        plans.forEach { item ->
            val d = item.localDate() ?: return@forEach
            val reference = !item.official && (item.id.startsWith("ref_") || item.title.contains("参考"))
            if (d == date && !reference) {
                seen += item.title.trim().ifBlank { "考试" }
            }
        }
        return seen.toList()
    }

    /**
     * 桌面小组件用：明天有正式考试时输出「明日考试：…」，否则空串（调用方回退到最近考试）。
     */
    fun tomorrowExamSummary(exams: List<ExamRecord>, plans: List<ExamPlanItem>, tomorrow: LocalDate): String {
        val list = examsOn(exams, plans, tomorrow)
        if (list.isEmpty()) return ""
        val shown = list.take(2).joinToString("；")
        val more = if (list.size > 2) " 等${list.size}场" else ""
        return "明日考试：$shown$more"
    }

    fun build(
        state: PersistedState,
        examItems: List<ExamPlanItem> = emptyList(),
        runCompletedKm: Double? = null,
        runTargetKm: Double = 40.0,
        now: LocalDateTime = LocalDateTime.now(ZoneId.of("Asia/Shanghai")),
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
    ): MorningBriefing {
        val settings = state.settings
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        val week = Holidays.effectiveWeek(settings, state.semester.currentWeek, today, weekOverrides)
        val effDay = Holidays.effectiveDay(today, holidayRules, skipOfficialBreaks)
        val times = settings.periodTimes
        val todays = state.courses
            .filter { effDay != HolidayAdjust.OFF && it.day == effDay && it.activeIn(week) }
            .sortedWith(compareBy<Course> { it.start }.thenBy { it.end })
        val sb = StringBuilder()
        // 1) 课程
        sb.append(
            when {
                todays.isEmpty() -> if (effDay == HolidayAdjust.OFF) "今天调休放假，无课程安排。" else "今天全天无课，可以安排自习或休息。"
                else -> {
                    val shown = todays.take(3).joinToString("；") { c ->
                        val t = times.getOrNull(c.start - 1)?.start.orEmpty()
                        val room = if (c.room.isBlank()) "" else "@${c.room}"
                        "${t.ifBlank { "第${c.start}节" }}《${c.name}》$room"
                    }
                    val more = if (todays.size > 3) " 等共${todays.size}节" else ""
                    "今天 ${todays.size} 节课：$shown$more"
                }
            }
        )
        // 2) 考试
        val todayExams = examsOn(state.exams, examItems, today)
        val tomorrowExams = examsOn(state.exams, examItems, tomorrow)
        if (todayExams.isNotEmpty()) {
            sb.append("\n📝 今天考试 ${todayExams.size} 场：").append(todayExams.take(2).joinToString("；"))
        } else if (tomorrowExams.isNotEmpty()) {
            sb.append("\n📝 明天考试 ${tomorrowExams.size} 场：").append(tomorrowExams.take(2).joinToString("；"))
        } else {
            val next = nextExamSummary(state.exams, examItems, today)
            if (next.isNotBlank()) sb.append("\n📝 ").append(next)
        }
        // 3) 待办
        val pendingTodos = state.todos.filter { !it.done }
        val dueTodos = pendingTodos.filter { t ->
            val d = DateUtils.parseDate(t.dueDate)
            d != null && !d.isAfter(today)
        }
        if (pendingTodos.isNotEmpty()) {
            val preview = dueTodos.take(2).joinToString("、") { it.title.take(12) }
            sb.append("\n✅ 待办：未完成 ${pendingTodos.size} 项")
            if (dueTodos.isNotEmpty()) sb.append("，其中 ${dueTodos.size} 项已到期").append(if (preview.isNotBlank()) "（$preview）" else "")
        }
        // 4) 电量 / 快递 / 倒计时
        val power = powerSnapshotSummary(state)
        if (power.isNotBlank()) sb.append("\n⚡ ").append(power)
        val pendingParcels = state.parcels.count { !it.picked }
        if (pendingParcels > 0) sb.append("\n📦 待取快递 $pendingParcels 件")
        val upcoming = state.countdowns.mapNotNull { ev ->
            val d = DateUtils.parseDate(ev.targetDate) ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, d)
            if (days >= 0 && days <= 60) Triple(ev.title, days, d) else null
        }.sortedBy { it.second }
        if (upcoming.isNotEmpty()) {
            val first = upcoming.first()
            sb.append("\n⏳ ").append(first.first.take(20)).append(if (first.second == 0L) " 就是今天" else " 还有 ${first.second} 天")
        }
        val runText = runCompletedKm?.let { runProgressSummary(it, runTargetKm) }
        if (!runText.isNullOrBlank()) sb.append("\n🏃 ").append(runText)

        val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[today.dayOfWeek.value - 1]
        val weekLabel = if (week in 1..30) "第${week}周" else "假期"
        val title = "早安 · ${today.monthValue}月${today.dayOfMonth}日 $weekday · $weekLabel"
        return MorningBriefing(
            id = "${KIND}:${today}",
            title = title,
            body = sb.toString(),
            route = "home",
            generatedAt = now.atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(),
        )
    }

    /** 距离下一个 HH:00 的毫秒数（用于 WorkManager initialDelay，上海时区）。 */
    fun millisUntilNextHour(nowMillis: Long, hour: Int): Long {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone)
        var target = now.toLocalDate().atTime(hour.coerceIn(0, 23), 0).atZone(zone)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return ChronoUnit.MILLIS.between(now, target).coerceAtLeast(60_000L)
    }
}

/** 内部别名，避免与 UI 层其他 Holiday 名字冲突。 */
internal object Holidays {
    fun effectiveWeek(settings: AppSettings, fallbackWeek: Int, date: LocalDate, weekOverrides: Map<String, Int>): Int =
        HolidayAdjust.effectiveWeek(settings, fallbackWeek, date, weekOverrides)

    fun effectiveDay(date: LocalDate, rules: Map<String, Int>, skipOfficialBreaks: Boolean): Int =
        HolidayAdjust.effectiveDayOfWeek(date, rules, skipOfficialBreaks)
}
