package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 无课日历与连休规划（v2.33.0，纯 Kotlin 可单测）：
 * - 按「真实日期 + 校历调休规则（HolidayAdjust）」计算当天实际要上的课；
 * - 输出每日空闲节次、休息时段（如 08:00–10:00 空闲 120 分钟）、全天无课/半天无课标签；
 * - 检测未来一段时间的连休窗口（周末自然连休、节假日、调休拼接、课表错峰连休）；
 * - 支持两种筛选口径：ALL_DAY_FREE（全天无课）/ NO_MORNING_CLASS（无 1-2 节早课，适合睡懒觉/短途出行）。
 */
enum class FreeDayQualify { ALL_DAY_FREE, NO_MORNING_CLASS }

enum class FreeDayStatus { FULL_FREE, NO_MORNING, PARTIAL_FREE, BUSY, HOLIDAY_OFF }

data class FreeWindow(
    /** 1-based 起始节 */
    val startPeriod: Int,
    /** 1-based 结束节 */
    val endPeriod: Int,
    val startTime: String,
    val endTime: String,
    val minutes: Int,
) {
    fun rangeLabel(): String = if (startPeriod == endPeriod) "第${startPeriod}节" else "第${startPeriod}-${endPeriod}节"
}

data class FreeDayInfo(
    val date: LocalDate,
    /** 1..7（周一..周日，真实星期几） */
    val dayOfWeek: Int,
    /** 生效周次（遵循调休周次覆盖） */
    val week: Int,
    /** 生效星期（调休后可能不同于真实星期几；0 = 放假不上课） */
    val effectiveDay: Int,
    val classes: List<Course>,
    val busyPeriods: List<Int>,
    val freeWindows: List<FreeWindow>,
    val status: FreeDayStatus,
    val statusLabel: String,
    /** 是否法定/校历假期（如寒暑假、国庆等 EVENTS 区间） */
    val isSchoolBreak: Boolean,
    /** 是否在调休规则中被改为放假或调整到别的星期几 */
    val adjusted: Boolean,
    val ruleNote: String,
)

data class BreakWindow(
    val start: LocalDate,
    val end: LocalDate,
    val days: Int,
    val title: String,
    val reason: String,
    /** 该连休中真正无课/符合条件的日期数（允许中间夹有课但整体仍 >= minDays？不：默认要求窗口内每天都符合条件） */
    val freeDates: List<LocalDate>,
)

object FreeTimePlanner {
    private const val PERIODS = 12

    /** 某天的生效星期（0=放假），按真实星期与调休规则。 */
    fun effectiveDayOf(date: LocalDate, holidayRules: Map<String, Int>, skipOfficialBreaks: Boolean): Int =
        HolidayAdjust.effectiveDayOfWeek(date, holidayRules, skipOfficialBreaks)

    fun effectiveWeekOf(settings: AppSettings, semesterWeek: Int, date: LocalDate, weekOverrides: Map<String, Int>): Int =
        HolidayAdjust.effectiveWeek(settings, semesterWeek, date, weekOverrides)

    /** 计算某天要上的课（已按生效星期、生效周次、调休放假过滤，按开始节次排序）。 */
    fun classesOn(
        date: LocalDate,
        courses: List<Course>,
        settings: AppSettings,
        semesterWeek: Int,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = true,
    ): List<Course> {
        val effDay = effectiveDayOf(date, holidayRules, skipOfficialBreaks)
        if (effDay == HolidayAdjust.OFF) return emptyList()
        val week = effectiveWeekOf(settings, semesterWeek, date, weekOverrides)
        return courses.filter { it.day == effDay && it.activeIn(week) }.sortedWith(compareBy<Course> { it.start }.thenBy { it.end }.thenBy { it.name })
    }

    /** 某天 12 节的占用位图：bit i (0..11) = 第 i+1 节有课。 */
    fun busyMask(classes: List<Course>): Int {
        var mask = 0
        classes.forEach { c ->
            val from = (c.start - 1).coerceIn(0, PERIODS - 1)
            val to = (c.end - 1).coerceIn(from, PERIODS - 1)
            for (i in from..to) mask = mask or (1 shl i)
        }
        return mask
    }

    /** 一天完整画像。periodTimes 来自 settings.periodTimes；缺失时段用 DEFAULT_PERIOD_TIMES 兜底。 */
    fun describeDay(
        date: LocalDate,
        courses: List<Course>,
        settings: AppSettings,
        semesterWeek: Int,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = true,
    ): FreeDayInfo {
        val effDay = effectiveDayOf(date, holidayRules, skipOfficialBreaks)
        val week = effectiveWeekOf(settings, semesterWeek, date, weekOverrides)
        val times = settings.periodTimes.takeIf { it.size >= PERIODS } ?: DEFAULT_PERIOD_TIMES
        val isOfficialBreak = HolidayAdjust.isOfficialSchoolBreak(date)
        val key = date.toString()
        val hasRule = holidayRules.containsKey(key) || weekOverrides.containsKey(key)
        val cls = classesOn(date, courses, settings, semesterWeek, holidayRules, weekOverrides, skipOfficialBreaks)
        val mask = busyMask(cls)
        val busyPeriods = (0 until PERIODS).filter { (mask shr it) and 1 == 1 }.map { it + 1 }
        val freeWindows = mutableListOf<FreeWindow>()
        var i = 0
        while (i < PERIODS) {
            if ((mask shr i) and 1 == 1) {
                i++
                continue
            }
            var j = i
            while (j + 1 < PERIODS && ((mask shr (j + 1)) and 1 == 0)) j++
            val startTime = times.getOrNull(i)?.start ?: ""
            val endTime = times.getOrNull(j)?.end ?: ""
            val minutes = (DateUtils.parseMinutes(endTime) ?: 0) - (DateUtils.parseMinutes(startTime) ?: 0)
            if (startTime.isNotBlank() && endTime.isNotBlank() && minutes > 0) {
                freeWindows += FreeWindow(i + 1, j + 1, startTime, endTime, minutes)
            }
            i = j + 1
        }
        val morningBusy = (1..2).any { it in busyPeriods }
        val status: FreeDayStatus = when {
            effDay == HolidayAdjust.OFF -> FreeDayStatus.HOLIDAY_OFF
            cls.isEmpty() -> FreeDayStatus.FULL_FREE
            !morningBusy -> FreeDayStatus.NO_MORNING
            freeWindows.any { it.minutes >= 90 } -> FreeDayStatus.PARTIAL_FREE
            else -> FreeDayStatus.BUSY
        }
        val label = when (status) {
            FreeDayStatus.HOLIDAY_OFF -> if (isOfficialBreak) "假期" else "调休放假"
            FreeDayStatus.FULL_FREE -> if (isOfficialBreak) "假期 · 无课" else "全天无课"
            FreeDayStatus.NO_MORNING -> "无早八 · 错峰空闲"
            FreeDayStatus.PARTIAL_FREE -> "有课 · 含空档"
            FreeDayStatus.BUSY -> "满课"
        }
        val ruleNote = when {
            !hasRule -> ""
            effDay == HolidayAdjust.OFF -> "调休/规则：当日放假"
            effDay != date.dayOfWeek.value -> "调休/规则：按周${"一二三四五六日"[effDay - 1]}课表上课"
            else -> ""
        }
        return FreeDayInfo(
            date = date,
            dayOfWeek = date.dayOfWeek.value,
            week = week,
            effectiveDay = effDay,
            classes = cls,
            busyPeriods = busyPeriods,
            freeWindows = freeWindows,
            status = status,
            statusLabel = label,
            isSchoolBreak = isOfficialBreak,
            adjusted = hasRule,
            ruleNote = ruleNote,
        )
    }

    /** 是否满足连休口径。NO_MORNING_CLASS 也把「全天无课/放假」算作符合。 */
    fun qualifies(info: FreeDayInfo, mode: FreeDayQualify): Boolean = when (mode) {
        FreeDayQualify.ALL_DAY_FREE -> info.status == FreeDayStatus.FULL_FREE || info.status == FreeDayStatus.HOLIDAY_OFF
        FreeDayQualify.NO_MORNING_CLASS -> info.status == FreeDayStatus.FULL_FREE || info.status == FreeDayStatus.HOLIDAY_OFF || info.status == FreeDayStatus.NO_MORNING
    }

    /**
     * 在 [from, from + daysAhead] 范围内找连休窗口：
     * 连续满足 qualifies 的日期组成窗口；长度 >= minDays(默认3) 才输出；
     * 若相邻窗口间隔 1 天且 gap 日也是「部分空闲（有课但仅一节/半天）」？不做模糊推断，保证准确：
     * 仅把连续符合口径的日期相连，明确标明「法定/校历假期」「周末」「调休」「课表错峰」来源。
     */
    fun findBreaks(
        from: LocalDate,
        daysAhead: Int,
        courses: List<Course>,
        settings: AppSettings,
        semesterWeek: Int,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = true,
        mode: FreeDayQualify = FreeDayQualify.ALL_DAY_FREE,
        minDays: Int = 3,
        maxResults: Int = 8,
    ): List<BreakWindow> {
        if (daysAhead < 1 || maxResults <= 0) return emptyList()
        val total = daysAhead.coerceAtMost(366)
        val infos = (0..total).map { offset ->
            describeDay(from.plusDays(offset.toLong()), courses, settings, semesterWeek, holidayRules, weekOverrides, skipOfficialBreaks)
        }
        val out = mutableListOf<BreakWindow>()
        var startIdx: Int? = null
        fun flush(endExclusive: Int) {
            val s = startIdx ?: return
            val e = endExclusive - 1
            val length = e - s + 1
            if (length >= minDays && out.size < maxResults) {
                val slice = infos.subList(s, endExclusive)
                val hasBreak = slice.any { it.isSchoolBreak }
                val hasAdjusted = slice.any { it.adjusted }
                val hasWeekend = slice.any { it.dayOfWeek >= 6 }
                val naturallyFree = slice.all { it.classes.isEmpty() }
                val reason = when {
                    hasBreak && hasWeekend -> "法定/校历假期 + 周末"
                    hasBreak -> "法定/校历假期"
                    hasAdjusted && hasWeekend -> "调休拼接 + 周末"
                    hasAdjusted -> "调休规则"
                    hasWeekend && naturallyFree -> "周末自然连休"
                    hasWeekend -> "周末 + 课表错峰"
                    else -> "课表错峰连休"
                }
                val title = when {
                    mode == FreeDayQualify.NO_MORNING_CLASS -> "无早八 ${length} 天"
                    hasBreak -> "假期 ${length} 天"
                    else -> "连休 ${length} 天"
                }
                out += BreakWindow(
                    start = slice.first().date,
                    end = slice.last().date,
                    days = length,
                    title = title,
                    reason = reason,
                    freeDates = slice.map { it.date },
                )
            }
            startIdx = null
        }
        for (idx in infos.indices) {
            if (qualifies(infos[idx], mode)) {
                if (startIdx == null) startIdx = idx
            } else {
                flush(idx)
            }
        }
        flush(infos.size)
        return out
    }

    /** 纯函数：判断某个 LocalDateTime 是否在免打扰时段内（支持跨午夜，如 23:00–07:00）。 */
    fun inQuietHours(minuteOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val s = startHour.coerceIn(0, 23) * 60
        val e = endHour.coerceIn(0, 23) * 60
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        return when {
            s == e -> s != 0 // 相同且非 0 时按整段免打扰？保持与 NotificationCenter 一致——实际以 NotificationCenter 为准
            s < e -> m in s until e
            else -> m >= s || m < e
        }
    }

    /** 给连休生成日历 ICS 文本（可选复制/保存），纯函数可测。 */
    fun toIcs(windows: List<BreakWindow>, calendarName: String = "江农helper 连休规划"): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//JXAU Helper//FreeTimePlanner//CN\r\nCALSCALE:GREGORIAN\r\n")
        sb.append("X-WR-CALNAME:").append(calendarName).append("\r\n")
        windows.forEachIndexed { idx, w ->
            val endExclusive = w.end.plusDays(1)
            val stamp = LocalDateTime.now().let { String.format("%04d%02d%02dT%02d%02d%02d", it.year, it.monthValue, it.dayOfMonth, it.hour, it.minute, it.second) }
            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:jxau-freetime-").append(w.start).append("-").append(idx).append("@jxau-helper\r\n")
            sb.append("DTSTAMP:").append(stamp).append("\r\n")
            sb.append("DTSTART;VALUE=DATE:").append(String.format("%04d%02d%02d", w.start.year, w.start.monthValue, w.start.dayOfMonth)).append("\r\n")
            sb.append("DTEND;VALUE=DATE:").append(String.format("%04d%02d%02d", endExclusive.year, endExclusive.monthValue, endExclusive.dayOfMonth)).append("\r\n")
            sb.append("SUMMARY:").append(w.title).append("（").append(w.reason).append("）\r\n")
            sb.append("END:VEVENT\r\n")
        }
        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    fun monthGridDates(year: Int, month: Int): List<LocalDate?> {
        val first = LocalDate.of(year, month, 1)
        val len = first.lengthOfMonth()
        val lead = first.dayOfWeek.value - 1 // 周一为首列
        val cells = MutableList<LocalDate?>(42) { null }
        for (d in 1..len) cells[lead + d - 1] = LocalDate.of(year, month, d)
        return cells
    }

    fun todayShanghai(): LocalDate = LocalDate.now(ZoneId.of("Asia/Shanghai"))

    fun daysBetween(a: LocalDate, b: LocalDate): Long = ChronoUnit.DAYS.between(a, b)
}
