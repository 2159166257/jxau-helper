package com.qingmiao.jxau.data

import android.content.ContentProviderOperation
import android.content.Context
import android.provider.CalendarContract
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * 直接把课表写入系统日历（CalendarContract），比 .ics 导入更稳：
 * 先删除本应用此前写入的同名日历账户事件再批量写入，避免重复。
 * 纯时间换算逻辑独立出来便于单测。
 */
object CalendarSync {
    const val CALENDAR_ACCOUNT = "jiangnong-helper.local"
    const val CALENDAR_NAME = "江农helper课表"
    private val TZ: ZoneId = ZoneId.of("Asia/Shanghai")

    data class EventDraft(val uid: String, val title: String, val location: String, val description: String, val startMs: Long, val endMs: Long)

    fun drafts(state: PersistedState, today: LocalDate = LocalDate.now()): List<EventDraft> {
        val settings = state.settings
        val start = DateUtils.parseDate(settings.semesterStartDate)
            ?: LocalDate.parse(DateUtils.startDateForCurrentWeek(state.semester.currentWeek, today))
        val startMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val zone = TZ.rules.getOffset(java.time.Instant.now()).let { java.time.ZoneOffset.ofTotalSeconds(it.totalSeconds) }
        val out = mutableListOf<EventDraft>()
        state.courses.forEach { course ->
            val startTime = settings.periodTimes.getOrNull(course.start - 1)?.start ?: return@forEach
            val endTime = settings.periodTimes.getOrNull(course.end - 1)?.end ?: return@forEach
            val startMin = DateUtils.parseMinutes(startTime) ?: return@forEach
            val endMin = DateUtils.parseMinutes(endTime) ?: return@forEach
            course.weeks.distinct().sorted().filter { it in 1..30 }.forEach { week ->
                val date = startMonday.plusWeeks((week - 1).toLong()).plusDays((course.day - 1).toLong())
                val begin = date.atStartOfDay().plusMinutes(startMin.toLong()).toInstant(zone).toEpochMilli()
                val finish = date.atStartOfDay().plusMinutes(endMin.toLong()).toInstant(zone).toEpochMilli()
                val desc = buildString {
                    if (course.teacher.isNotBlank()) append("教师：").append(course.teacher)
                    append(" · 第").append(week).append("周")
                    if (course.note.isNotBlank()) append(" · ").append(course.note)
                }.trim(' ', '·')
                out += EventDraft(
                    uid = "${course.id}-w$week",
                    title = course.name,
                    location = course.room,
                    description = desc,
                    startMs = begin,
                    endMs = finish,
                )
            }
        }
        return out
    }

    /** 返回成功写入的事件数；无权限或找不到可写日历时抛 IllegalStateException。 */
    @android.annotation.SuppressLint("MissingPermission")
    fun writeToSystemCalendar(context: Context, state: PersistedState): Int {
        val resolver = context.contentResolver
        // 优先选择用户已启用的本地/谷歌/系统日历；没有则尝试可写日历 id=1..N 中的第一个
        val calCursor = resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.VISIBLE),
            "${CalendarContract.Calendars.SYNC_EVENTS} = 1 OR ${CalendarContract.Calendars.VISIBLE} = 1",
            null,
            null,
        )
        var calendarId: Long? = null
        calCursor?.use { c ->
            while (c.moveToNext()) {
                calendarId = c.getLong(0)
                break
            }
        }
        if (calendarId == null) throw IllegalStateException("未找到可用的系统日历账户，请确认手机已添加日历账户")
        val calId = calendarId!!

        // 清理本应用标题前缀由本应用写入、或写入目标日历且 UID 带 -w 后缀的已有事件
        val prev = resolver.query(
            CalendarContract.Events.CONTENT_URI,
            arrayOf(CalendarContract.Events._ID),
            "${CalendarContract.Events.CALENDAR_ID} = ? AND ${"uid"} LIKE ?",
            arrayOf(calId.toString(), "%@qingmiao.jxau"),
            null,
        )
        val oldIds = mutableListOf<Long>()
        prev?.use { c -> while (c.moveToNext()) oldIds += c.getLong(0) }
        if (oldIds.isNotEmpty()) {
            val batch = oldIds.chunked(100).map { chunk ->
                val where = "${CalendarContract.Events._ID} IN (${chunk.joinToString(",") { "?" }})"
                ContentProviderOperation.newDelete(CalendarContract.Events.CONTENT_URI)
                    .withSelection(where, chunk.map { it.toString() }.toTypedArray())
                    .build()
            }
            runCatching { resolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(batch)) }
        }

        val drafts = drafts(state)
        var inserted = 0
        val tzName = "Asia/Shanghai"
        drafts.chunked(50).forEach { chunk ->
            fun opsFor(withUid: Boolean) = chunk.map { d ->
                ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                    .withValue(CalendarContract.Events.CALENDAR_ID, calId)
                    .apply { if (withUid) withValue("uid", "${d.uid}@qingmiao.jxau") }
                    .withValue(CalendarContract.Events.TITLE, d.title)
                    .withValue(CalendarContract.Events.EVENT_LOCATION, d.location)
                    .withValue(CalendarContract.Events.DESCRIPTION, "${d.description} · 江农helper")
                    .withValue(CalendarContract.Events.DTSTART, d.startMs)
                    .withValue(CalendarContract.Events.DTEND, d.endMs)
                    .withValue(CalendarContract.Events.EVENT_TIMEZONE, tzName)
                    .build()
            }
            try {
                resolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(opsFor(true)))
                inserted += chunk.size
            } catch (_: Exception) {
                // 部分国产日历不提供 uid 列写入，降级去掉 uid 再写
                runCatching {
                    resolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(opsFor(false)))
                    inserted += chunk.size
                }
            }
        }
        if (drafts.isNotEmpty() && inserted == 0) throw IllegalStateException("系统日历拒绝写入，请检查日历账户权限")
        return inserted
    }

}
