package com.qingmiao.jxau.data

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** 每日读取本地缓存、考试日历与乐跑自查进度，生成汇总提醒并交给统一 NotificationCenter。 */
class CampusDigestWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = try {
        val appContext = applicationContext
        val state = LocalStore(appContext).load()
        if (state == null) {
            Result.success()
        } else {
            val now = System.currentTimeMillis()
            val runProgress = RunProgress.load(appContext)
            val alerts = buildDigestAlerts(
                state = state,
                examItems = emptyList(), // 自定义考试提醒由 ExamCalendarWorker 统一推送，避免同日双通道重复提醒
                runCompletedKm = runProgress.completedKm,
                runTargetKm = runProgress.targetKm,
                now = now,
            )
            if (alerts.isNotEmpty()) {
                // NotificationCenter 内部会检查 POST_NOTIFICATIONS 与通知总开关、alertKinds、免打扰和 20h 去重。
                NotificationCenter(appContext).postAlerts(alerts, now = now, settings = state.settings)
            }
            Result.success()
        }
    } catch (_: Exception) {
        Result.retry()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "campus_digest_v225"

        /** 调度入口由应用启动流程调用；WorkManager 未初始化等异常不影响主进程启动。 */
        fun schedule(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<CampusDigestWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(30, TimeUnit.MINUTES)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
}
