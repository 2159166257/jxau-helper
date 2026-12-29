package com.qingmiao.jxau.data

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qingmiao.jxau.MainActivity
import com.qingmiao.jxau.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 教室占用缓存：存于 filesDir JSON（容量小、秒读），所有 IO 均在 Dispatchers.IO。
 */
class ClassroomCacheStore(context: Context) {
    private val app = context.applicationContext
    private val file: File get() = File(app.filesDir, FILE_NAME)

    data class Snapshot(
        val fetchedAt: Long,
        val term: String,
        val treeNodes: List<String>,
        val roomSlots: Map<String, List<ClassroomSlot>>,
        val roomBuildings: Map<String, String> = emptyMap(),
        val roomFetchedAt: Map<String, Long> = emptyMap(),
    ) {
        val roomCount: Int get() = roomSlots.size
        fun toJsonString(): String {
            val slotsObj = JSONObject()
            for ((room, list) in roomSlots) {
                val arr = JSONArray()
                for (s in list) {
                    arr.put(JSONObject().put("d", s.day).put("s", s.start).put("e", s.end).put("w", JSONArray(s.weeks.sorted())))
                }
                slotsObj.put(room, arr)
            }
            val bldObj = JSONObject()
            roomBuildings.forEach { (k, v) -> if (v.isNotBlank()) bldObj.put(k, v) }
            val tsObj = JSONObject()
            roomFetchedAt.forEach { (k, v) -> tsObj.put(k, v) }
            return JSONObject()
                .put("fetchedAt", fetchedAt)
                .put("term", term)
                .put("treeNodes", JSONArray(treeNodes))
                .put("roomSlots", slotsObj)
                .put("roomBuildings", bldObj)
                .put("roomFetchedAt", tsObj)
                .toString()
        }

        companion object {
            fun fromJsonString(text: String): Snapshot? {
                if (text.isBlank()) return null
                val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
                val slotsObj = obj.optJSONObject("roomSlots") ?: return null
                val map = LinkedHashMap<String, List<ClassroomSlot>>()
                for (room in slotsObj.keys()) {
                    val arr = slotsObj.optJSONArray(room) ?: continue
                    val list = mutableListOf<ClassroomSlot>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val weeks = mutableSetOf<Int>()
                        o.optJSONArray("w")?.let { wa -> for (j in 0 until wa.length()) weeks += wa.optInt(j) }
                        val d = o.optInt("d", 0)
                        val s = o.optInt("s", 0)
                        val e = o.optInt("e", 0)
                        if (d in 1..7 && s in 1..12 && e in s..12) list += ClassroomSlot(d, s, e, weeks)
                    }
                    map[room] = list
                }
                val tree = mutableListOf<String>()
                obj.optJSONArray("treeNodes")?.let { ta -> for (i in 0 until ta.length()) tree += ta.optString(i) }
                val bld = LinkedHashMap<String, String>()
                obj.optJSONObject("roomBuildings")?.let { bo -> for (k in bo.keys()) bld[k] = bo.optString(k) }
                val rts = LinkedHashMap<String, Long>()
                obj.optJSONObject("roomFetchedAt")?.let { to -> for (k in to.keys()) rts[k] = to.optLong(k, 0L) }
                return Snapshot(obj.optLong("fetchedAt", 0L), obj.optString("term", ""), tree, map, bld, rts)
            }
        }
    }

    val staleMs: Long get() = STALE_MS

    fun load(): Snapshot? = runCatching {
        if (!file.exists()) null else Snapshot.fromJsonString(file.readText(Charsets.UTF_8))
    }.getOrNull()

    suspend fun loadAsync(): Snapshot? = withContext(Dispatchers.IO) { load() }

    fun save(snap: Snapshot) {
        runCatching {
            val tmp = File(app.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(snap.toJsonString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(snap.toJsonString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    suspend fun mergeAsync(result: ClassroomFetchResult, term: String, nowMs: Long): Snapshot = withContext(Dispatchers.IO) {
        val old = load()
        val targetTerm = term.ifBlank { old?.term.orEmpty() }
        val sameTerm = old == null || targetTerm.isBlank() || old.term.isBlank() || old.term == targetTerm
        val merged = LinkedHashMap<String, List<ClassroomSlot>>()
        val bld = LinkedHashMap<String, String>()
        val rts = LinkedHashMap<String, Long>()
        if (sameTerm && old != null) {
            merged.putAll(old.roomSlots)
            bld.putAll(old.roomBuildings)
            rts.putAll(old.roomFetchedAt)
        }
        result.roomBuildings.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) bld[k] = v }
        result.roomSlots.forEach { (k, v) ->
            val clean = k.trim()
            if (clean.isNotEmpty()) {
                merged[clean] = v
                rts[clean] = nowMs
            }
        }
        val tree = (result.treeNodes + (if (sameTerm) old?.treeNodes.orEmpty() else emptyList())).distinct()
        val snap = Snapshot(nowMs, targetTerm, tree, merged, bld, rts)
        save(snap)
        snap
    }

    fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }

    companion object {
        const val FILE_NAME = "jxau_classroom_cache.json"
        const val STALE_MS = 2 * 60 * 60 * 1000L
    }
}

class NowPlayingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) { prefs.edit().putBoolean("enabled", v).apply() }

    var lastFetchAttemptAt: Long
        get() = prefs.getLong("last_fetch_attempt_at", 0L)
        set(v) { prefs.edit().putLong("last_fetch_attempt_at", v).apply() }

    companion object {
        const val PREFS_NAME = "jxau_now_playing"
    }
}

/**
 * 状态栏上课教室胶囊 + 周期 tick 到点自动推下一节空教室。
 * 所有网络与磁盘读取都在 Dispatchers.IO，Receiver 用 goAsync()，绝不阻塞主线程。
 */
class NowPlayingNotifier(context: Context) {
    private val app = context.applicationContext
    private val store = NowPlayingStore(app)

    suspend fun tick() {
        withContext(Dispatchers.IO) {
            val state = refreshAsync(allowFetch = true)
            val localState = LocalStore(app).load() ?: PersistedState()
            val settings = localState.settings
            // 到下课边界进入课间时，发一条普通提醒「下课自动推空教室」（受 alertKinds 开关与免打扰控制）
            if ((state.kind == CurrentClassEngine.Kind.BREAK || state.kind == CurrentClassEngine.Kind.BEFORE_FIRST) && state.hasUpcomingPeriod) {
                val cache = ClassroomCacheStore(app).load()
                val freeRooms = CurrentClassEngine.nextFreeRooms(
                    state, cache?.roomSlots.orEmpty(), cache?.treeNodes.orEmpty(),
                    localState.favoriteBuildings, localState.favoriteRooms, limit = 8,
                )
                val nextCourse = state.nextCourses.firstOrNull()
                val nextInfo = nextCourse?.let { "${it.name}${if (it.room.isNotBlank()) " @ ${it.room}" else ""} · " }.orEmpty()
                val freeText = if (freeRooms.isNotEmpty()) "空教室推荐：${freeRooms.take(5).joinToString("、")}"
                else if (!cache.isFreshEnough()) "点我查询第 ${state.targetStartPeriod}-${state.targetEndPeriod} 节实时空教室"
                else "第 ${state.targetStartPeriod}-${state.targetEndPeriod} 节暂有空教室缓存未收录，点我查询"
                val dayParam = state.effectiveDay.coerceIn(1, 7)
                val url = "classroom?day=$dayParam&start=${state.targetStartPeriod}&end=${state.targetEndPeriod}&week=${state.week}&auto=1"
                val alert = CampusAlert(
                    id = "period_change:${state.dateText}:${state.targetStartPeriod}",
                    kind = "period",
                    title = if (state.kind == CurrentClassEngine.Kind.BREAK) "课间到了 · 下一节空教室推荐" else "即将上课 · 空教室速查",
                    body = "$nextInfo$freeText",
                    route = url,
                    priority = 3,
                )
                NotificationCenter(app).postAlerts(listOf(alert), System.currentTimeMillis(), settings)
            }
            scheduleNext(settings)
        }
    }

    /** 立即更新常驻胶囊并（按需）重排下一次周期 tick。必须在 IO 协程中调用（内部切 IO）。 */
    suspend fun refreshAsync(allowFetch: Boolean = true): CurrentClassEngine.PeriodState = withContext(Dispatchers.IO) {
        val localState = LocalStore(app).load() ?: PersistedState()
        val settings = localState.settings
        val now = System.currentTimeMillis()
        val holidayStore = HolidayAdjustStore(app)
        val rules = if (holidayStore.enabled) holidayStore.rules() else emptyMap()
        val wOver = holidayStore.weekOverrides()

        val cacheStore = ClassroomCacheStore(app)
        var snapshot = cacheStore.load()
        val isStale = !snapshot.isFreshEnough(now)
        val shouldFetch = allowFetch && isStale && (now - store.lastFetchAttemptAt >= 10 * 60 * 1000L)
        if (shouldFetch) {
            store.lastFetchAttemptAt = now
            val fetched = runCatching {
                withTimeoutOrNull(55_000L) {
                    val session = CampusRepository(app).classroomSession()
                    if (session != null) {
                        // 内部按 timeBudgetMs 返回已完成的增量结果并写入缓存，避免外层超时直接丢弃部分结果
                        ClassroomApi().fetchRoomSlots(
                            session.first, session.second, localState.semester.currentXq,
                            cache = cacheStore, timeBudgetMs = 42_000L,
                        )
                    } else null
                }
            }.getOrNull()
            if (fetched != null) snapshot = cacheStore.load()
        }

        val ps = CurrentClassEngine.compute(
            settings = settings, courses = localState.courses, nowMs = now,
            holidayRules = rules, weekOverrides = wOver,
            skipOfficialBreaks = holidayStore.skipOfficialBreaks && rules.isNotEmpty() || holidayStore.enabled && holidayStore.skipOfficialBreaks,
        )
        val freeRooms = CurrentClassEngine.nextFreeRooms(
            ps, snapshot?.roomSlots.orEmpty(), snapshot?.treeNodes.orEmpty(),
            localState.favoriteBuildings, localState.favoriteRooms, limit = 12,
            roomBuildings = snapshot?.roomBuildings.orEmpty(),
        )
        if (store.enabled) postOngoing(ps, freeRooms, snapshot != null)
        ps
    }

    /** 仅基于本地缓存刷新胶囊（不联网、不发 push），用于界面打开或定时器即时刷新。 */
    fun refreshLocalOnly(): CurrentClassEngine.PeriodState {
        val localState = LocalStore(app).load() ?: PersistedState()
        val now = System.currentTimeMillis()
        val holidayStore = HolidayAdjustStore(app)
        val rules = if (holidayStore.enabled) holidayStore.rules() else emptyMap()
        val snapshot = ClassroomCacheStore(app).load()
        val ps = CurrentClassEngine.compute(
            localState.settings, localState.courses, now, rules, holidayStore.weekOverrides(), holidayStore.skipOfficialBreaks,
        )
        val freeRooms = CurrentClassEngine.nextFreeRooms(
            ps, snapshot?.roomSlots.orEmpty(), snapshot?.treeNodes.orEmpty(),
            localState.favoriteBuildings, localState.favoriteRooms, limit = 12,
            roomBuildings = snapshot?.roomBuildings.orEmpty(),
        )
        if (store.enabled) postOngoing(ps, freeRooms, snapshot != null)
        return ps
    }

    private fun postOngoing(state: CurrentClassEngine.PeriodState, freeRooms: List<String>, cacheReady: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) return
        NotificationCenter(app).ensureChannels()
        val intent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationCenter.EXTRA_ROUTE, "now_class")
        }
        val pi = PendingIntent.getActivity(app, 92005, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = CurrentClassEngine.capsuleTitle(state, freeRooms)
        val body = CurrentClassEngine.summaryBody(state, freeRooms, cacheReady).replace("\n", "  ")
        val bigText = CurrentClassEngine.summaryBody(state, freeRooms, cacheReady)
        val notif = NotificationCompat.Builder(app, NotificationCenter.CHANNEL_NOW_PLAYING)
            .setSmallIcon(R.drawable.ic_stat_jxau)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(pi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        runCatching { manager.notify(ONGOING_ID, notif) }
    }

    fun scheduleNext(settings: AppSettings? = null) {
        val st = settings ?: LocalStore(app).load()?.settings ?: AppSettings()
        val nextMs = CurrentClassEngine.nextTickAtMs(st, System.currentTimeMillis())
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = tickPendingIntent(app)
        am.cancel(pi)
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
        } catch (_: SecurityException) {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi) }
        }
    }

    fun cancelAll() {
        runCatching {
            val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.cancel(tickPendingIntent(app, false))
        }
        runCatching { NotificationManagerCompat.from(app).cancel(ONGOING_ID) }
    }

    private class ClassPeriodCacheExt

    companion object {
        const val ONGOING_ID = 92001
        const val ACTION_PERIOD_TICK = "com.qingmiao.jxau.ACTION_PERIOD_TICK"

        private fun tickPendingIntent(context: Context, create: Boolean = true): PendingIntent {
            val intent = Intent(context, ClassPeriodReceiver::class.java).setAction(ACTION_PERIOD_TICK)
            val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getBroadcast(context, 92006, intent, flags)
        }

        fun scheduleNextIfEnabled(context: Context) {
            if (NowPlayingStore(context).enabled) NowPlayingNotifier(context).scheduleNext()
        }
    }
}

private fun ClassroomCacheStore.Snapshot?.isFreshEnough(now: Long = System.currentTimeMillis()): Boolean =
    this != null && now - this.fetchedAt <= ClassroomCacheStore.STALE_MS

class ClassPeriodReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val valid = action == NowPlayingNotifier.ACTION_PERIOD_TICK ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (!valid) return
        val app = context.applicationContext
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                withTimeoutOrNull(25_000L) {
                    if (action == NowPlayingNotifier.ACTION_PERIOD_TICK) {
                        if (NowPlayingStore(app).enabled || "period" in (LocalStore(app).load()?.settings?.alertKinds ?: emptyList())) {
                            NowPlayingNotifier(app).tick()
                        }
                    } else {
                        NowPlayingNotifier.scheduleNextIfEnabled(app)
                        ClassAlarmScheduler(app).rescheduleFromLocalState()
                    }
                }
            } catch (_: Exception) {
                // 兜底不崩
            } finally {
                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
