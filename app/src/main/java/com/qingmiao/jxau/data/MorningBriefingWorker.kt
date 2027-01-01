package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * 每日早报 Worker（v2.33.0）：
 * 1) 若已保存教务凭据且开启后台同步，先静默刷新一次教务（拉取最新考试安排），网络失败不影响早报；
 * 2) 汇总课表/考试/待办/电量/快递/倒计时，发出「早安」通知，点击进入首页；
 * 3) 通过 WorkManager 每日在用户设定小时触发，修改时间或关闭开关时动态重排。
 */
class MorningBriefingWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        return try {
            val state0 = LocalStore(context).load() ?: return Result.success()
            if (state0.isDemo) return Result.success()
            if (MorningBriefingLogic.KIND !in state0.settings.alertKinds) return Result.success()

            // 1) 轻量刷新教务（获取最新考试安排）；超时或失败均回退旧数据
            var state = state0
            val credential = runCatching { SecureStore(context).getSecret()?.let { Credential.fromJson(it) } }.getOrNull()
            if (credential != null && credential.username.isNotBlank() && state0.settings.backgroundSync) {
                val refreshed = withTimeoutOrNull(28_000L) {
                    withContext(Dispatchers.IO) {
                        runCatching { CampusRepository(context).refresh(state0).state }.getOrNull()
                    }
                }
                if (refreshed != null) {
                    runCatching { LocalStore(context).save(refreshed) }
                    state = refreshed
                }
            }

            // 2) 组装并发送
            val now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
            val hs = runCatching { HolidayAdjustStore(context) }.getOrNull()
            val runProgress = runCatching { RunProgress.load(context) }.getOrNull()
            val briefing = MorningBriefingLogic.build(
                state = state,
                examItems = runCatching { ExamCalendarStore(context).items() }.getOrDefault(emptyList()),
                runCompletedKm = runProgress?.completedKm,
                runTargetKm = runProgress?.targetKm ?: 40.0,
                now = now,
                holidayRules = if (hs?.enabled == true) hs.rules() else emptyMap(),
                weekOverrides = hs?.weekOverrides() ?: emptyMap(),
                skipOfficialBreaks = hs?.enabled == true && hs.skipOfficialBreaks,
            )
            val nowMs = System.currentTimeMillis()
            val alert = CampusAlert(
                id = briefing.id,
                kind = MorningBriefingLogic.KIND,
                title = briefing.title,
                body = briefing.body,
                route = briefing.route,
                priority = 5,
            )
            runCatching {
                NotificationCenter(context).postAlerts(listOf(alert), nowMs, state.settings, force = false)
                BackgroundScheduler.refreshWidget(context)
            }
            Result.success()
        } catch (e: Exception) {
            CrashLogBuffer.record("WARN", "MorningBriefingWorker", e)
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}

object MorningBriefingScheduler {
    private const val WORK_NAME = "morning_briefing_daily_v233"

    /** 根据当前提醒开关与设定小时同步调度（开启→每日，关闭→取消）。 */
    fun sync(context: Context, settings: AppSettings) {
        runCatching {
            val enabled = MorningBriefingLogic.KIND in settings.alertKinds
            if (!enabled) {
                WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
                return
            }
            schedule(context, settings.morningBriefHour)
        }
    }

    fun schedule(context: Context, hour: Int) {
        val initialDelay = MorningBriefingLogic.millisUntilNextHour(System.currentTimeMillis(), hour)
        val req = PeriodicWorkRequestBuilder<MorningBriefingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .addTag("jxau_morning_briefing")
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** 立即生成并发送一条测试早报（用于用户验证通知权限与内容，不受 20h 去重影响）。 */
    fun sendTestNow(context: Context): String {
        val state = LocalStore(context).load() ?: return "暂无本地数据，请先登录或导入后再试"
        val now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
        val hs = runCatching { HolidayAdjustStore(context) }.getOrNull()
        val runProgress = runCatching { RunProgress.load(context) }.getOrNull()
        val briefing = MorningBriefingLogic.build(
            state = state,
            examItems = runCatching { ExamCalendarStore(context).items() }.getOrDefault(emptyList()),
            runCompletedKm = runProgress?.completedKm,
            runTargetKm = runProgress?.targetKm ?: 40.0,
            now = now,
            holidayRules = if (hs?.enabled == true) hs.rules() else emptyMap(),
            weekOverrides = hs?.weekOverrides() ?: emptyMap(),
            skipOfficialBreaks = hs?.enabled == true && hs.skipOfficialBreaks,
        )
        if (briefing.body.isBlank()) return "早报内容为空"
        val settings = state.settings
        val alert = CampusAlert(
            id = "${MorningBriefingLogic.KIND}:test:${System.currentTimeMillis()}",
            kind = MorningBriefingLogic.KIND,
            title = briefing.title,
            body = briefing.body,
            route = briefing.route,
            priority = 5,
        )
        // 使用唯一 id + force=false，避免 force=true 误走「上课铃音」高优先铃声渠道；id 唯一因此不会触发 20h 去重
        val posted = runCatching { NotificationCenter(context).postAlerts(listOf(alert), System.currentTimeMillis(), settings, force = false) }.getOrDefault(0)
        return if (posted > 0) "已发送测试早报，请下拉通知栏查看" else "通知未发出：请检查通知权限、系统通知开关或免打扰时段（当前可能处于免打扰中）"
    }
}
