package com.qingmiao.jxau.data

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.glance.appwidget.updateAll
import com.qingmiao.jxau.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** 应用入口：创建通知渠道，并调度每日快照与后台同步。 */
class JxauApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationCenter(this).ensureChannels()
        CrashLogBuffer.install(this)
        runCatching { BackgroundScheduler.scheduleAll(this) }
    }
}

object BackgroundScheduler {
    private const val DAILY_BACKUP = "jxau_daily_backup"
    private const val PERIODIC_SYNC = "jxau_periodic_sync"
    private const val WIDGET_REFRESH = "jxau_widget_refresh"

    /** 每天一次（弹性窗口 1 小时），即使当天没有打开 App 也会生成 daily 快照；已有当日快照则跳过。 */
    fun scheduleDailyBackup(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<DailyBackupWorker>(24, TimeUnit.HOURS, 1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY_BACKUP, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    /** 每 6 小时尝试后台同步（需联网）；仅在用户开启后台提醒且有已保存凭据时真正访问网络。 */
    fun scheduleSync(context: Context) {
        runCatching {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS, 1, TimeUnit.HOURS)
                .setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC_SYNC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    fun cancelSync(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_SYNC) }
    }

    fun scheduleAll(context: Context) {
        scheduleDailyBackup(context)
        scheduleSync(context)
        runCatching { scheduleJwcSubscription(context) }
        runCatching { scheduleSportsSubscription(context) }
        runCatching { NowPlayingNotifier.scheduleNextIfEnabled(context) }
        runCatching { ClassAlarmScheduler(context).rescheduleFromLocalState() }
    }

    /** 数据保存后刷新桌面小组件（合并短时间内的多次保存）。 */
    fun refreshWidget(context: Context) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(WIDGET_REFRESH, ExistingWorkPolicy.KEEP, request)
        }
    }
}

/** 真正的每日定时快照；与保存时触发的同日去重共用 BackupStore 逻辑。 */
class DailyBackupWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val status = SyncStatusStore(context)
        return try {
            val state = LocalStore(context).load() ?: return Result.success()
            BackupStore(context).create(state, "daily", BuildConfig.VERSION_NAME)
            status.recordSuccess(SyncStatusStore.SOURCE_BACKUP, "每日自动备份")
            Result.success()
        } catch (e: Exception) {
            CrashLogBuffer.record("ERROR", "DailyBackupWorker", e)
            status.recordFailure(SyncStatusStore.SOURCE_BACKUP, "每日自动备份", e.toUserMessage())
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

/**
 * 后台同步与本地提醒：
 * 1) 有已保存教务凭据时刷新教务数据，保留旧数据兜底；
 * 2) 读取学习通作业（如已保存会话）；
 * 3) 有已保存完美校园学号时后台查询电量快照（失败保留上次快照并记录诊断）；
 * 4) 用 AlertEvaluator 生成提醒并发送本地通知，成绩只对新增/变化的记录提醒。
 */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val state = LocalStore(context).load() ?: return Result.success()
        if (state.isDemo || !state.settings.backgroundSync) return Result.success()
        val credential = SecureStore(context).getSecret()?.let { Credential.fromJson(it) }
        val hasJwCredential = credential != null && credential.username.isNotBlank()
        val powerAccount = state.lifeSettings.wanxiaoAccount.trim().ifBlank { state.profile.studentId.trim() }
        val hasPowerAccount = state.lifeSettings.lightingRoomVerify.isNotBlank() ||
            state.lifeSettings.energyRoomId.isNotBlank() ||
            (state.lifeSettings.wanxiaoRoomVerify.isNotBlank() && powerAccount.isNotBlank())
        // 注意：即便未绑定教务/电费凭据，也不要提前 return——下面的本地提醒（借阅到期、倒计时、课表/待办、闹钟重排）仍需照常评估。
        if (!hasJwCredential && !hasPowerAccount) {
            val nowLocal = System.currentTimeMillis()
            val localAlerts = AlertEvaluator.evaluate(state, emptyList(), java.time.Instant.ofEpochMilli(nowLocal).atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate()).toMutableList()
            runCatching { localAlerts += LibraryBorrowStore(context).dueAlerts().take(3) }
            runCatching { ClassAlarmScheduler(context).syncFromState(state) }
            runCatching { NotificationCenter(context).postAlerts(localAlerts, nowLocal, state.settings) }
            BackgroundScheduler.refreshWidget(context)
            return Result.success()
        }

        val repo = CampusRepository(context)
        val status = SyncStatusStore(context)
        var current = state
        var refreshed = false
        var sessionExpired = false
        var upstreamIssue = false
        if (hasJwCredential) try {
            val outcome = repo.refresh(state)
            current = outcome.state
            refreshed = true
            upstreamIssue = outcome.upstreamIssue
            if (!upstreamIssue) {
                status.recordSuccess(SyncStatusStore.SOURCE_JW, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_JW))
                UpstreamDrift.save(context, UpstreamDrift.recordSuccess(UpstreamDrift.load(context), "jw", null))
            }
        } catch (e: JxauApiException) {
            sessionExpired = e.sessionExpired
            status.recordFailure(SyncStatusStore.SOURCE_JW, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_JW), e.toUserMessage())
            CrashLogBuffer.record("WARN", "SyncWorker.jw", e)
            UpstreamDrift.save(context, UpstreamDrift.recordFailure(UpstreamDrift.load(context), "jw", e.toUserMessage()))
        } catch (e: Exception) {
            // 网络等临时失败：保留旧数据，仍然评估本地提醒。
            status.recordFailure(SyncStatusStore.SOURCE_JW, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_JW), "网络或解析失败，已保留旧数据")
            CrashLogBuffer.record("WARN", "SyncWorker.jw", e)
            UpstreamDrift.save(context, UpstreamDrift.recordFailure(UpstreamDrift.load(context), "jw", "网络或解析失败，已保留旧数据"))
        }

        // 完美校园电量后台查询：失败时不覆盖已保存快照，页面继续展示上次成功数据。
        if (hasPowerAccount) {
            val powerLabel = SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_POWER)
            val previousPower = status.all()[SyncStatusStore.SOURCE_POWER]
            val nowBeforeQuery = System.currentTimeMillis()
            val skipForBackoff = previousPower != null &&
                previousPower.lastError.isNotBlank() &&
                shouldSkipPowerQuery(previousPower.lastAttemptAt, previousPower.failures, nowBeforeQuery)
            if (skipForBackoff) {
                // 连续失败退避中：不访问网络，继续展示上次成功快照。
            } else try {
                val ls0 = current.lifeSettings
                // 依次尝试：已绑定照明（云缴费 6990 免登录）→ 已绑定空调（智慧能源手机号/userId）→ 旧版 SWAE 学号接口
                var sourceUsed = "wanxiao"
                var roomKey = ""
                var roomTitle = ""
                var remainingKwh = 0.0
                var snapshot: ElectricitySnapshot? = null
                if (ls0.lightingRoomVerify.isNotBlank()) {
                    val r = withContext(Dispatchers.IO) {
                        CloudLightingApi(minIntervalMs = 1500L).query(ls0.lightingRoomVerify, ls0.lightingSchoolCode, ls0.lightingPayProId, ls0.lightingBusinessType)
                    }
                    sourceUsed = "lighting"
                    roomKey = ls0.lightingRoomVerify
                    roomTitle = ls0.lightingRoomName.ifBlank { ls0.lightingPathLabel.ifBlank { "照明房间" } }
                    remainingKwh = r.remainingKwh
                    snapshot = ElectricitySnapshot(source = "lighting", roomKey = roomKey, roomName = roomTitle, remainingKwh = remainingKwh)
                } else if (ls0.energyRoomId.isNotBlank() && (ls0.energyUserId > 0 || ls0.energyPhone.isNotBlank())) {
                    val sum = withContext(Dispatchers.IO) {
                        val api = JxauEnergyApi()
                        val uid = if (ls0.energyUserId > 0) ls0.energyUserId else api.bind(ls0.energyPhone).first.userId
                        api.summaryByIds(ls0.energyRoomId, uid, ls0.energyRoomName, ls0.energyCostType)
                    }
                    sourceUsed = "energy"
                    roomKey = ls0.energyRoomId
                    roomTitle = sum.roomName
                    remainingKwh = sum.capacityKwh
                    snapshot = ElectricitySnapshot.fromEnergy(sum, roomKey, System.currentTimeMillis())
                } else {
                    val meter = withContext(Dispatchers.IO) {
                        val api = WanxiaoPowerApi()
                        val rooms = api.boundRooms(powerAccount)
                        val room = rooms.firstOrNull { it.verify == ls0.wanxiaoRoomVerify } ?: rooms.firstOrNull()
                            ?: throw IllegalStateException("没有查到该学号绑定的完美校园水电房间")
                        api.meter(powerAccount, room)
                    }
                    sourceUsed = "wanxiao"
                    roomKey = meter.roomVerify
                    roomTitle = meter.roomName
                    remainingKwh = meter.remainingKwh
                    snapshot = ElectricitySnapshot.fromMeter(meter, System.currentTimeMillis())
                    current = current.copy(lifeSettings = current.lifeSettings.copy(wanxiaoRoomVerify = meter.roomVerify, wanxiaoRoomName = meter.roomName, wanxiaoAccount = powerAccount))
                }
                val now = System.currentTimeMillis()
                val snap = snapshot!!
                val existing = current.electricityReadings
                val lastAuto = existing.lastOrNull { it.source == sourceUsed && it.note == roomTitle }
                val reading = ElectricityReading(
                    id = lastAuto?.id ?: java.util.UUID.randomUUID().toString(),
                    balance = remainingKwh,
                    recordedAt = now,
                    note = roomTitle,
                    unit = "kWh",
                    source = sourceUsed,
                )
                val sameDay = lastAuto != null && java.time.Instant.ofEpochMilli(lastAuto.recordedAt)
                    .atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate() ==
                    java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate()
                val readings = if (lastAuto != null && sameDay) existing.map { if (it.id == lastAuto.id) reading else it } else existing + reading
                current = current.copy(
                    electricityReadings = readings,
                    electricitySnapshots = appendElectricitySnapshot(current.electricitySnapshots, snap, java.time.ZoneId.of("Asia/Shanghai")),
                    lifeSettings = current.lifeSettings,
                )
                LocalStore(context).save(current.withIntegrity())
                status.recordSuccess(SyncStatusStore.SOURCE_POWER, powerLabel, now)
                UpstreamDrift.save(context, UpstreamDrift.recordSuccess(UpstreamDrift.load(context), "power", null, now))
            } catch (e: Exception) {
                // 缓存回退：保留旧快照与读数，只记录失败原因。
                CrashLogBuffer.record("ERROR", "SyncWorker.power", e)
                val msg = e.message?.take(160)?.ifBlank { "后台电量查询失败，已保留上次数据" } ?: "后台电量查询失败，已保留上次数据"
                status.recordFailure(SyncStatusStore.SOURCE_POWER, powerLabel, msg)
                UpstreamDrift.save(context, UpstreamDrift.recordFailure(UpstreamDrift.load(context), "power", msg))
            }
        }

        val xxtCookies = XxtSecureStore(context).load()
        val xxtResult: kotlin.Result<List<XxtWork>> = withContext(Dispatchers.IO) {
            val cookies = XxtSecureStore(context).load()
            if (cookies.isNullOrBlank()) kotlin.Result.success(emptyList())
            else kotlin.runCatching { XuexitongApi(cookies).fetchWorks() }
        }
        val works = xxtResult.getOrDefault(emptyList())
        val xxtLabel = SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_XXT)
        if (xxtCookies.isNullOrBlank()) status.recordSuccess(SyncStatusStore.SOURCE_XXT, xxtLabel)
        else xxtResult.fold(
            onSuccess = {
                status.recordSuccess(SyncStatusStore.SOURCE_XXT, xxtLabel)
                UpstreamDrift.save(context, UpstreamDrift.recordSuccess(UpstreamDrift.load(context), "xxt", null))
            },
            onFailure = {
                val msg = it.toUserMessage()
                status.recordFailure(SyncStatusStore.SOURCE_XXT, xxtLabel, msg)
                CrashLogBuffer.record("WARN", "SyncWorker.xxt", it)
                UpstreamDrift.save(context, UpstreamDrift.recordFailure(UpstreamDrift.load(context), "xxt", msg))
            },
        )

        val now = System.currentTimeMillis()
        val lastBackupAt = BackupStore(context).list().maxOfOrNull { it.createdAt } ?: 0L
        val zonedNow = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Asia/Shanghai"))
        val orderWatch = OrderWatchStore(context)
        val ujingOrders = if (OrderPollingEvaluator.shouldPoll(now, orderWatch.lastPollAt())) {
            withContext(Dispatchers.IO) {
                val session = UJingSecureStore(context).load() ?: return@withContext emptyList()
                runCatching { UJingApi().runningOrders(session.token) }.getOrDefault(emptyList())
            }
        } else emptyList()
        val alerts = AlertEvaluator.evaluate(
            current, works, zonedNow.toLocalDate(), zonedNow.toLocalTime(), now, lastBackupAt, ujingOrders,
        ).toMutableList()
        val priorOrders = orderWatch.snapshot()
        if (ujingOrders.isNotEmpty()) {
            // 统一走状态跃迁管线，避免 AlertEvaluator 与轮询器对同一订单双发提醒。
            alerts.removeAll { it.kind == "ujing" }
            val observed = ujingOrders.mapNotNull { order ->
                OrderPollingEvaluator.ujingAlert(order, OrderPollingEvaluator.ujingState(order))
            }
            val changed = OrderPollingEvaluator.evaluate(observed, priorOrders, now)
            val transitions = changed.filterNot { rec -> priorOrders.any { it.key == rec.key && it.state == rec.state } }
            transitions.forEach { rec ->
                alerts += CampusAlert(rec.key, rec.kind, rec.title, rec.body, rec.route, 3)
            }
            orderWatch.update(changed, now)
        } else {
            orderWatch.update(priorOrders, now)
        }
        if (refreshed) alerts.addAll(AlertEvaluator.gradeAlerts(state.grades, current.grades))
        if (upstreamIssue) {
            alerts += CampusAlert(
                id = "upstream:background", kind = "upstream", title = "教务上游疑似变更，已启用缓存兜底",
                body = current.warnings.lastOrNull { it.contains("上游") || it.contains("保护") } ?: "课表/成绩/考试部分接口返回异常，旧数据已保留，点击查看诊断",
                route = "diagnostics", priority = 4,
            )
        }
        if (sessionExpired) {
            alerts += CampusAlert(
                id = "session:expired", kind = "session", title = "教务登录已过期",
                body = "后台同步已暂停，请打开江农helper 重新登录教务账号", route = "mine", priority = 2,
            )
        }
        // v2.19.0：后台同步顺带完成课表差异对比与教务通知增量订阅，并重建未来 7 天精确课前闹钟。
        val changes = ScheduleDiff.diff(state.courses, current.courses)
        if (changes.isNotEmpty() && !state.isDemo) {
            ScheduleChangeStore(context).add(changes, "后台教务同步", now)
            ScheduleDiff.buildAlert(changes, now)?.let { alerts += it }
        }
        runCatching { ClassAlarmScheduler(context).syncFromState(current) }
        runCatching {
            if (JwcNoticeStore(context).subscribeEnabled && "jwc" in current.settings.alertKinds) {
                val jwcStore = JwcNoticeStore(context)
                val fetched = JwcNoticeApi().fetchNotices()
                val matched = jwcStore.ingest(fetched)
                jwcStore.recordSync(now)
                matched.take(2).forEach { n ->
                    alerts += CampusAlert(
                        id = "jwc:${n.id}", kind = "jwc", title = "教务处 · ${n.category}",
                        body = n.title, route = "jwc", priority = 3,
                    )
                }
            }
        }
        runCatching {
            alerts += LibraryBorrowStore(context).dueAlerts().take(3)
        }
        NotificationCenter(context).postAlerts(alerts, now, current.settings)
        status.recordSuccess(SyncStatusStore.SOURCE_ALERTS, SyncStatusStore.DEFAULT_LABELS.getValue(SyncStatusStore.SOURCE_ALERTS))
        BackgroundScheduler.refreshWidget(context)
        return Result.success()
    }
}

class WidgetUpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        runCatching { TodayWidget().updateAll(applicationContext) }
        return Result.success()
    }
}
