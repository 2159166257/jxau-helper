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
        runCatching { ThemePackStore.get(this).reloadInstalled() }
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
        runCatching { ExamCalendarStore.schedule(context) }
        runCatching { CampusNoticeWorker.schedule(context) }
        runCatching { CampusDigestWorker.schedule(context) }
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
            state.lifeSettings.cloudAirconRoomVerify.isNotBlank() ||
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
            } else {
                val ls0 = current.lifeSettings
                val now = System.currentTimeMillis()
                val errors = mutableListOf<String>()
                var successes = 0
                val cloudApi = CloudLightingApi(minIntervalMs = 1500L)

                fun recordCloud(source: String, roomTitle: String, remainingKwh: Double, snap: ElectricitySnapshot) {
                    val existing = current.electricityReadings
                    val lastAuto = existing.lastOrNull { it.source == source && it.note == roomTitle }
                    val reading = ElectricityReading(
                        id = lastAuto?.id ?: java.util.UUID.randomUUID().toString(),
                        balance = remainingKwh,
                        recordedAt = now,
                        note = roomTitle,
                        unit = "kWh",
                        source = source,
                    )
                    val sameDay = lastAuto != null && java.time.Instant.ofEpochMilli(lastAuto.recordedAt)
                        .atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate() ==
                        java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate()
                    val readings = if (lastAuto != null && sameDay) existing.map { if (it.id == lastAuto.id) reading else it } else existing + reading
                    current = current.copy(
                        electricityReadings = readings,
                        electricitySnapshots = appendElectricitySnapshot(current.electricitySnapshots, snap, java.time.ZoneId.of("Asia/Shanghai")),
                    )
                }

                // 1) 照明云缴费 6990（免登录）：与空调各自独立电表，绑定哪块刷哪块，两块都绑定则都刷新。
                if (ls0.lightingRoomVerify.isNotBlank()) {
                    try {
                        val r = withContext(Dispatchers.IO) {
                            cloudApi.query(ls0.lightingRoomVerify, ls0.lightingSchoolCode, ls0.lightingPayProId, ls0.lightingBusinessType)
                        }
                        val roomTitle = ls0.lightingRoomName.ifBlank { ls0.lightingPathLabel.ifBlank { ls0.lightingRoomVerify } }
                        recordCloud(
                            source = "lighting",
                            roomTitle = roomTitle,
                            remainingKwh = r.remainingKwh,
                            snap = ElectricitySnapshot(source = "lighting", roomKey = ls0.lightingRoomVerify, roomName = roomTitle, remainingKwh = r.remainingKwh, capturedAt = now),
                        )
                        successes++
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        errors += "照明：${e.message?.take(80) ?: "查询失败"}"
                    }
                }
                // 2) 空调云缴费 6946（免登录）：source 独立为 cloud_aircon，不与照明混算趋势。
                if (ls0.cloudAirconRoomVerify.isNotBlank()) {
                    try {
                        val r = withContext(Dispatchers.IO) {
                            cloudApi.query(ls0.cloudAirconRoomVerify, ls0.cloudAirconSchoolCode, ls0.cloudAirconPayProId, ls0.cloudAirconBusinessType)
                        }
                        val roomTitle = ls0.cloudAirconRoomName.ifBlank { ls0.cloudAirconPathLabel.ifBlank { ls0.cloudAirconRoomVerify } }
                        recordCloud(
                            source = "cloud_aircon",
                            roomTitle = roomTitle,
                            remainingKwh = r.remainingKwh,
                            snap = ElectricitySnapshot(source = "cloud_aircon", roomKey = ls0.cloudAirconRoomVerify, roomName = roomTitle, remainingKwh = r.remainingKwh, capturedAt = now),
                        )
                        successes++
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        errors += "空调云缴费：${e.message?.take(80) ?: "查询失败"}"
                    }
                }
                // 3) 智慧能源手机号通道（补充月用量与费用）
                if (ls0.energyRoomId.isNotBlank() && (ls0.energyUserId > 0 || ls0.energyPhone.isNotBlank())) {
                    try {
                        val sum = withContext(Dispatchers.IO) {
                            val api = JxauEnergyApi()
                            val uid = if (ls0.energyUserId > 0) ls0.energyUserId else api.bind(ls0.energyPhone).first.userId
                            api.summaryByIds(ls0.energyRoomId, uid, ls0.energyRoomName, ls0.energyCostType)
                        }
                        recordCloud(
                            source = "energy",
                            roomTitle = sum.roomName,
                            remainingKwh = sum.capacityKwh,
                            snap = ElectricitySnapshot.fromEnergy(sum, ls0.energyRoomId, now),
                        )
                        successes++
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        errors += "智慧能源：${e.message?.take(80) ?: "查询失败"}"
                    }
                }
                // 4) 旧版 SWAE/完美校园学号通道：仅当没有任何云缴费或智慧能源绑定时兜底尝试
                val cloudBound = ls0.lightingRoomVerify.isNotBlank() || ls0.cloudAirconRoomVerify.isNotBlank()
                val energyBound = ls0.energyRoomId.isNotBlank() && (ls0.energyUserId > 0 || ls0.energyPhone.isNotBlank())
                if (!cloudBound && !energyBound) {
                    try {
                        val meter = withContext(Dispatchers.IO) {
                            val api = WanxiaoPowerApi()
                            val rooms = api.boundRooms(powerAccount)
                            val room = rooms.firstOrNull { it.verify == ls0.wanxiaoRoomVerify } ?: rooms.firstOrNull()
                                ?: throw IllegalStateException("没有查到该学号绑定的完美校园水电房间")
                            api.meter(powerAccount, room)
                        }
                        current = current.copy(lifeSettings = current.lifeSettings.copy(wanxiaoRoomVerify = meter.roomVerify, wanxiaoRoomName = meter.roomName, wanxiaoAccount = powerAccount))
                        recordCloud(
                            source = "wanxiao",
                            roomTitle = meter.roomName,
                            remainingKwh = meter.remainingKwh,
                            snap = ElectricitySnapshot.fromMeter(meter, now),
                        )
                        successes++
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        errors += "完美校园：${e.message?.take(80) ?: "查询失败"}"
                    }
                }

                if (successes > 0) {
                    // 缓存回退：只要至少一块表刷新成功就落盘并记为成功；部分失败只记日志、不触发全局退避，避免拖累正常电表。
                    LocalStore(context).save(current.withIntegrity())
                    status.recordSuccess(SyncStatusStore.SOURCE_POWER, powerLabel, now)
                    UpstreamDrift.save(context, UpstreamDrift.recordSuccess(UpstreamDrift.load(context), "power", null, now))
                }
                if (errors.isNotEmpty()) {
                    CrashLogBuffer.record("ERROR", "SyncWorker.power", IllegalStateException("后台电量部分查询失败：" + errors.joinToString("；")))
                }
                if (successes == 0 && errors.isNotEmpty()) {
                    val msg = "后台电量查询失败，已保留上次数据：" + errors.joinToString("；")
                    status.recordFailure(SyncStatusStore.SOURCE_POWER, powerLabel, msg.take(160))
                    UpstreamDrift.save(context, UpstreamDrift.recordFailure(UpstreamDrift.load(context), "power", msg.take(160)))
                }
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
