package com.qingmiao.jxau.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * v2.34.0 按「具体日期 + 时段」查询空教室的纯逻辑解析（不依赖 Android，可直接 JVM 单测）。
 * 把用户选定的年月日通过校历周次（DateUtils.currentWeek）与调休规则（HolidayAdjust）换算为
 * 教务「按教室查课表」实际使用的星期列（1..7）与周次集合。
 */
data class ClassroomDatePlan(
    val date: LocalDate,
    /** 自然星期 1..7 */
    val naturalDay: Int,
    /** 校历生效星期（0 表示放假） */
    val effectiveDay: Int,
    /** 最终用于查教务课表的星期 1..7 */
    val queryDay: Int,
    /** 目标校历周次 */
    val week: Int,
    /** 是否处于校历寒暑假或手动标记的放假日 */
    val offHoliday: Boolean,
    /** 是否因调休规则与当日自然星期不同 */
    val adjusted: Boolean,
    /** 是否开启自动调休换算 */
    val autoAdjustEnabled: Boolean,
    /** 目标周次是否超出校历总周数（如寒暑假） */
    val outOfTerm: Boolean,
    val dateLabel: String,
    val summary: String,
    val hint: String,
) {
    /** 紧凑标签：例如「1月5日 周二·调休按周五」 */
    val shortBadge: String
        get() {
            val base = "${date.monthValue}/${date.dayOfMonth} " + HolidayAdjust.shortDayLabel(naturalDay)
            return when {
                adjusted && queryDay != naturalDay -> "$base→按${HolidayAdjust.shortDayLabel(queryDay)}"
                offHoliday -> "$base·放假"
                else -> base
            }
        }
}

object ClassroomDateQuery {

    private val isoFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val cnFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

    const val DEFAULT_MINUTES_START = 8 * 60

    fun parseIsoDate(iso: String?): LocalDate? = iso?.trim()?.takeIf { it.isNotBlank() }?.let { s ->
        runCatching { LocalDate.parse(s, isoFmt) }.getOrNull()
    }

    /** 把节次区间格式化为友好标签（含具体上课-下课时间）。 */
    fun periodRangeText(start: Int, end: Int, periodTimes: List<PeriodTime>): String {
        val s = start.coerceIn(1, 12)
        val e = end.coerceIn(s, 12)
        val times = periodTimes.takeIf { it.size >= 12 } ?: DEFAULT_PERIOD_TIMES
        val t1 = times.getOrNull(s - 1)?.start.orEmpty()
        val t2 = times.getOrNull(e - 1)?.end.orEmpty()
        val base = if (s == e) "第${s}节" else "第${s}-${e}节"
        return if (t1.isNotBlank() && t2.isNotBlank()) "$base（$t1–$t2）" else base
    }

    /**
     * 把具体时刻区间（如 "13:30"–"15:40"）映射为覆盖该时刻段的节次区间。
     * 判定：某节次与该时刻段有交集（period.start < endClock && period.end > startClock）。
     * 完全落在午休/晚自习之外或区间非法时返回 null。
     */
    fun periodsForClockRange(startClock: String, endClock: String, periodTimes: List<PeriodTime>): Pair<Int, Int>? {
        val sMin = DateUtils.parseMinutes(startClock) ?: return null
        val eMin = DateUtils.parseMinutes(endClock) ?: return null
        if (eMin <= sMin) return null
        val times = periodTimes.takeIf { it.size >= 12 } ?: DEFAULT_PERIOD_TIMES
        val hit = (0 until minOf(12, times.size)).filter { i ->
            val ps = DateUtils.parseMinutes(times[i].start)
            val pe = DateUtils.parseMinutes(times[i].end)
            ps != null && pe != null && ps < eMin && pe > sMin
        }
        if (hit.isEmpty()) return null
        return (hit.first() + 1) to (hit.last() + 1)
    }

    fun plan(
        date: LocalDate,
        startPeriod: Int,
        endPeriod: Int,
        settings: AppSettings,
        fallbackWeek: Int,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
        autoAdjust: Boolean = true,
    ): ClassroomDatePlan {
        val naturalDay = date.dayOfWeek.value
        val effDay = HolidayAdjust.effectiveDayOfWeek(date, holidayRules, skipOfficialBreaks)
        val offHoliday = effDay == HolidayAdjust.OFF || HolidayAdjust.isOfficialSchoolBreak(date)
        val queryDay = when {
            !autoAdjust -> naturalDay
            effDay in 1..7 -> effDay
            else -> naturalDay // 放假日本身无教务「星期0」列，按自然星期预查并明确提示
        }
        val week = HolidayAdjust.effectiveWeek(settings, fallbackWeek, date, weekOverrides)
        val totalWeeks = settings.totalWeeks.coerceIn(1, ClassroomLogic.MAX_WEEKS)
        val outOfTerm = week !in 1..totalWeeks
        val adjusted = autoAdjust && queryDay != naturalDay

        val naturalName = HolidayAdjust.shortDayLabel(naturalDay)
        val dateLabel = "${date.format(cnFmt)} · $naturalName"
        val summary = buildString {
            append(dateLabel)
            append(" · 第 $week 周")
            if (adjusted) append("（按${HolidayAdjust.shortDayLabel(queryDay)}课表）")
        }
        val hint = when {
            outOfTerm -> "所选日期在校历第 ${totalWeeks} 周之外（可能为寒暑假/开学前），教务课表按第 ${week.coerceIn(1, totalWeeks)} 周参考查询，实际以现场为准。"
            effDay == HolidayAdjust.OFF -> "当日校历为放假/停课：放假当天教室通常可用；教务课表没有「放假」列，此处按${naturalName}第 $week 周课表预查占用供参考。"
            adjusted -> "已自动识别调休：${date.monthValue}月${date.dayOfMonth}日($naturalName)当天按${HolidayAdjust.shortDayLabel(queryDay)}的课表排课，已按「周${"一二三四五六日"[queryDay - 1]} · 第 $week 周」计算。"
            offHoliday && autoAdjust -> "当日在寒暑假/校历假期范围内，按自然周次与${naturalName}课表预查供参考。"
            else -> "按校历自动换算为「${HolidayAdjust.shortDayLabel(queryDay)} · 第 $week 周」，查询该日期对应时段无课的教室。"
        }
        return ClassroomDatePlan(
            date = date,
            naturalDay = naturalDay,
            effectiveDay = effDay,
            queryDay = queryDay,
            week = week,
            offHoliday = offHoliday,
            adjusted = adjusted,
            autoAdjustEnabled = autoAdjust,
            outOfTerm = outOfTerm,
            dateLabel = dateLabel,
            summary = summary,
            hint = hint,
        )
    }
}
