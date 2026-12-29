package com.qingmiao.jxau.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 精确课前闹钟调度：把未来 7 天内的课表转换成 AlarmManager 精确闹钟（setExactAndAllowWhileIdle），
 * 解决原先依赖 6 小时后台同步轮询“课前 10 分钟提醒”大量漏响的问题。
 * 对 Android 12+ 未授予精确闹钟权限的设备自动降级为 setAndAllowWhileIdle（不崩溃）。
 */
object ClassAlarmPlanner {
    private val SHANGHAI: ZoneId = ZoneId.of("Asia/Shanghai")

    data class PlannedAlarm(
        val key: String,
        val triggerAtMs: Long,
        val courseName: String,
        val room: String,
        val dayLabel: String,
        val dateText: String,
        val startPeriod: Int,
        val leadMinutes: Int,
        val startTimeText: String,
    )

    /** 纯函数：计算从现在起 [horizonDays] 天内需要触发的课前闹钟，避免同一课程同一时段重复。 */
    fun plan(
        settings: AppSettings,
        courses: List<Course>,
        nowMs: Long,
        horizonDays: Long = 7,
        leadMinutesOverride: Int? = null,
        holidayRules: Map<String, Int> = emptyMap(),
        weekOverrides: Map<String, Int> = emptyMap(),
        skipOfficialBreaks: Boolean = false,
    ): List<PlannedAlarm> {
        val nowDateTime = Instant.ofEpochMilli(nowMs).atZone(SHANGHAI)
        val today = nowDateTime.toLocalDate()
        val lead = (leadMinutesOverride ?: settings.classBeforeMinutes).coerceIn(0, 120)
        val totalWeeks = settings.totalWeeks.coerceIn(1, 30)
        val result = mutableListOf<PlannedAlarm>()
        val seen = mutableSetOf<String>()

        for (offset in 0L..horizonDays) {
            val date = today.plusDays(offset)
            val day = HolidayAdjust.effectiveDayOfWeek(date, holidayRules, skipOfficialBreaks)
            if (day == HolidayAdjust.OFF) continue
            val week = HolidayAdjust.effectiveWeek(settings, 1, date, weekOverrides)
            if (week !in 1..totalWeeks) continue
            val dayCourses = courses.filter { it.day == day && it.start in 1..20 && it.activeIn(week) }
            for (c in dayCourses) {
                val startText = settings.periodTimes.getOrNull(c.start - 1)?.start ?: continue
                val mins = DateUtils.parseMinutes(startText) ?: continue
                val startDt = LocalDateTime.of(date, java.time.LocalTime.of(mins / 60, mins % 60))
                val triggerDt = startDt.minusMinutes(lead.toLong())
                val triggerMs = triggerDt.atZone(SHANGHAI).toInstant().toEpochMilli()
                if (triggerMs <= nowMs + 30_000L) continue
                val key = "class_alarm:${date}:${c.id}:${c.start}"
                if (!seen.add(key)) continue
                result += PlannedAlarm(
                    key = key,
                    triggerAtMs = triggerMs,
                    courseName = c.name,
                    room = c.room,
                    dayLabel = (if (day != date.dayOfWeek.value) "调休·周" else "周") + "一二三四五六日".getOrElse(day - 1) { '一' },
                    dateText = date.format(DateTimeFormatter.ofPattern("MM-dd")),
                    startPeriod = c.start,
                    leadMinutes = lead,
                    startTimeText = startText,
                )
            }
        }
        return result.sortedBy { it.triggerAtMs }
    }
}

class ClassAlarmScheduler(private val context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager: AlarmManager? get() = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun isEnabled(): Boolean = prefs.getBoolean("enabled", true)
    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enabled", enabled).apply()
        rescheduleFromLocalState()
    }

    fun lastScheduledCount(): Int = prefs.getInt("last_count", 0)

    fun rescheduleFromLocalState() {
        val enabled = isEnabled() && prefs.getBoolean("synced_once", false)
        val rawCourses = prefs.getString("courses_json", "null")
        val settingsJson = prefs.getString("settings_json", null)
        if (!enabled || rawCourses == null || settingsJson == null) {
            cancelAllTracked()
            prefs.edit().putInt("last_count", 0).apply()
            return
        }
        val courses = runCatching {
            val arr = org.json.JSONArray(rawCourses)
            (0 until arr.length()).map { Course.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        val settings = runCatching { AppSettings.fromJson(org.json.JSONObject(settingsJson)) }.getOrNull() ?: AppSettings()
        if ("class" !in settings.alertKinds || settings.classBeforeMinutes <= 0) {
            cancelAllTracked()
            prefs.edit().putInt("last_count", 0).apply()
            return
        }
        val hs = HolidayAdjustStore(app)
        val rules = if (hs.enabled) hs.rules() else emptyMap()
        schedule(plans = ClassAlarmPlanner.plan(settings, courses, System.currentTimeMillis(), holidayRules = rules, weekOverrides = hs.weekOverrides(), skipOfficialBreaks = hs.enabled && hs.skipOfficialBreaks))
    }

    fun syncFromState(state: PersistedState) {
        val arr = org.json.JSONArray()
        state.courses.forEach { arr.put(it.toJson()) }
        prefs.edit()
            .putBoolean("synced_once", true)
            .putString("courses_json", arr.toString())
            .putString("settings_json", state.settings.toJson().toString())
            .apply()
        if (isEnabled() && "class" in state.settings.alertKinds && state.settings.classBeforeMinutes > 0) {
            val hs = HolidayAdjustStore(app)
            val rules = if (hs.enabled) hs.rules() else emptyMap()
            val plans = ClassAlarmPlanner.plan(state.settings, state.courses, System.currentTimeMillis(), holidayRules = rules, weekOverrides = hs.weekOverrides(), skipOfficialBreaks = hs.enabled && hs.skipOfficialBreaks)
            schedule(plans)
        } else {
            cancelAllTracked()
            prefs.edit().putInt("last_count", 0).apply()
        }
    }

    fun schedule(plans: List<ClassAlarmPlanner.PlannedAlarm>) {
        val am = alarmManager ?: return
        val oldKeys = prefs.getStringSet("scheduled_keys", emptySet()).orEmpty()
        val newKeys = plans.map { it.key }.toSet()
        // 取消已经不再匹配的旧闹钟
        for (key in oldKeys - newKeys) {
            am.cancel(buildPendingIntent(key, "", "", "", 0, 0, false))
        }
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        for (p in plans) {
            val pi = buildPendingIntent(p.key, p.courseName, p.room, p.startTimeText, p.startPeriod, p.leadMinutes, true)
            try {
                if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.triggerAtMs, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.triggerAtMs, pi)
            } catch (_: SecurityException) {
                runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.triggerAtMs, pi) }
            }
        }
        prefs.edit()
            .putStringSet("scheduled_keys", newKeys)
            .putInt("last_count", plans.size)
            .putLong("last_scheduled_at", System.currentTimeMillis())
            .apply()
    }

    fun cancelAllTracked() {
        val am = alarmManager ?: return
        for (key in prefs.getStringSet("scheduled_keys", emptySet()).orEmpty()) {
            am.cancel(buildPendingIntent(key, "", "", "", 0, 0, false))
        }
        prefs.edit().putStringSet("scheduled_keys", emptySet()).apply()
    }

    fun canScheduleExact(): Boolean {
        val am = alarmManager ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    private fun buildPendingIntent(
        key: String,
        courseName: String,
        room: String,
        startTime: String,
        startPeriod: Int,
        leadMinutes: Int,
        create: Boolean,
    ): PendingIntent {
        val intent = Intent(app, ClassAlarmReceiver::class.java).apply {
            action = ACTION_CLASS_ALARM
            putExtra(EXTRA_KEY, key)
            putExtra(EXTRA_COURSE, courseName)
            putExtra(EXTRA_ROOM, room)
            putExtra(EXTRA_START_TIME, startTime)
            putExtra(EXTRA_PERIOD, startPeriod)
            putExtra(EXTRA_LEAD, leadMinutes)
        }
        val flags = if (create) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(app, key.hashCode(), intent, flags)
    }

    companion object {
        const val PREFS_NAME = "jxau_class_alarms"
        const val ACTION_CLASS_ALARM = "com.qingmiao.jxau.ACTION_CLASS_ALARM"
        const val EXTRA_KEY = "key"
        const val EXTRA_COURSE = "course"
        const val EXTRA_ROOM = "room"
        const val EXTRA_START_TIME = "start_time"
        const val EXTRA_PERIOD = "period"
        const val EXTRA_LEAD = "lead"

        fun syncFromLocalSnapshot(context: Context) {
            val s = runCatching { LocalStore(context).load() }.getOrNull()
            if (s != null) ClassAlarmScheduler(context).syncFromState(s)
        }
    }
}

class ClassAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ClassAlarmScheduler.ACTION_CLASS_ALARM -> {
                val key = intent.getStringExtra(ClassAlarmScheduler.EXTRA_KEY) ?: "class_alarm:${System.currentTimeMillis()}"
                val course = intent.getStringExtra(ClassAlarmScheduler.EXTRA_COURSE).orEmpty().ifBlank { "课程" }
                val room = intent.getStringExtra(ClassAlarmScheduler.EXTRA_ROOM).orEmpty()
                val startTime = intent.getStringExtra(ClassAlarmScheduler.EXTRA_START_TIME).orEmpty()
                val period = intent.getIntExtra(ClassAlarmScheduler.EXTRA_PERIOD, 1)
                val lead = intent.getIntExtra(ClassAlarmScheduler.EXTRA_LEAD, 10)
                val now = System.currentTimeMillis()
                val prefs = context.getSharedPreferences(ClassAlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE)
                val lastShown = prefs.getLong("seen_${key.hashCode()}_t", 0L)
                if (now - lastShown < 60_000L) return
                prefs.edit().putLong("seen_${key.hashCode()}_t", now).apply()

                val settings = runCatching { LocalStore(context).load()?.settings }.getOrNull() ?: AppSettings()
                if ("class" !in settings.alertKinds || !ClassAlarmScheduler(context).isEnabled()) return
                val alert = CampusAlert(
                    id = key,
                    kind = "class",
                    title = if (lead > 0) "${lead} 分钟后上课" else "现在上课",
                    body = buildString {
                        append(course)
                        if (room.isNotBlank()) append(" · ").append(room)
                        if (startTime.isNotBlank()) append(" · ").append(startTime).append(" 开始")
                    },
                    route = "timetable",
                    priority = 5,
                )
                NotificationCenter(context).postAlerts(listOf(alert), now, settings, force = true)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                ClassAlarmScheduler(context).rescheduleFromLocalState()
                scheduleJwcSubscription(context)
                scheduleSportsSubscription(context)
                runCatching { ExamCalendarStore.schedule(context) }
                runCatching { CampusNoticeWorker.schedule(context) }
                NowPlayingNotifier.scheduleNextIfEnabled(context)
                BackgroundScheduler.scheduleAll(context)
            }
        }
    }
}
