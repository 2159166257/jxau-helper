package com.qingmiao.jxau.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * 把课表导出为标准 RFC 5545 .ics 日历（每节课每个上课周一条 VEVENT，含课前 15 分钟提醒）。
 * 纯 Kotlin 实现，便于单元测试；时间为 Asia/Shanghai，学期开学日期取自设置（由周次校准维护）。
 */
object IcsExport {
    private val TZ = ZoneId.of("Asia/Shanghai")
    private val DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    const val FILE_NAME = "jiangnong-helper-timetable.ics"

    fun build(state: PersistedState, today: LocalDate = LocalDate.now(), generatedAt: Instant = Instant.now()): String {
        val settings = state.settings
        val start = DateUtils.parseDate(settings.semesterStartDate)
            ?: LocalDate.parse(DateUtils.startDateForCurrentWeek(state.semester.currentWeek, today))
        val startMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val out = StringBuilder()
        fun line(s: String) { out.append(fold(s)).append("\r\n") }
        line("BEGIN:VCALENDAR")
        line("VERSION:2.0")
        line("PRODID:-//JiangnongHelper//Timetable//ZH")
        line("CALSCALE:GREGORIAN")
        line("METHOD:PUBLISH")
        line("X-WR-CALNAME:${escape("江农helper 课表")}")
        line("X-WR-TIMEZONE:Asia/Shanghai")
        val stamp = STAMP.format(generatedAt)
        state.courses.forEach { course ->
            val startTime = settings.periodTimes.getOrNull(course.start - 1)?.start ?: return@forEach
            val endTime = settings.periodTimes.getOrNull(course.end - 1)?.end ?: return@forEach
            val startClock = DateUtils.parseMinutes(startTime) ?: return@forEach
            val endClock = DateUtils.parseMinutes(endTime) ?: return@forEach
            course.weeks.distinct().sorted().filter { it in 1..30 }.forEach { week ->
                val date = startMonday.plusWeeks((week - 1).toLong()).plusDays((course.day - 1).toLong())
                val begin = date.atStartOfDay().plusMinutes(startClock.toLong())
                val finish = date.atStartOfDay().plusMinutes(endClock.toLong())
                line("BEGIN:VEVENT")
                line("UID:${course.id}-w$week@qingmiao.jxau")
                line("DTSTAMP:$stamp")
                line("DTSTART;TZID=Asia/Shanghai:${DATE_TIME.format(begin)}")
                line("DTEND;TZID=Asia/Shanghai:${DATE_TIME.format(finish)}")
                line("SUMMARY:${escape(course.name)}")
                if (course.room.isNotBlank()) line("LOCATION:${escape(course.room)}")
                val desc = buildString {
                    if (course.teacher.isNotBlank()) append("教师：").append(course.teacher)
                    append(" · 第").append(week).append("周")
                    if (course.note.isNotBlank()) append(" · ").append(course.note)
                }.trim(' ', '·')
                line("DESCRIPTION:${escape(desc)}")
                line("STATUS:CONFIRMED")
                line("BEGIN:VALARM")
                line("ACTION:DISPLAY")
                line("DESCRIPTION:${escape("上课提醒：${course.name}")}")
                line("TRIGGER:-PT15M")
                line("END:VALARM")
                line("END:VEVENT")
            }
        }
        line("END:VCALENDAR")
        return out.toString()
    }

    /** RFC 5545 文本转义：反斜杠、分号、逗号、换行。 */
    fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "\\n")

    /** 按 UTF-8 字节折叠长行（每行不超过 75 字节，续行以空格开头），不拆断多字节字符。 */
    fun fold(line: String): String {
        val bytes = line.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 75) return line
        val out = StringBuilder()
        var count = 0
        var first = true
        line.codePoints().forEach { cp ->
            val s = String(Character.toChars(cp))
            val size = s.toByteArray(Charsets.UTF_8).size
            val limit = if (first) 75 else 74
            if (count + size > limit) {
                out.append("\r\n ")
                count = 0
                first = false
            }
            out.append(s)
            count += size
        }
        return out.toString()
    }

    fun writeTo(context: Context, state: PersistedState): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, FILE_NAME)
        file.writeText(build(state), Charsets.UTF_8)
        return file
    }

    fun share(context: Context, state: PersistedState) {
        val file = writeTo(context, state)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "江农helper 课表")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "导出课表到日历").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
