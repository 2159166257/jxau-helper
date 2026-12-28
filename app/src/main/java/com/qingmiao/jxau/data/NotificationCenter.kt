package com.qingmiao.jxau.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qingmiao.jxau.MainActivity
import com.qingmiao.jxau.R

/** 本地通知：学习/生活提醒使用默认重要性渠道；同一提醒 20 小时内不重复打扰。 */
class NotificationCenter(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jxau_notifications", Context.MODE_PRIVATE)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val alerts = NotificationChannel(CHANNEL_ALERTS, "学习与生活提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "作业截止、考试、待办、成绩更新与电费低余额提醒"
        }
        val sync = NotificationChannel(CHANNEL_SYNC, "后台同步", NotificationManager.IMPORTANCE_LOW).apply {
            description = "后台同步教务与学习通数据时使用"
        }
        val classAlarm = NotificationChannel(CHANNEL_CLASS_ALARM, "课前精确闹钟", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "按精确时间提醒即将上课的课程、教室与剩余分钟数，不受普通免打扰时段限制"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        val nowPlaying = NotificationChannel(CHANNEL_NOW_PLAYING, "当前上课与空教室胶囊", NotificationManager.IMPORTANCE_LOW).apply {
            description = "在状态栏持续显示当前上课教室或下一节推荐空教室，默认静音不震动"
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(alerts)
        manager.createNotificationChannel(sync)
        manager.createNotificationChannel(classAlarm)
        manager.createNotificationChannel(nowPlaying)
    }

    /**
     * 返回实际发出的通知条数（无权限、重复提醒、免打扰时段会被跳过）。
     * [force] 仅用于已由 AlarmManager 到点精确触发的课前闹钟：跳过免打扰时段与 20h 去重（由闹钟唯一 key 自行去重），使用高优先级渠道。
     */
    fun postAlerts(
        alerts: List<CampusAlert>,
        now: Long = System.currentTimeMillis(),
        settings: AppSettings = AppSettings(),
        force: Boolean = false,
    ): Int {
        if (alerts.isEmpty()) return 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return 0
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return 0
        ensureChannels()
        val zoned = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Asia/Shanghai"))
        val hour = zoned.hour
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        val inQuiet = if (start < 0 || end < 0 || start == end) false else {
            if (start < end) hour in start until end else hour >= start || hour < end
        }
        var posted = 0
        val editor = prefs.edit()
        for (alert in alerts.distinctBy { it.id }.take(MAX_PER_RUN)) {
            if (alert.kind !in settings.alertKinds) continue
            if (!force && inQuiet && alert.kind != "session") continue
            val key = "seen_" + alert.id
            val last = prefs.getLong(key, 0L)
            if (!force && last > 0L && now - last < AlertEvaluator.DEDUPE_WINDOW_MS) continue
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_ROUTE, alert.route)
            }
            val pending = PendingIntent.getActivity(
                context, alert.id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, if (force) CHANNEL_CLASS_ALARM else CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_jxau)
                .setContentTitle(alert.title)
                .setContentText(alert.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(if (force) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(if (force) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(if (force) NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE else 0)
                .build()
            runCatching { manager.notify(alert.id.hashCode(), notification) }
                .onSuccess { posted++; editor.putLong(key, now) }
        }
        editor.apply()
        return posted
    }

    fun clearAll() {
        NotificationManagerCompat.from(context).cancelAll()
        prefs.edit().clear().apply()
    }

    companion object {
        const val CHANNEL_ALERTS = "jxau_alerts"
        const val CHANNEL_SYNC = "jxau_sync"
        const val CHANNEL_CLASS_ALARM = "jxau_class_alarm"
        const val CHANNEL_NOW_PLAYING = "jxau_now_playing"
        const val EXTRA_ROUTE = "jxau_route"
        private const val MAX_PER_RUN = 6
    }
}
