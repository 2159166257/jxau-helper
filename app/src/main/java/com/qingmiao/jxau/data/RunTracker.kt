package com.qingmiao.jxau.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.qingmiao.jxau.MainActivity
import com.qingmiao.jxau.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 乐跑 GPS 本地轨迹跟踪：全部里程/配速/热量都在本机计算与保存，不上传任何定位服务器，
 * 也绝不伪造或篡改学校官方乐跑平台数据。跑步里程折算是否有效以学校体育部规则为准。
 */
data class RunPoint(
    val lat: Double,
    val lon: Double,
    val elapsedMs: Long,
    val accuracyM: Float = 10f,
) {
    fun toJson(): JSONObject = JSONObject().put("lat", lat).put("lon", lon).put("t", elapsedMs).put("acc", accuracyM.toDouble())

    companion object {
        fun fromJson(o: JSONObject) = RunPoint(o.optDouble("lat"), o.optDouble("lon"), o.optLong("t"), o.optDouble("acc", 10.0).toFloat())
    }
}

data class RunSplit(
    val index: Int,
    val distanceKm: Double,
    val durationSec: Long,
    val paceSecPerKm: Int,
    val isPartial: Boolean = false,
) {
    val label: String get() = if (isPartial) "最后 ${String.format(Locale.CHINA, "%.2f", distanceKm)} km" else "第 $index km"
    val paceText: String get() = RunStats.formatPace(paceSecPerKm)
}

data class RunSession(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val movingMs: Long,
    val distanceMeters: Double,
    val caloriesKcal: Int,
    val points: List<RunPoint>,
    val syncedToRunProgress: Boolean = false,
) {
    val distanceKm: Double get() = distanceMeters / 1000.0
    val avgPaceSecPerKm: Int get() = if (distanceMeters < 10.0) 0 else ((movingMs / 1000.0) * 1000.0 / distanceMeters).toInt()
    val avgPaceText: String get() = RunStats.formatPace(avgPaceSecPerKm)
    val dateText: String get() = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(startMs))
    val splits: List<RunSplit> get() = RunStats.computeSplits(points)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("startMs", startMs).put("endMs", endMs).put("movingMs", movingMs)
        .put("distanceMeters", distanceMeters).put("caloriesKcal", caloriesKcal).put("synced", syncedToRunProgress)
        .put("points", JSONArray().also { arr -> points.forEach { arr.put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): RunSession {
            val pts = mutableListOf<RunPoint>()
            o.optJSONArray("points")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { pts.add(RunPoint.fromJson(it)) }
            }
            return RunSession(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                startMs = o.optLong("startMs", System.currentTimeMillis()),
                endMs = o.optLong("endMs", o.optLong("startMs")),
                movingMs = o.optLong("movingMs"),
                distanceMeters = o.optDouble("distanceMeters"),
                caloriesKcal = o.optInt("caloriesKcal"),
                points = pts,
                syncedToRunProgress = o.optBoolean("synced", false),
            )
        }
    }
}

data class RunLiveState(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long = System.currentTimeMillis(),
    val accumulatedMovingMs: Long = 0L,
    val runningSinceMs: Long? = null,
    val paused: Boolean = false,
    val distanceMeters: Double = 0.0,
    val points: List<RunPoint> = emptyList(),
    val lastAccuracyM: Float = -1f,
    val gpsStatusText: String = "正在搜索 GPS 卫星…",
) {
    val isRunning: Boolean get() = !paused && runningSinceMs != null
    val distanceKm: Double get() = distanceMeters / 1000.0

    fun movingMs(nowMs: Long = System.currentTimeMillis()): Long {
        val base = accumulatedMovingMs
        val since = runningSinceMs
        return if (!paused && since != null) base + (nowMs - since).coerceAtLeast(0L) else base
    }

    fun caloriesKcal(weightKg: Double = 65.0): Int = RunStats.estimateCaloriesKcal(movingMs(), weightKg)

    fun currentPaceSecPerKm(nowMs: Long = System.currentTimeMillis()): Int {
        if (distanceMeters < 20.0 || movingMs(nowMs) <= 0L) return 0
        val recentWindowMs = minOf(movingMs(nowMs), 300_000L)
        val windowMeters = distanceWindowMeters(recentWindowMs)
        val metersForPace = if (windowMeters >= 30.0) windowMeters else distanceMeters
        val msForPace = if (windowMeters >= 30.0) recentWindowMs else movingMs(nowMs)
        return (msForPace / 1000.0 / (metersForPace / 1000.0)).toInt()
    }

    private fun distanceWindowMeters(windowMs: Long): Double {
        val pts = points
        if (pts.size < 2) return distanceMeters
        val lastMs = pts.last().elapsedMs
        val fromMs = (lastMs - windowMs).coerceAtLeast(0L)
        var d = 0.0
        for (i in 1 until pts.size) {
            if (pts[i].elapsedMs < fromMs) continue
            d += RunStats.distanceMeters(pts[i - 1].lat, pts[i - 1].lon, pts[i].lat, pts[i].lon)
        }
        return d
    }

    fun splits(): List<RunSplit> = RunStats.computeSplits(points)

    fun toSession(endMs: Long = System.currentTimeMillis(), markSynced: Boolean = false): RunSession = RunSession(
        id = id,
        startMs = startMs,
        endMs = endMs,
        movingMs = movingMs(endMs),
        distanceMeters = distanceMeters,
        caloriesKcal = RunStats.estimateCaloriesKcal(movingMs(endMs)),
        points = points,
        syncedToRunProgress = markSynced,
    )

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("startMs", startMs).put("accMs", accumulatedMovingMs)
        .put("sinceMs", if (runningSinceMs == null) JSONObject.NULL else runningSinceMs)
        .put("paused", paused).put("distanceMeters", distanceMeters).put("lastAccuracyM", lastAccuracyM.toDouble())
        .put("points", JSONArray().also { arr -> points.takeLast(8000).forEach { arr.put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): RunLiveState {
            val pts = mutableListOf<RunPoint>()
            o.optJSONArray("points")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { pts.add(RunPoint.fromJson(it)) }
            }
            val since = if (o.isNull("sinceMs")) null else o.optLong("sinceMs")
            return RunLiveState(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                startMs = o.optLong("startMs", System.currentTimeMillis()),
                accumulatedMovingMs = o.optLong("accMs"),
                runningSinceMs = since,
                paused = o.optBoolean("paused"),
                distanceMeters = o.optDouble("distanceMeters"),
                points = pts,
                lastAccuracyM = o.optDouble("lastAccuracyM", -1.0).toFloat(),
                gpsStatusText = "已恢复未完成的跑步轨迹",
            )
        }
    }
}

object RunStats {
    private const val EARTH_RADIUS_M = 6371008.8

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(a)))
    }

    /** 过滤漂移点：精度太差（>65m）、原地抖动（<1.5m）或瞬移超速（>12m/s）的点忽略。 */
    fun shouldAcceptPoint(prev: RunPoint?, lat: Double, lon: Double, elapsedMs: Long, accuracyM: Float, allowStationary: Boolean = false): Boolean {
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        if (accuracyM > 65f) return false
        if (prev == null) return true
        val dtMs = elapsedMs - prev.elapsedMs
        if (dtMs < 0L) return false
        val d = distanceMeters(prev.lat, prev.lon, lat, lon)
        if (d < (if (allowStationary) 0.5 else 1.5)) return false
        if (dtMs > 0L && d / (dtMs / 1000.0) > 12.0) return false
        return true
    }

    fun computeSplits(points: List<RunPoint>): List<RunSplit> {
        if (points.size < 2) return emptyList()
        val out = mutableListOf<RunSplit>()
        var cumDist = 0.0
        var nextBoundaryM = 1000.0
        var lastSplitElapsed = points.first().elapsedMs
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val seg = distanceMeters(a.lat, a.lon, b.lat, b.lon)
            if (seg <= 0.0) continue
            var segStartDist = cumDist
            while (cumDist + seg >= nextBoundaryM - 0.001) {
                val ratio = ((nextBoundaryM - cumDist) / seg).coerceIn(0.0, 1.0)
                val boundaryElapsed = a.elapsedMs + ((b.elapsedMs - a.elapsedMs) * ratio).toLong()
                val durSec = max(1L, (boundaryElapsed - lastSplitElapsed) / 1000L)
                out.add(RunSplit(out.count { !it.isPartial } + 1, 1.0, durSec, durSec.toInt(), false))
                lastSplitElapsed = boundaryElapsed
                nextBoundaryM += 1000.0
                if (nextBoundaryM > cumDist + seg) break
            }
            cumDist += seg
        }
        val partialMeters = cumDist - out.count { !it.isPartial } * 1000.0
        if (partialMeters >= 20.0) {
            val durSec = max(1L, (points.last().elapsedMs - lastSplitElapsed) / 1000L)
            val pace = ((durSec * 1000.0) / (partialMeters / 1000.0)).toInt().coerceAtLeast(1)
            out.add(RunSplit(out.size + 1, partialMeters / 1000.0, durSec, pace, true))
        }
        return out
    }

    fun estimateCaloriesKcal(movingMs: Long, weightKg: Double = 65.0): Int {
        val hours = (movingMs.coerceAtLeast(0L)) / 3600000.0
        // 跑步 MET≈8.5（约 8 km/h 慢跑，配速约 7'03"/km），中高强度范围保守估计
        return (8.5 * weightKg * hours).toInt().coerceAtLeast(0)
    }

    fun formatPace(secPerKm: Int): String {
        if (secPerKm <= 0) return "--'--\""
        val m = secPerKm / 60
        val s = secPerKm % 60
        return String.format(Locale.CHINA, "%d'%02d\"", m, s)
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) String.format(Locale.CHINA, "%d:%02d:%02d", h, m, s) else String.format(Locale.CHINA, "%02d:%02d", m, s)
    }
}

/** 跨 Activity / Service 共享的实时跑步状态（内存 + 本地快照恢复）。 */
object RunTrackerRuntime {
    @Volatile var current: RunLiveState? = null

    @Synchronized fun start(nowMs: Long = System.currentTimeMillis()): RunLiveState {
        val s = RunLiveState(startMs = nowMs, runningSinceMs = nowMs, paused = false, gpsStatusText = "GPS 定位已开启，正在记录轨迹")
        current = s
        return s
    }

    @Synchronized fun pause(nowMs: Long = System.currentTimeMillis()): RunLiveState? {
        val c = current ?: return null
        if (c.paused) return c
        val pausedState = c.copy(accumulatedMovingMs = c.movingMs(nowMs), runningSinceMs = null, paused = true, gpsStatusText = "已暂停计时（位置仍保留本地）")
        current = pausedState
        return pausedState
    }

    @Synchronized fun resume(nowMs: Long = System.currentTimeMillis()): RunLiveState? {
        val c = current ?: return null
        if (!c.paused) return c
        val r = c.copy(runningSinceMs = nowMs, paused = false, gpsStatusText = "继续记录中…")
        current = r
        return r
    }

    @Synchronized fun acceptLocation(lat: Double, lon: Double, timeMs: Long, accuracyM: Float): RunLiveState? {
        val c = current ?: return null
        if (c.paused) {
            current = c.copy(lastAccuracyM = accuracyM, gpsStatusText = "已暂停 · 定位正常（精度约 ${accuracyM.toInt()}m）")
            return current
        }
        val elapsed = if (c.runningSinceMs != null) c.movingMs(timeMs) else 0L
        val prev = c.points.lastOrNull()
        val updated = if (RunStats.shouldAcceptPoint(prev, lat, lon, elapsed, accuracyM)) {
            val seg = if (prev != null) RunStats.distanceMeters(prev.lat, prev.lon, lat, lon) else 0.0
            val nextElapsed = if (prev == null) 0L else elapsed
            c.copy(
                distanceMeters = c.distanceMeters + seg,
                points = (c.points + RunPoint(lat, lon, nextElapsed, accuracyM)).takeLast(12000),
                lastAccuracyM = accuracyM,
                gpsStatusText = "定位正常 · 精度约 ${accuracyM.toInt()}m",
            )
        } else {
            c.copy(lastAccuracyM = accuracyM, gpsStatusText = if (accuracyM > 65f) "信号偏弱（精度 ${accuracyM.toInt()}m），正在过滤漂移点…" else "定位正常 · 等待移动…")
        }
        current = updated
        return updated
    }

    @Synchronized fun finish(): RunLiveState? {
        val c = current
        current = null
        return c
    }
}

class RunTrackerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun saveActive(live: RunLiveState) {
        runCatching { prefs.edit().putString(KEY_ACTIVE, live.toJson().toString()).apply() }
    }

    fun loadActive(): RunLiveState? = runCatching {
        val raw = prefs.getString(KEY_ACTIVE, null) ?: return null
        RunLiveState.fromJson(JSONObject(raw))
    }.getOrNull()

    fun clearActive() = prefs.edit().remove(KEY_ACTIVE).apply()

    fun sessions(): List<RunSession> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_SESSIONS, "[]") ?: "[]")
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(RunSession::fromJson) }
            .sortedByDescending { it.startMs }
    }.getOrDefault(emptyList())

    fun addSession(session: RunSession): RunSession {
        var saved = session
        if (session.distanceKm >= 0.1 && !session.syncedToRunProgress) {
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(session.startMs))
            val oldProgress = RunProgress.load(prefsContext())
            val newProgress = oldProgress.addRecord(session.distanceKm, dateStr)
            RunProgress.save(prefsContext(), newProgress)
            saved = session.copy(syncedToRunProgress = true)
        }
        val all = (listOf(saved) + sessions()).distinctBy { it.id }.take(60)
        saveAll(all)
        return saved
    }

    private val appContext: Context = context.applicationContext
    private fun prefsContext(): Context = appContext

    private fun saveAll(list: List<RunSession>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_SESSIONS, arr.toString()).apply()
    }

    fun deleteSession(id: String) = saveAll(sessions().filterNot { it.id == id })

    fun syncUnsyncedToProgress(): Int {
        val unsynced = sessions().filter { !it.syncedToRunProgress && it.distanceKm >= 0.1 }
        if (unsynced.isEmpty()) return 0
        var progress = RunProgress.load(prefsContext())
        val sorted = unsynced.sortedBy { it.startMs }
        sorted.forEach { s ->
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(s.startMs))
            progress = progress.addRecord(s.distanceKm, dateStr)
        }
        RunProgress.save(prefsContext(), progress)
        val ids = unsynced.map { it.id }.toSet()
        saveAll(sessions().map { if (it.id in ids) it.copy(syncedToRunProgress = true) else it })
        return unsynced.size
    }

    companion object {
        const val PREF = "run_tracker_v224"
        private const val KEY_SESSIONS = "sessions"
        private const val KEY_ACTIVE = "active_live"
    }
}

class RunTrackerService : Service(), LocationListener {
    private var locationManager: LocationManager? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotifUpdateMs = 0L
    private var lastSaveMs = 0L

    private val listener: LocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) = handleLocation(location)
        override fun onProviderEnabled(provider: String) {
            val cur = RunTrackerRuntime.current
            if (cur != null) RunTrackerRuntime.current = cur.copy(gpsStatusText = "定位源已开启，继续记录中…")
        }
        override fun onProviderDisabled(provider: String) {
            val cur = RunTrackerRuntime.current
            if (cur != null) RunTrackerRuntime.current = cur.copy(gpsStatusText = "系统定位开关已关闭，请在设置中打开 GPS")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LocationManager::class.java)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                RunTrackerRuntime.pause()
                saveActive()
                updateForegroundNotification(force = true)
                return START_STICKY
            }
            ACTION_RESUME -> {
                RunTrackerRuntime.resume()
                saveActive()
                updateForegroundNotification(force = true)
                return START_STICKY
            }
            ACTION_STOP, ACTION_DISCARD -> {
                val discarded = intent.action == ACTION_DISCARD
                val live = RunTrackerRuntime.finish()
                stopLocationUpdates()
                RunTrackerStore(this).clearActive()
                if (!discarded && live != null && (live.distanceMeters >= 20.0 || live.points.size >= 5)) {
                    val session = RunTrackerStore(this).addSession(live.toSession(System.currentTimeMillis()))
                    val kmStr = String.format(Locale.CHINA, "%.2f", session.distanceKm)
                    NotificationCenter(this).postAlerts(
                        listOf(CampusAlert(id = "run_done_${session.id}", kind = "run", title = "跑步已保存：$kmStr km", body = "用时 ${RunStats.formatDuration(session.movingMs)} · 平均配速 ${session.avgPaceText} · 已自动计入本地乐跑进度（仅供自查）", route = "fitness_run")),
                        settings = AppSettings(alertKinds = listOf("run")),
                    )
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        // ACTION_START 或系统重启恢复
        var live = RunTrackerRuntime.current
        if (live == null) {
            val restored = RunTrackerStore(this).loadActive()
            live = if (restored != null) {
                RunTrackerRuntime.current = restored.copy(paused = true, accumulatedMovingMs = restored.movingMs(), runningSinceMs = null)
                restored.copy(paused = true, accumulatedMovingMs = restored.movingMs(), runningSinceMs = null, gpsStatusText = "已恢复上次未结束的跑步（已暂停，点击继续）")
            } else {
                RunTrackerRuntime.start()
            }
        }
        val s = RunLiveState()
        if (RunTrackerRuntime.current == null) RunTrackerRuntime.current = live ?: s

        startForegroundWithType(buildNotification("正在准备 GPS 定位…"))
        acquireWakeLock()
        startLocationUpdates()
        saveActive()
        updateForegroundNotification(force = true)
        return START_STICKY
    }

    override fun onDestroy() {
        stopLocationUpdates()
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        wakeLock = null
        super.onDestroy()
    }

    private fun handleLocation(location: Location) {
        val live = RunTrackerRuntime.acceptLocation(location.latitude, location.longitude, location.time.takeIf { it > 0 } ?: System.currentTimeMillis(), location.accuracy) ?: return
        val now = System.currentTimeMillis()
        if (now - lastSaveMs >= 4000L || live.points.size <= 3) {
            lastSaveMs = now
            RunTrackerStore(this).saveActive(live)
        }
        updateForegroundNotification(false)
    }

    private fun saveActive() {
        RunTrackerRuntime.current?.let { RunTrackerStore(this).saveActive(it) }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    private fun startLocationUpdates() {
        if (!hasLocationPermission()) {
            RunTrackerRuntime.current = RunTrackerRuntime.current?.copy(gpsStatusText = "未授予定位权限，请在页面授权后重新开始")
            updateForegroundNotification(force = true)
            return
        }
        val lm = locationManager ?: return
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1.5f, listener, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 5f, listener, Looper.getMainLooper())
            }
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { last ->
                if (System.currentTimeMillis() - last.time < 120_000L) handleLocation(last)
            }
        }.onFailure { e ->
            RunTrackerRuntime.current = RunTrackerRuntime.current?.copy(gpsStatusText = "定位启动失败：${e.message ?: "请检查系统定位"}")
        }
    }

    private fun stopLocationUpdates() {
        runCatching { locationManager?.removeUpdates(listener) }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) return@runCatching
            val pm = getSystemService(PowerManager::class.java) ?: return@runCatching
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jxau:run_tracker").apply {
                acquire(2 * 60 * 60 * 1000L)
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "跑步轨迹记录", NotificationManager.IMPORTANCE_LOW).apply {
                description = "跑步进行中持续显示距离、用时与配速"
                setShowBadge(false)
            })
        }
    }

    private fun buildNotification(text: String, paused: Boolean = false): android.app.Notification {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationCenter.EXTRA_ROUTE, "fitness_run")
        }
        val openPi = PendingIntent.getActivity(this, 2101, openIntent, piFlags)
        val toggleAction = Intent(this, RunTrackerService::class.java).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE)
        val togglePi = PendingIntent.getService(this, 2102, toggleAction, piFlags)
        val stopPi = PendingIntent.getService(this, 2103, Intent(this, RunTrackerService::class.java).setAction(ACTION_STOP), piFlags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jxau)
            .setContentTitle(if (paused) "跑步已暂停" else "乐跑轨迹记录中")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, if (paused) "继续" else "暂停", togglePi)
            .addAction(0, "结束并保存", stopPi)
            .build()
    }

    private fun startForegroundWithType(n: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            }.onFailure { startForeground(NOTIF_ID, n) }
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun updateForegroundNotification(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotifUpdateMs < 5000L) return
        lastNotifUpdateMs = now
        val live = RunTrackerRuntime.current
        val text = if (live == null) "正在定位…" else buildString {
            append(String.format(Locale.CHINA, "%.2f", live.distanceKm)).append(" km")
            append(" · 用时 ").append(RunStats.formatDuration(live.movingMs()))
            append(" · 配速 ").append(RunStats.formatPace(live.currentPaceSecPerKm()))
        }
        val n = buildNotification(text, live?.paused == true)
        if (force) startForegroundWithType(n)
        else if (android.os.Build.VERSION.SDK_INT < 33 ||
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { androidx.core.app.NotificationManagerCompat.from(this).notify(NOTIF_ID, n) }
        }
    }

    override fun onLocationChanged(location: Location) = handleLocation(location)

    companion object {
        const val ACTION_START = "com.qingmiao.jxau.action.RUN_START"
        const val ACTION_PAUSE = "com.qingmiao.jxau.action.RUN_PAUSE"
        const val ACTION_RESUME = "com.qingmiao.jxau.action.RUN_RESUME"
        const val ACTION_STOP = "com.qingmiao.jxau.action.RUN_STOP"
        const val ACTION_DISCARD = "com.qingmiao.jxau.action.RUN_DISCARD"
        private const val CHANNEL_ID = "jxau_run_tracker"
        private const val NOTIF_ID = 22410
    }
}
