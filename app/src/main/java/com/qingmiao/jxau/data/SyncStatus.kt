package com.qingmiao.jxau.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 单个后台数据源的最近一次成功/失败记录，用于在「同步诊断」页可视化。 */
data class SyncSourceStatus(
    val key: String,
    val label: String,
    val lastAttemptAt: Long = 0L,
    val lastSuccessAt: Long = 0L,
    val lastError: String = "",
    val attempts: Int = 0,
    val failures: Int = 0,
    val upstreamChanged: Boolean = false,
) {
    val healthy: Boolean get() = lastSuccessAt > 0L && lastError.isBlank() && !upstreamChanged

    fun toJson(): JSONObject = JSONObject()
        .put("key", key)
        .put("label", label)
        .put("lastAttemptAt", lastAttemptAt)
        .put("lastSuccessAt", lastSuccessAt)
        .put("lastError", lastError)
        .put("attempts", attempts)
        .put("failures", failures)
        .put("upstreamChanged", upstreamChanged)

    companion object {
        fun fromJson(o: JSONObject): SyncSourceStatus = SyncSourceStatus(
            key = o.optString("key"),
            label = o.optString("label"),
            lastAttemptAt = o.optLong("lastAttemptAt"),
            lastSuccessAt = o.optLong("lastSuccessAt"),
            lastError = o.optString("lastError"),
            attempts = o.optInt("attempts"),
            failures = o.optInt("failures"),
            upstreamChanged = o.optBoolean("upstreamChanged", false),
        )
    }
}

/** 记录后台教务、学习通与自动备份的执行结果；仅存本地，不随备份导出。 */
class SyncStatusStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jxau_sync_status", Context.MODE_PRIVATE)

    fun recordSuccess(key: String, label: String, now: Long = System.currentTimeMillis()) {
        val current = all()[key] ?: SyncSourceStatus(key, label)
        if (key == SOURCE_BACKUP) prefs.edit().remove(KEY_BACKUP_ERROR).apply()
        upsert(current.copy(
            label = label,
            lastAttemptAt = now,
            lastSuccessAt = now,
            lastError = "",
            attempts = current.attempts + 1,
            upstreamChanged = false,
        ))
    }

    fun recordFailure(key: String, label: String, error: String, now: Long = System.currentTimeMillis(), upstreamChanged: Boolean = false) {
        if (key == SOURCE_BACKUP) prefs.edit().putString(KEY_BACKUP_ERROR, error.take(160)).apply()
        val current = all()[key] ?: SyncSourceStatus(key, label)
        upsert(current.copy(
            label = label,
            lastAttemptAt = now,
            lastError = error.take(160),
            attempts = current.attempts + 1,
            failures = current.failures + 1,
            upstreamChanged = upstreamChanged || current.upstreamChanged,
        ))
    }

    fun all(): Map<String, SyncSourceStatus> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, SyncSourceStatus>()
            for (i in 0 until arr.length()) {
                val item = SyncSourceStatus.fromJson(arr.getJSONObject(i))
                if (item.key.isNotBlank()) map[item.key] = item
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun snapshot(labels: Map<String, String>): List<SyncSourceStatus> {
        val stored = all().toMutableMap()
        labels.forEach { (key, label) ->
            if (!stored.containsKey(key)) stored[key] = SyncSourceStatus(key, label)
        }
        // 每日备份的失败原因来自读取备份目录，单独保存在 KEY_BACKUP_ERROR 中，
        // 这样即使首次备份从未成功，诊断页也能看到具体错误。
        val backupError = prefs.getString(KEY_BACKUP_ERROR, null)
        if (!backupError.isNullOrBlank()) {
            val b = stored[SOURCE_BACKUP] ?: SyncSourceStatus(SOURCE_BACKUP, labels[SOURCE_BACKUP].orEmpty())
            stored[SOURCE_BACKUP] = b.copy(lastError = backupError, failures = b.failures.coerceAtLeast(1))
        }
        return stored.values.sortedBy { it.key }
    }

    fun clear() = prefs.edit().remove(KEY).remove(KEY_BACKUP_ERROR).apply()

    private fun upsert(status: SyncSourceStatus) {
        val map = all().toMutableMap()
        map[status.key] = status
        val arr = JSONArray()
        map.values.sortedBy { it.key }.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "sources_v1"
        private const val KEY_BACKUP_ERROR = "backup_error_v1"
        const val SOURCE_JW = "jw"
        const val SOURCE_XXT = "xxt"
        const val SOURCE_BACKUP = "backup"
        const val SOURCE_ALERTS = "alerts"
        const val SOURCE_POWER = "power"

        val DEFAULT_LABELS = mapOf(
            SOURCE_JW to "教务课表与成绩",
            SOURCE_XXT to "学习通作业",
            SOURCE_BACKUP to "每日自动备份",
            SOURCE_ALERTS to "本地提醒评估",
            SOURCE_POWER to "完美校园电量",
        )
    }
}

/** 完美校园电量后台查询的失败退避：连续失败 ≥3 次后按 6h、12h、24h 递增，成功一次即重置。 */
const val POWER_BACKOFF_BASE_FAILURES = 3
const val POWER_BACKOFF_BASE_MILLIS = 6L * 60L * 60L * 1000L
const val POWER_BACKOFF_MAX_MILLIS = 24L * 60L * 60L * 1000L

fun powerRetryDelayMillis(failures: Int): Long {
    if (failures < POWER_BACKOFF_BASE_FAILURES) return 0L
    val step = failures - POWER_BACKOFF_BASE_FAILURES
    var delay = POWER_BACKOFF_BASE_MILLIS
    repeat(step.coerceAtMost(3)) { delay = (delay * 2).coerceAtMost(POWER_BACKOFF_MAX_MILLIS) }
    return delay
}

/** 当前是否处于退避窗口内（窗口内跳过本次后台电量请求，只展示上次成功快照）。 */
fun shouldSkipPowerQuery(lastAttemptAt: Long, failures: Int, now: Long): Boolean {
    if (lastAttemptAt <= 0L || failures < POWER_BACKOFF_BASE_FAILURES) return false
    val elapsed = now - lastAttemptAt
    return elapsed in 0 until powerRetryDelayMillis(failures)
}
