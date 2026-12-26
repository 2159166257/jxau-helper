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

    /** 全角/中文标点统一为半角，避免 9：00-11：00 解析不到时间而误当作午夜 00:00。 */
    fun normalizeClockText(raw: String): String = raw
        .replace('：', ':')
        .replace('－', '-')
        .replace('—', '-')
        .replace('–', '-')
        .replace('～', '-')
        .replace('~', '-')
        .trim()

    private fun extractDateFrom(text: String): LocalDate? {
        val m = Regex("(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})").find(text) ?: return null
        return runCatching {
            LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }.getOrNull()
    }

    private fun extractTimeAfter(text: String): LocalTime? {
        val t = Regex("(\\d{1,2}):(\\d{2})").find(normalizeClockText(text)) ?: return null
        val h = t.groupValues[1].toIntOrNull() ?: return null
        val m = t.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, m) }.getOrNull()
    }

    fun examDateTime(exam: ExamRecord): LocalDateTime? = examStartDateTime(exam)

    /** 考试开始时间；未排到时间的考试返回 null（不再伪造 00:00 之外的时间）。 */
    fun examStartDateTime(exam: ExamRecord): LocalDateTime? {
        val s = exam.time.trim()
        val date = extractDateFrom(s) ?: extractDateFrom(exam.dateHint) ?: return null
        val m = Regex("\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?").find(s)
        val tail = if (m != null) s.substring(m.range.last + 1) else ""
        val time = extractTimeAfter(tail) ?: return null
        return LocalDateTime.of(date, time)
    }

    /** 考试结束时间：优先取时间段（09:00-11:00）右端点，否则默认按 120 分钟估算。 */
    fun examEndDateTime(exam: ExamRecord): LocalDateTime? {
        val start = examStartDateTime(exam) ?: return null
        val s = normalizeClockText(exam.time)
        val m = Regex("(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})").find(s)
        if (m != null) {
            val end = runCatching {
                LocalTime.of(m.groupValues[3].toInt(), m.groupValues[4].toInt())
            }.getOrNull()
            if (end != null) {
                var endDt = LocalDateTime.of(start.toLocalDate(), end)
                if (!endDt.isAfter(start)) endDt = endDt.plusDays(1)
                return endDt
            }
        }
        return start.plusMinutes(120)
    }

    fun examTimeRange(exam: ExamRecord): String? {
        val s = normalizeClockText(exam.time)
        val m = Regex("(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})").find(s) ?: return null
        return "${m.groupValues[1].padStart(2, '0')}:${m.groupValues[2]} - ${m.groupValues[3].padStart(2, '0')}:${m.groupValues[4]}"
    }

    fun sortExams(exams: List<ExamRecord>): List<ExamRecord> =
        exams.sortedWith(
            compareBy<ExamRecord> { examStartDateTime(it) == null }
                .thenBy { examStartDateTime(it) ?: LocalDateTime.MAX },
        )
}
