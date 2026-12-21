package com.qingmiao.jxau.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object DateUtils {
    private val weekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    private val weekdaysFull = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")

    fun todayMonday(today: LocalDate = LocalDate.now()): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun startDateForCurrentWeek(targetWeek: Int, today: LocalDate = LocalDate.now()): String =
        todayMonday(today).minusWeeks((targetWeek.coerceIn(1, 30) - 1).toLong()).toString()

    fun parseDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    fun currentWeek(settings: AppSettings, fallback: Int = 1, today: LocalDate = LocalDate.now()): Int {
        val start = parseDate(settings.semesterStartDate) ?: return fallback.coerceIn(1, settings.totalWeeks.coerceAtLeast(1))
        val startMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val days = ChronoUnit.DAYS.between(startMonday, todayMonday(today))
        val computed = Math.floorDiv(days.toInt(), 7) + 1
        return computed.coerceIn(1, settings.totalWeeks.coerceAtLeast(1))
    }

    fun dateFor(settings: AppSettings, week: Int, dayIndexZeroBased: Int, today: LocalDate = LocalDate.now()): LocalDate? {
        val start = parseDate(settings.semesterStartDate) ?: return null
        return start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks((week - 1).toLong())
            .plusDays(dayIndexZeroBased.toLong())
    }

    fun weekdayShort(day: Int): String = weekdays[(day - 1).coerceIn(0, 6)]

    fun weekdayFull(day: Int): String = weekdaysFull[(day - 1).coerceIn(0, 6)]

    fun formatDateCN(date: LocalDate = LocalDate.now()): String =
        "${date.monthValue}月${date.dayOfMonth}日 ${weekdaysFull[date.dayOfWeek.value - 1]}"

    fun greeting(hour: Int = LocalTime.now().hour): String = when (hour) {
        in 5..8 -> "早上好"
        in 9..11 -> "上午好"
        in 12..13 -> "中午好"
        in 14..17 -> "下午好"
        in 18..22 -> "晚上好"
        else -> "夜深了"
    }

    fun parseMinutes(hhmm: String): Int? {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(hhmm.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    fun isValidTime(hhmm: String): Boolean = parseMinutes(hhmm) != null

    fun formatDuration(totalMinutes: Int): String {
        val m = totalMinutes.coerceAtLeast(0)
        return when {
            m >= 60 -> {
                val h = m / 60
                val rest = m % 60
                if (rest == 0) "${h}小时" else "${h}小时${rest}分钟"
            }
            else -> "${m}分钟"
        }
    }

    fun formatTimestamp(timestamp: Long): String {
        if (timestamp <= 0L) return "尚未同步"
        val dt = java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    }

    fun formatTimestampFull(timestamp: Long): String {
        if (timestamp <= 0L) return "尚未同步"
        val dt = java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }

    fun semesterLabel(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return "当前学期"
        Regex("^(\\d{4})(\\d)$").matchEntire(t)?.let { m ->
            val y = m.groupValues[1].toInt()
            return "$y-${y + 1}学年 第${m.groupValues[2]}学期"
        }
        Regex("^(\\d{4}-\\d{4})-(\\d)$").matchEntire(t)?.let { m ->
            return "${m.groupValues[1]}学年 第${m.groupValues[2]}学期"
        }
        return t
    }

    fun examDateTime(exam: ExamRecord): LocalDateTime? {
        val s = exam.time.trim()
        if (s.isEmpty()) return null
        val d = Regex("(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})").find(s) ?: return null
        val date = runCatching {
            LocalDate.of(d.groupValues[1].toInt(), d.groupValues[2].toInt(), d.groupValues[3].toInt())
        }.getOrNull() ?: return null
        val t = Regex("(\\d{1,2}):(\\d{2})").find(s.substring(d.range.last + 1))
        val time = if (t != null) {
            runCatching { LocalTime.of(t.groupValues[1].toInt(), t.groupValues[2].toInt()) }.getOrDefault(LocalTime.MIDNIGHT)
        } else LocalTime.MIDNIGHT
        return LocalDateTime.of(date, time)
    }

    fun sortExams(exams: List<ExamRecord>): List<ExamRecord> =
        exams.sortedWith(compareBy<ExamRecord> { examDateTime(it) == null }.thenBy { examDateTime(it) ?: LocalDateTime.MAX })
}
